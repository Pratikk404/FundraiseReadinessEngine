package com.fundraise.engine.rules;

import com.fundraise.engine.entity.Finding;

import java.util.List;

/**
 * The outcome of one rule for one run.
 *
 * A rule that could not check something reports it here instead of returning no findings, because an
 * empty finding list is indistinguishable from a clean pass. {@code INSUFFICIENT_EVIDENCE} is the
 * explicit abstention: the rule ran, but the inputs it needed were not provided.
 */
public record RuleAssessment(String ruleId,
                             String category,
                             Status status,
                             List<Finding> findings,
                             List<String> unchecked) {

    public enum Status { PASS, FAIL, INSUFFICIENT_EVIDENCE }

    public RuleAssessment {
        findings = List.copyOf(findings);
        unchecked = List.copyOf(unchecked);
    }

    /**
     * An INFO finding is a note, not a failure: it neither fails the rule nor turns an abstention into
     * a pass.
     */
    public static RuleAssessment of(String ruleId, String category,
                                    List<Finding> findings, List<String> unchecked) {
        boolean failed = findings.stream().anyMatch(f ->
                f.getSeverity() == Finding.Severity.CRITICAL
                        || f.getSeverity() == Finding.Severity.WARNING);

        Status status = failed
                ? Status.FAIL
                : unchecked.isEmpty() ? Status.PASS : Status.INSUFFICIENT_EVIDENCE;

        return new RuleAssessment(ruleId, category, status, findings, unchecked);
    }
}
