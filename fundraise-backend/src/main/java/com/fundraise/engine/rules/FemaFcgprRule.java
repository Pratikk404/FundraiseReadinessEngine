package com.fundraise.engine.rules;

import com.fundraise.engine.entity.Document;
import com.fundraise.engine.entity.EquityEvent;
import com.fundraise.engine.entity.Finding;

import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Checks FEMA reporting for shares issued to non-resident investors.
 *
 * Form FC-GPR is due within 30 days of the issue. Missed filings are the obligation companies miss most
 * often, they can sit undiscovered for years, and RBI compounding — while usually cheap relative to the
 * contravention — is far cheaper than finding the problem mid-diligence.
 *
 * Residency is the input this rule lives or dies on. The flag is nullable, and null means "not
 * recorded", which is reported as a coverage gap rather than treated as domestic.
 *
 * The pricing floor (issue price not below fair value for a non-resident allottee) cannot be tested
 * without the registered valuer's report, so a missing report is a coverage gap, not a pass.
 */
@Component
public class FemaFcgprRule implements ComplianceRule {

    private static final int FCGPR_DAYS = 30;

    @Override
    public String getRuleId() {
        return "FEMA_FCGPR";
    }

    @Override
    public String getCategory() {
        return "FEMA";
    }

    @Override
    public Finding.Severity getSeverity() {
        return Finding.Severity.CRITICAL;
    }

    @Override
    public String getDescription() {
        return "Checks that shares issued to non-residents were reported on FC-GPR within 30 days of issue";
    }

    @Override
    public String getLegalBasis() {
        return "Foreign Exchange Management (Non-debt Instruments) Rules 2019; RBI Master Direction on "
                + "reporting under FEMA (Form FC-GPR not later than 30 days from the date of issue); FEMA "
                + "(Compounding Proceedings) Rules 2000 for late filing";
    }

    @Override
    public List<String> uncheckedInputs(ComplianceContext context) {
        List<String> unchecked = new ArrayList<>();
        List<EquityEvent> issuances = pricedIssuances(context);

        if (issuances.isEmpty()) {
            unchecked.add("Priced issuances — none were provided, so FEMA reporting could not be checked");
            return unchecked;
        }

        long residencyUnknown = issuances.stream()
                .filter(e -> e.getNonResidentInvestor() == null)
                .count();
        if (residencyUnknown > 0) {
            unchecked.add(String.format(
                    "Investor residency — not recorded for %d priced allotment(s), so FEMA reporting could not be checked",
                    residencyUnknown));
        }

        boolean anyNonResident = issuances.stream()
                .anyMatch(e -> Boolean.TRUE.equals(e.getNonResidentInvestor()));
        if (anyNonResident && !hasValuationReport(context)) {
            unchecked.add("Registered valuer's report — not provided, so the pricing floor for the "
                    + "non-resident issue could not be checked");
        }

        return unchecked;
    }

    @Override
    public List<Finding> evaluate(ComplianceContext context) {
        List<Finding> findings = new ArrayList<>();

        for (EquityEvent event : pricedIssuances(context)) {
            if (!Boolean.TRUE.equals(event.getNonResidentInvestor())) {
                continue;
            }

            String label = String.format("%s (issued %s)",
                    event.getRoundName() != null ? event.getRoundName() : "unnamed round",
                    event.getEventDate());

            if (event.getFcgprFiledDate() != null) {
                long filedAfter = ChronoUnit.DAYS.between(event.getEventDate(), event.getFcgprFiledDate());
                if (filedAfter > FCGPR_DAYS) {
                    findings.add(finding(context, Finding.Severity.CRITICAL, String.format(
                            "FC-GPR for %s was filed %d days after the issue; the limit is %d days. "
                            + "A late filing is a FEMA contravention and needs RBI compounding — get it "
                            + "regularised before it surfaces in diligence.",
                            label, filedAfter, FCGPR_DAYS)));
                }
            } else if (event.getEventDate().plusDays(FCGPR_DAYS).isBefore(LocalDate.now())) {
                findings.add(finding(context, Finding.Severity.WARNING, String.format(
                        "No FC-GPR filing is on record for %s, and the %d-day window closed on %s. "
                        + "If the filing was missed this is a FEMA contravention; check the FIRMS portal "
                        + "before treating the round as clean.",
                        label, FCGPR_DAYS, event.getEventDate().plusDays(FCGPR_DAYS))));
            }
        }

        return findings;
    }

    private List<EquityEvent> pricedIssuances(ComplianceContext context) {
        return context.getEquityEvents().stream()
                .filter(e -> e.getInstrumentType() != EquityEvent.InstrumentType.ESOP_POOL)
                .filter(e -> e.getPricePerShare() != null
                        && e.getPricePerShare().compareTo(java.math.BigDecimal.ZERO) > 0)
                .filter(e -> e.getEventDate() != null)
                .toList();
    }

    private boolean hasValuationReport(ComplianceContext context) {
        return context.getDocuments().stream()
                .anyMatch(d -> d.getType() == Document.DocumentType.VALUATION_REPORT);
    }

    private Finding finding(ComplianceContext context, Finding.Severity severity, String description) {
        return Finding.builder()
                .company(context.getCompany())
                .ruleId(getRuleId())
                .category(getCategory())
                .severity(severity)
                .description(description)
                .build();
    }
}
