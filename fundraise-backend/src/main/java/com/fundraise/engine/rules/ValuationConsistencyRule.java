package com.fundraise.engine.rules;

import com.fundraise.engine.entity.EquityEvent;
import com.fundraise.engine.entity.Finding;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
/**
 * Checks price per share by round.
 *
 * There is no declared valuation field to compare against, so this rule checks what can be computed
 * from the cap table itself: a priced round must have a positive price, and the round's total
 * consideration should be plausible. It deliberately does not claim to validate a valuation.
 */
public class ValuationConsistencyRule implements ComplianceRule {

    /** A round raising less than this is unusual enough to verify, not necessarily wrong. */
    private static final BigDecimal MIN_PLAUSIBLE_RAISE = new BigDecimal("100000");

    @Override
    public String getRuleId() {
        return "VALUATION_CONSISTENCY";
    }

    @Override
    public String getCategory() {
        return "VALUATION";
    }

    @Override
    public Finding.Severity getSeverity() {
        return Finding.Severity.WARNING;
    }

    @Override
    public String getDescription() {
        return "Checks that priced rounds carry a positive price per share and plausible total consideration";
    }

    @Override
    public List<String> uncheckedInputs(ComplianceContext context) {
        boolean anyPricedRound = context.getEquityEvents().stream()
                .anyMatch(e -> e.getInstrumentType() != EquityEvent.InstrumentType.ESOP_POOL
                        && e.getPricePerShare() != null
                        && e.getPricePerShare().compareTo(BigDecimal.ZERO) > 0);

        return anyPricedRound
                ? List.of()
                : List.of("Priced rounds — no price per share was recorded, so the round arithmetic could not be checked");
    }

    @Override
    public List<Finding> evaluate(ComplianceContext context) {
        List<Finding> findings = new ArrayList<>();

        // ESOP pools are reservations, not priced issuances, so a zero price is expected there.
        Map<String, List<EquityEvent>> eventsByRound = context.getEquityEvents().stream()
                .filter(e -> e.getInstrumentType() != EquityEvent.InstrumentType.ESOP_POOL)
                .filter(e -> e.getPricePerShare() != null)
                .collect(Collectors.groupingBy(
                        e -> e.getRoundName() != null ? e.getRoundName() : "Unnamed round",
                        LinkedHashMap::new,
                        Collectors.toList()));

        for (var entry : eventsByRound.entrySet()) {
            String roundName = entry.getKey();
            List<EquityEvent> events = entry.getValue();

            for (EquityEvent event : events) {
                if (event.getPricePerShare().compareTo(BigDecimal.ZERO) <= 0) {
                    findings.add(Finding.builder()
                            .company(context.getCompany())
                            .ruleId(getRuleId())
                            .category(getCategory())
                            .severity(Finding.Severity.CRITICAL)
                            .description(String.format(
                                    "Round '%s' has a price per share of %s (zero or negative). " +
                                    "This is invalid and must be corrected.",
                                    roundName, event.getPricePerShare()))
                            .build());
                }
            }

            // Total consideration for the round — the number the cap table can actually support.
            BigDecimal totalConsideration = events.stream()
                    .map(e -> e.getPricePerShare().multiply(BigDecimal.valueOf(e.getSharesIssued())))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            if (totalConsideration.compareTo(BigDecimal.ZERO) > 0
                    && totalConsideration.compareTo(MIN_PLAUSIBLE_RAISE) < 0) {
                findings.add(Finding.builder()
                        .company(context.getCompany())
                        .ruleId(getRuleId())
                        .category(getCategory())
                        .severity(Finding.Severity.INFO)
                        .description(String.format(
                                "Round '%s' totals ₹%s of consideration across %,d shares. " +
                                "That is unusually small — verify the price per share and share counts.",
                                roundName,
                                totalConsideration.setScale(0, RoundingMode.HALF_UP),
                                events.stream().mapToLong(EquityEvent::getSharesIssued).sum()))
                        .build());
            }
        }

        return findings;
    }
}
