package com.fundraise.engine.rules;

import com.fundraise.engine.entity.EquityEvent;
import com.fundraise.engine.entity.Finding;

import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Checks the chain of title behind every allotment: authority, money, allotment, record.
 *
 * An investor's counsel asks whether each row on the cap table traces back to proper authority. Shares
 * with no board resolution behind them are unenforceable, and a filing made out of order (PAS-3 before
 * the money, a resolution dated after the allotment) is a diligence red flag even when the document
 * exists.
 *
 * These are date and existence checks, so they do not depend on reading legal prose. When no provenance
 * was supplied at all the rule abstains rather than failing, because a missing date is an absence of
 * evidence, not proof of a breach.
 */
@Component
public class AllotmentProvenanceRule implements ComplianceRule {

    /** A private placement's return of allotment is due within 15 days (s.42(8), Rule 14(6) of the PAS Rules). */
    private static final int PAS3_PRIVATE_PLACEMENT_DAYS = 15;

    /** Other allotments get 30 days (s.39(4), Rule 12(1)). */
    private static final int PAS3_OTHER_DAYS = 30;

    /** MGT-14 is due within 30 days of the special resolution (s.117(1)). */
    private static final int MGT14_DAYS = 30;

    /** Share certificates are due within two months of allotment (s.56(4)). */
    private static final int SHARE_CERTIFICATE_DAYS = 60;

    @Override
    public String getRuleId() {
        return "ALLOTMENT_PROVENANCE";
    }

    @Override
    public String getCategory() {
        return "CAP_TABLE";
    }

    @Override
    public Finding.Severity getSeverity() {
        return Finding.Severity.WARNING;
    }

    @Override
    public String getDescription() {
        return "Checks that every allotment has a board resolution, receipt of funds, PAS-3 and register entry, in the right order";
    }

    @Override
    public String getLegalBasis() {
        return "Companies Act 2013 s.42(8) with Rule 14(6) of the Companies (Prospectus and Allotment of "
                + "Securities) Rules 2014 (PAS-3 within 15 days of a private placement); s.39(4) with Rule "
                + "12(1) (PAS-3 within 30 days of other allotments); s.117(1) (MGT-14 within 30 days); "
                + "s.56(4) (certificates within two months)";
    }

    @Override
    public LocalDate getEffectiveFrom() {
        return LocalDate.of(2014, 4, 1);
    }

    @Override
    public List<String> uncheckedInputs(ComplianceContext context) {
        List<EquityEvent> issuances = issuanceEvents(context);

        if (issuances.isEmpty()) {
            return List.of("Cap table issuances — no allotments were provided, so the authority chain could not be checked");
        }
        if (issuances.stream().noneMatch(this::hasAnyProvenance)) {
            return List.of("Allotment records — no board resolution, funds-received, filing or register dates "
                    + "were provided for any allotment, so the chain of title could not be checked");
        }
        return List.of();
    }

    @Override
    public List<Finding> evaluate(ComplianceContext context) {
        List<Finding> findings = new ArrayList<>();
        List<EquityEvent> issuances = issuanceEvents(context);

        if (issuances.isEmpty() || issuances.stream().noneMatch(this::hasAnyProvenance)) {
            return findings; // the coverage section reports the gap
        }

        for (EquityEvent event : issuances) {
            String label = label(event);
            LocalDate allotment = event.getEventDate();

            // Authority
            if (event.getBoardResolutionDate() == null) {
                findings.add(finding(context, Finding.Severity.WARNING, String.format(
                        "Allotment %s has no board resolution date on record, although other allotments do. "
                        + "Shares without board authority behind them are not enforceable, so this gap has to "
                        + "be closed before diligence.",
                        label)));
            } else if (event.getBoardResolutionDate().isAfter(allotment)) {
                findings.add(finding(context, Finding.Severity.CRITICAL, String.format(
                        "Allotment %s is dated %d day(s) before the board resolution that authorised it. "
                        + "A backdated allotment is a red flag: the resolution has to come first.",
                        label, daysBetween(allotment, event.getBoardResolutionDate()))));
            }

            if (event.getSpecialResolutionDate() != null && event.getSpecialResolutionDate().isAfter(allotment)) {
                findings.add(finding(context, Finding.Severity.CRITICAL, String.format(
                        "Allotment %s is dated %d day(s) before the shareholder special resolution passed on %s. "
                        + "The resolution has to authorise the issue before it happens.",
                        label, daysBetween(allotment, event.getSpecialResolutionDate()),
                        event.getSpecialResolutionDate())));
            }

            // Money
            if (event.getFundsReceivedDate() == null) {
                findings.add(finding(context, Finding.Severity.WARNING, String.format(
                        "Allotment %s has no funds-received date on record. A private placement must be allotted "
                        + "against consideration actually received.",
                        label)));
            } else if (event.getFundsReceivedDate().isAfter(allotment)) {
                findings.add(finding(context, Finding.Severity.CRITICAL, String.format(
                        "Allotment %s precedes receipt of the consideration by %d day(s). Allotting before the "
                        + "money arrives is not a valid private placement.",
                        label, daysBetween(allotment, event.getFundsReceivedDate()))));
            }

            // Allotment filing
            int pas3Limit = isPrivatePlacement(event)
                    ? PAS3_PRIVATE_PLACEMENT_DAYS
                    : PAS3_OTHER_DAYS;

            if (event.getPas3FiledDate() == null) {
                findings.add(finding(context, Finding.Severity.WARNING, String.format(
                        "Allotment %s has no PAS-3 filing date on record. The return of allotment is due within "
                        + "%d days of allotment.",
                        label, pas3Limit)));
            } else {
                long filedAfter = daysBetween(allotment, event.getPas3FiledDate());
                if (filedAfter < 0) {
                    findings.add(finding(context, Finding.Severity.CRITICAL, String.format(
                            "The PAS-3 for %s is dated before the allotment it reports. One of the two dates is "
                            + "wrong, and this is the sort of inconsistency a diligence checklist catches.",
                            label)));
                } else if (filedAfter > pas3Limit) {
                    findings.add(finding(context, Finding.Severity.CRITICAL, String.format(
                            "PAS-3 for %s was filed %d days after allotment; the limit is %d days for a %s. "
                            + "Late filing attracts daily penalties and has to be regularised.",
                            label, filedAfter, pas3Limit,
                            isPrivatePlacement(event) ? "private placement" : "general allotment")));
                }
            }

            // Resolution filing
            if (event.getSpecialResolutionDate() != null && event.getMgt14FiledDate() != null) {
                long filedAfter = daysBetween(event.getSpecialResolutionDate(), event.getMgt14FiledDate());
                if (filedAfter > MGT14_DAYS) {
                    findings.add(finding(context, Finding.Severity.WARNING, String.format(
                            "MGT-14 for %s was filed %d days after the special resolution; the limit is %d days.",
                            label, filedAfter, MGT14_DAYS)));
                }
            }

            // Record
            if (event.getRegisterEntryDate() != null) {
                if (event.getRegisterEntryDate().isBefore(allotment)) {
                    findings.add(finding(context, Finding.Severity.WARNING, String.format(
                            "The register entry for %s predates the allotment, so the register and the cap table "
                            + "disagree about when the shares came into existence.",
                            label)));
                } else if (daysBetween(allotment, event.getRegisterEntryDate()) > SHARE_CERTIFICATE_DAYS) {
                    findings.add(finding(context, Finding.Severity.WARNING, String.format(
                            "The register or certificate entry for %s is dated %d days after allotment; "
                            + "certificates are due within two months under s.56(4).",
                            label, daysBetween(allotment, event.getRegisterEntryDate()))));
                }
            }
        }

        return findings;
    }

    private List<EquityEvent> issuanceEvents(ComplianceContext context) {
        return context.getEquityEvents().stream()
                .filter(e -> e.getInstrumentType() != EquityEvent.InstrumentType.ESOP_POOL)
                .filter(e -> e.getEventDate() != null)
                .toList();
    }

    private boolean hasAnyProvenance(EquityEvent event) {
        return event.getBoardResolutionDate() != null
                || event.getSpecialResolutionDate() != null
                || event.getFundsReceivedDate() != null
                || event.getPas3FiledDate() != null
                || event.getMgt14FiledDate() != null
                || event.getRegisterEntryDate() != null
                || event.getFcgprFiledDate() != null;
    }

    private boolean isPrivatePlacement(EquityEvent event) {
        return switch (event.getInstrumentType()) {
            case PREFERRED_A, PREFERRED_B, CONVERTIBLE_NOTE, SAFE -> true;
            case COMMON, ESOP_POOL -> false;
        };
    }

    private long daysBetween(LocalDate from, LocalDate to) {
        return ChronoUnit.DAYS.between(from, to);
    }

    private String label(EquityEvent event) {
        return String.format("%s (allotted %s)",
                event.getRoundName() != null ? event.getRoundName() : "unnamed round",
                event.getEventDate());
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
