package com.fundraise.engine.rules;

import com.fundraise.engine.entity.Finding;

import java.time.LocalDate;
import java.util.List;

/**
 * Core interface for all compliance rules.
 * Each rule is independently testable and produces findings.
 *
 * This is the most important abstraction in the system —
 * adding a new compliance check means implementing this interface,
 * not modifying a monolithic scoring function.
 */
public interface ComplianceRule {

    /**
     * Unique identifier for this rule (e.g., "DILUTION_SUM_100")
     */
    String getRuleId();

    /**
     * Category this rule belongs to (e.g., "CAP_TABLE", "DPIIT", "FEMA", "ESOP")
     */
    String getCategory();

    /**
     * Default severity if the rule is violated
     */
    Finding.Severity getSeverity();

    /**
     * Human-readable description of what this rule checks
     */
    String getDescription();

    /**
     * The legal provision(s) this rule encodes. Recording it here means a law change is an edit to the
     * rule and its stated basis, not a silent drift between the code and the law it claims to apply.
     */
    default String getLegalBasis() {
        return "";
    }

    /**
     * The date from which the rule's current legal reading applies. Events before this date may be
     * governed by the previous position, which the rule is expected to handle explicitly.
     */
    default LocalDate getEffectiveFrom() {
        return null;
    }

    /**
     * Inputs this rule needed but did not have, phrased for a founder. Returning a non-empty list turns
     * a silent pass into an explicit {@link RuleAssessment.Status#INSUFFICIENT_EVIDENCE} outcome, which
     * is what lets a report say what it did not check.
     */
    default List<String> uncheckedInputs(ComplianceContext context) {
        return List.of();
    }

    /**
     * Evaluate this rule against the given context.
     * Returns an empty list if no issues found.
     * Returns one or more findings if issues are detected.
     */
    List<Finding> evaluate(ComplianceContext context);

    /**
     * Full outcome for one run: the findings, plus whether the rule passed, failed, or abstained.
     */
    default RuleAssessment assess(ComplianceContext context) {
        return RuleAssessment.of(getRuleId(), getCategory(), evaluate(context), uncheckedInputs(context));
    }
}
