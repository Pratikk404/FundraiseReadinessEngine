package com.fundraise.engine.rules;

import com.fundraise.engine.entity.Company;
import com.fundraise.engine.entity.Finding;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
/**
 * Checks that total equity across all events sums to exactly 100%.
 *
 * Common failure: founders forget ESOP top-ups, or spreadsheet drift
 * causes cumulative issuance to not match total authorized shares.
 *
 * This is the #1 most common cap table error in Indian startups.
 */
public class DilutionSumRule implements ComplianceRule {

    private static final double TOLERANCE = 0.01; // 0.01% tolerance for rounding

    @Override
    public String getRuleId() {
        return "DILUTION_SUM_100";
    }

    @Override
    public String getCategory() {
        return "CAP_TABLE";
    }

    @Override
    public Finding.Severity getSeverity() {
        return Finding.Severity.CRITICAL;
    }

    @Override
    public String getDescription() {
        return "Verifies that total equity across all events sums to 100% of authorized shares";
    }

    @Override
    public List<String> uncheckedInputs(ComplianceContext context) {
        List<String> unchecked = new ArrayList<>();
        if (context.getEquityEvents() == null || context.getEquityEvents().isEmpty()) {
            unchecked.add("Cap table equity events — no issuance data was provided, so the 100% test could not run");
        } else if (context.getTotalSharesFromClass() <= 0) {
            unchecked.add("Authorised capital by share class — without it the issued total cannot be compared to 100%");
        }
        return unchecked;
    }

    @Override
    public List<Finding> evaluate(ComplianceContext context) {
        List<Finding> findings = new ArrayList<>();

        long totalIssued = context.getTotalSharesIssued();
        long totalFromClass = context.getTotalSharesFromClass();

        // If we have share class data, compare against it
        if (totalFromClass > 0) {
            double percentage = (double) totalIssued / totalFromClass * 100;
            double deviation = Math.abs(percentage - 100.0);

            if (deviation > TOLERANCE) {
                findings.add(Finding.builder()
                        .company(context.getCompany())
                        .ruleId(getRuleId())
                        .category(getCategory())
                        .severity(getSeverity())
                        .description(String.format(
                                "Equity issuance sums to %.2f%% of authorized shares (expected 100%%). " +
                                "Total issued: %,d shares, Authorized: %,d shares. " +
                                "This indicates spreadsheet drift or missing ESOP top-ups.",
                                percentage, totalIssued, totalFromClass))
                        .build());
            }
        }

        // ESOP grants are deliberately not reported here: EsopConsistencyRule owns that finding, and
        // reporting it twice deducted points in two categories for a single issue.
        return findings;
    }
}
