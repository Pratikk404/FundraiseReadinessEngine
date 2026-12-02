package com.fundraise.engine.rules;

import com.fundraise.engine.entity.Company;
import com.fundraise.engine.entity.EquityEvent;
import com.fundraise.engine.entity.Finding;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Checks startup status and DPIIT recognition.
 *
 * The older reading of this rule — missing recognition means current angel-tax exposure under
 * Section 56(2)(viib) — is no longer the law. Section 23 of the Finance (No. 2) Act, 2024 inserted a
 * proviso that the clause does not apply on or after 1 April 2025, which the Memorandum explains
 * applies from AY 2025-26 and therefore takes shares issued from 1 April 2024 outside the charge.
 * The Income-tax Act, 2025 carries no successor clause.
 *
 * The abolition is not retrospective. Rounds priced before the cutoff are still governed by the old
 * provision and can still be assessed, so the rule keeps a separate historical-exposure branch rather
 * than treating a missing certificate as a current-law failure.
 *
 * What recognition still unlocks: the 100% profit deduction (s.140 of the Income-tax Act, 2025,
 * formerly s.80-IAC), the relaxed loss carry-forward (s.119), the ESOP relaxation for promoters and
 * holders above 10% for ten years from incorporation (proviso to Rule 12 of the Companies (Share
 * Capital and Debentures) Rules, 2014), self-certification under selected labour and environmental
 * laws, IPR fee rebates and Startup India Seed Fund access.
 *
 * The ten-year startup window runs from the date of incorporation or registration, not from the date
 * of recognition.
 */
@Component
public class DpiitRecognitionRule implements ComplianceRule {

    /** Share issues on or after this date fall outside Section 56(2)(viib). */
    static final LocalDate ANGEL_TAX_CUTOFF = LocalDate.of(2024, 4, 1);

    /** Section 56(2)(viib) covered non-resident consideration for issues in this one-year window. */
    static final LocalDate NON_RESIDENT_WINDOW_START = LocalDate.of(2023, 4, 1);

    /** An entity ceases to be a startup ten years from incorporation or registration. */
    private static final int STARTUP_AGE_LIMIT_YEARS = 10;

    @Override
    public String getRuleId() {
        return "DPIIT_RECOGNITION";
    }

    @Override
    public String getCategory() {
        return "DPIIT";
    }

    @Override
    public Finding.Severity getSeverity() {
        return Finding.Severity.WARNING;
    }

    @Override
    public String getDescription() {
        return "Verifies startup status and DPIIT recognition: current-round exposure after the angel tax "
                + "abolition, historical exposure on rounds priced before 1 April 2024, and the benefits "
                + "recognition still unlocks";
    }

    @Override
    public String getLegalBasis() {
        return "Finance (No. 2) Act 2024 s.23 (Section 56(2)(viib) not applicable from AY 2025-26); "
                + "Finance Act 2023 (non-resident consideration from AY 2024-25); Income-tax Act 2025 s.140 "
                + "(formerly s.80-IAC) and s.119; proviso to Rule 12, Companies (Share Capital and Debentures) "
                + "Rules 2014; DPIIT startup definition under G.S.R. 108(E)";
    }

    @Override
    public LocalDate getEffectiveFrom() {
        return ANGEL_TAX_CUTOFF;
    }

    @Override
    public List<String> uncheckedInputs(ComplianceContext context) {
        if (context.getCompany().getIncorporationDate() == null) {
            return List.of("Incorporation date — needed to check the ten-year startup window");
        }
        return List.of();
    }

    @Override
    public List<Finding> evaluate(ComplianceContext context) {
        List<Finding> findings = new ArrayList<>();
        Company company = context.getCompany();

        addStartupWindowFinding(findings, company);
        addRecognitionFinding(findings, company);
        addHistoricalExposureFinding(findings, context);

        return findings;
    }

    /**
     * The ten-year clock runs from incorporation, so a company can lose startup status while still
     * holding a certificate. When the date is missing the rule says so instead of quietly passing.
     */
    private void addStartupWindowFinding(List<Finding> findings, Company company) {
        if (company.getIncorporationDate() == null) {
            findings.add(finding(company, Finding.Severity.INFO, String.format(
                    "The incorporation date for '%s' is not recorded, so the ten-year startup window could not "
                    + "be checked. DPIIT treats an entity as a startup for ten years from incorporation or "
                    + "registration, and the Rule 12 ESOP relaxation for promoters and holders above 10%% runs on "
                    + "the same clock. Add the date and re-run.",
                    company.getName())));
            return;
        }

        long ageInYears = ChronoUnit.YEARS.between(company.getIncorporationDate(), LocalDate.now());
        if (ageInYears > STARTUP_AGE_LIMIT_YEARS) {
            findings.add(finding(company, Finding.Severity.WARNING, String.format(
                    "'%s' was incorporated on %s, which is %d years ago, so it has ceased to be a startup under "
                    + "the DPIIT definition — the ten-year window runs from incorporation, not from recognition. "
                    + "The startup-specific reliefs no longer apply: the s.140 profit "
                    + "deduction, the Rule 12 ESOP relaxation for promoters and holders above 10%%, sweat equity "
                    + "up to 50%% of paid-up capital, and the self-certification relaxations. Startup status also "
                    + "ends if turnover for any financial year exceeds ₹200 crore, which this check does not "
                    + "verify.",
                    company.getName(), company.getIncorporationDate(), ageInYears)));
        }
    }

    private void addRecognitionFinding(List<Finding> findings, Company company) {
        Company.DpiitStatus status = company.getDpiitStatus() != null
                ? company.getDpiitStatus()
                : Company.DpiitStatus.UNKNOWN;

        switch (status) {
            case NOT_RECOGNIZED -> findings.add(finding(company, Finding.Severity.INFO, String.format(
                    "'%s' is not DPIIT-recognised. That is no longer a current-round blocker: angel tax under "
                    + "Section 56(2)(viib) does not apply to shares issued on or after 1 April 2024, and the "
                    + "Income-tax Act, 2025 has no equivalent clause. Recognition still unlocks the 100%% profit "
                    + "deduction under s.140 (three of ten assessment years, for companies incorporated between "
                    + "1 April 2016 and 31 March 2030 and certified by the Inter-Ministerial Board), the relaxed "
                    + "loss carry-forward under s.119, the ESOP relaxation for promoters and holders above 10%%, "
                    + "self-certification under selected labour and environmental laws, IPR fee rebates and Seed "
                    + "Fund access. Rounds priced before 1 April 2024 are handled separately.",
                    company.getName())));
            case UNKNOWN -> findings.add(finding(company, Finding.Severity.WARNING, String.format(
                    "DPIIT recognition status for '%s' is UNKNOWN. Confirm it at https://www.startupindia.gov.in/ "
                    + "and record the certificate date on the company profile. Unresolved status is not a "
                    + "current-round angel tax issue, but it blocks the s.140 deduction, the s.119 loss "
                    + "relaxation and the Rule 12 ESOP relaxation, and it hides whether old rounds were exempt.",
                    company.getName())));
            case RECOGNIZED -> {
                if (company.getDpiitRecognitionDate() == null) {
                    findings.add(finding(company, Finding.Severity.INFO, String.format(
                            "'%s' is marked DPIIT-recognised but the certificate date is not recorded. The date "
                            + "matters twice: the pre-April-2024 exemption depended on recognition held on the date "
                            + "of each issue, and the s.140 deduction needs an Inter-Ministerial Board "
                            + "certificate. Record the date.",
                            company.getName())));
                }
            }
        }
    }

    /**
     * Rounds priced before the cutoff are still governed by the old provision. Exposure turns on facts
     * this engine cannot see (Rule 11UA fair market value, Form 2, valuation report, notices), so the
     * finding is phrased as possible exposure that needs review, not as a confirmed liability.
     *
     * It only fires where no recognition is on record: flagging every pre-cutoff round would bury the
     * real findings under noise for every older company.
     */
    private void addHistoricalExposureFinding(List<Finding> findings, ComplianceContext context) {
        Company company = context.getCompany();

        if (company.getDpiitStatus() != Company.DpiitStatus.NOT_RECOGNIZED) {
            return;
        }

        List<EquityEvent> preCutoffRounds = context.getEquityEvents().stream()
                .filter(e -> e.getEventDate() != null && e.getEventDate().isBefore(ANGEL_TAX_CUTOFF))
                .filter(e -> e.getInstrumentType() != EquityEvent.InstrumentType.ESOP_POOL)
                .filter(e -> e.getPricePerShare() != null
                        && e.getPricePerShare().compareTo(BigDecimal.ZERO) > 0)
                .toList();

        if (preCutoffRounds.isEmpty()) {
            return;
        }

        String rounds = preCutoffRounds.stream()
                .map(e -> String.format("%s on %s",
                        e.getRoundName() != null ? e.getRoundName() : "unnamed round",
                        e.getEventDate()))
                .collect(Collectors.joining("; "));

        boolean touchesNonResidentWindow = preCutoffRounds.stream()
                .anyMatch(e -> !e.getEventDate().isBefore(NON_RESIDENT_WINDOW_START));

        findings.add(finding(company, Finding.Severity.WARNING, String.format(
                "'%s' has %d priced round(s) before 1 April 2024 (%s) and no DPIIT recognition on record. The "
                + "abolition is not retrospective: those issues remain governed by Section 56(2)(viib), and a "
                + "scrutiny or reassessment notice can still be issued for them. Treat this as possible "
                + "historical exposure, not a confirmed liability — it depends on whether the premium exceeded "
                + "the Rule 11UA fair market value and whether an exemption was claimed. To close it out, "
                + "confirm: DPIIT recognition held on each round date, the Form 2 declaration filed for that "
                + "round (the old exemption was capped at ₹25 crore of paid-up capital plus premium), a "
                + "registered valuer's report, and any notice under s.142(1) or s.148 on file.%s Have an "
                + "advisor review these rounds before treating them as clean.",
                company.getName(), preCutoffRounds.size(), rounds,
                touchesNonResidentWindow
                        ? " Note that issues from April 2023 also covered non-resident investors, so foreign "
                                + "money in that window was inside the charge."
                        : "")));
    }

    private Finding finding(Company company, Finding.Severity severity, String description) {
        return Finding.builder()
                .company(company)
                .ruleId(getRuleId())
                .category(getCategory())
                .severity(severity)
                .description(description)
                .build();
    }
}
