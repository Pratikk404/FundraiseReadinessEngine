package com.fundraise.engine.rules;

import com.fundraise.engine.entity.Finding;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The Rules Engine orchestrates all compliance rules.
 * It discovers all ComplianceRule beans and evaluates them against the context.
 *
 * Adding a new rule = creating a new @Component class implementing ComplianceRule.
 * No changes to this engine are needed.
 */
@Component
@Slf4j
public class RulesEngine {

    private final List<ComplianceRule> rules;

    public RulesEngine(List<ComplianceRule> rules) {
        this.rules = rules;
        log.info("Rules Engine initialized with {} rules: {}",
                rules.size(),
                rules.stream().map(ComplianceRule::getRuleId).toList());
    }

    /**
     * Per-rule outcomes for one run, so a report can distinguish "checked and clean" from "could not
     * check".
     */
    public record EvaluationResult(List<Finding> findings, List<RuleAssessment> assessments) {
    }

    /**
     * Evaluate every rule and keep each rule's own outcome.
     */
    public EvaluationResult assessAll(ComplianceContext context) {
        List<RuleAssessment> assessments = new ArrayList<>();
        List<Finding> allFindings = new ArrayList<>();

        for (ComplianceRule rule : rules) {
            RuleAssessment assessment;
            try {
                log.debug("Evaluating rule: {} ({})", rule.getRuleId(), rule.getDescription());
                assessment = rule.assess(context);
                log.debug("Rule {} finished as {} with {} finding(s)",
                        rule.getRuleId(), assessment.status(), assessment.findings().size());
            } catch (Exception e) {
                log.error("Error evaluating rule {}: {}", rule.getRuleId(), e.getMessage(), e);
                // A broken rule is an abstention, not a pass, and the user is told which rule it was.
                Finding error = Finding.builder()
                        .company(context.getCompany())
                        .ruleId(rule.getRuleId())
                        .category(rule.getCategory())
                        .severity(Finding.Severity.INFO)
                        .description(String.format(
                                "Rule '%s' could not be evaluated due to an internal error: %s",
                                rule.getRuleId(), e.getMessage()))
                        .build();
                assessment = new RuleAssessment(rule.getRuleId(), rule.getCategory(),
                        RuleAssessment.Status.INSUFFICIENT_EVIDENCE, List.of(error),
                        List.of("Rule failed to run: " + e.getMessage()));
            }
            assessments.add(assessment);
            allFindings.addAll(assessment.findings());
        }

        log.info("Rules evaluation complete: {} findings, {} passed, {} insufficient evidence",
                allFindings.size(),
                assessments.stream().filter(a -> a.status() == RuleAssessment.Status.PASS).count(),
                assessments.stream().filter(a -> a.status() == RuleAssessment.Status.INSUFFICIENT_EVIDENCE).count());

        return new EvaluationResult(allFindings, assessments);
    }

    /**
     * Evaluate all rules against the given context.
     * Returns a complete list of findings (may be empty if all checks pass).
     */
    public List<Finding> evaluateAll(ComplianceContext context) {
        return assessAll(context).findings();
    }

    /**
     * Get all registered rules (for dashboard display)
     */
    public List<ComplianceRule> getRules() {
        return List.copyOf(rules);
    }

    /**
     * Rule ids with the legal basis and effective date each rule was written against, so a report can
     * say which version of the law produced its findings.
     */
    public List<Map<String, Object>> getRuleMetadata() {
        return rules.stream().map(rule -> {
            Map<String, Object> metadata = new LinkedHashMap<>();
            metadata.put("ruleId", rule.getRuleId());
            metadata.put("category", rule.getCategory());
            metadata.put("effectiveFrom", rule.getEffectiveFrom());
            metadata.put("legalBasis", rule.getLegalBasis());
            return metadata;
        }).toList();
    }
}
