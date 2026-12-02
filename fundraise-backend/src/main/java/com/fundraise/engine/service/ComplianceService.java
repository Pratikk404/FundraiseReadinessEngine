package com.fundraise.engine.service;

import com.fundraise.engine.dto.FindingDto;
import com.fundraise.engine.dto.ReadinessScoreDto;
import com.fundraise.engine.entity.*;
import com.fundraise.engine.repository.*;
import com.fundraise.engine.rules.ComplianceContext;
import com.fundraise.engine.rules.RulesEngine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ComplianceService {

    private final RulesEngine rulesEngine;
    private final CompanyService companyService;
    private final EquityEventRepository equityEventRepository;
    private final EsopGrantRepository esopGrantRepository;
    private final ShareClassRepository shareClassRepository;
    private final DocumentRepository documentRepository;
    private final FindingRepository findingRepository;
    private final ReadinessScoreRepository readinessScoreRepository;
    private final RuleCoverageRepository ruleCoverageRepository;
    private final CoverageService coverageService;
    private final EmailService emailService;

    /** Category weights sum to 100, so a fully populated run averages to the plain weighted mean. */
    private static final Map<String, BigDecimal> CATEGORY_WEIGHTS = Map.of(
            "CAP_TABLE", new BigDecimal("30"),
            "DPIIT", new BigDecimal("20"),
            "ESOP", new BigDecimal("15"),
            "SHARE_STRUCTURE", new BigDecimal("15"),
            "VALUATION", new BigDecimal("10"),
            "FEMA", new BigDecimal("10"));

    /**
     * Run all compliance rules for a company.
     * Clears existing findings and generates fresh ones.
     */
    @Transactional
    public Map<String, Object> runComplianceCheck(UUID companyId, User user) {
        log.info("Running compliance check for company: {}", companyId);

        Company company = companyService.requireAccess(companyId, user);

        // Build context
        List<EquityEvent> equityEvents = equityEventRepository.findByCompanyIdOrderByEventDateAsc(companyId);
        List<EsopGrant> esopGrants = esopGrantRepository.findByCompanyId(companyId);
        List<ShareClass> shareClasses = shareClassRepository.findByCompanyId(companyId);
        List<Document> documents = documentRepository.findByCompanyId(companyId);

        ComplianceContext context = ComplianceContext.builder()
                .company(company)
                .equityEvents(equityEvents)
                .esopGrants(esopGrants)
                .shareClasses(shareClasses)
                .documents(documents)
                .build();

        // Clear old findings
        findingRepository.findByCompanyId(companyId).stream()
                .map(Finding::getId)
                .forEach(findingRepository::deleteById);

        // Run all rules, keeping each rule's own outcome
        RulesEngine.EvaluationResult evaluation = rulesEngine.assessAll(context);
        List<Finding> savedFindings = findingRepository.saveAll(evaluation.findings());

        // Persist coverage so the report can say what was and was not checked
        ruleCoverageRepository.deleteByCompanyId(companyId);
        List<RuleCoverage> savedCoverage = ruleCoverageRepository.saveAll(
                evaluation.assessments().stream()
                        .map(assessment -> RuleCoverage.builder()
                                .company(company)
                                .ruleId(assessment.ruleId())
                                .category(assessment.category())
                                .status(RuleCoverage.Status.valueOf(assessment.status().name()))
                                .reason(assessment.unchecked().isEmpty()
                                        ? null
                                        : String.join("; ", assessment.unchecked()))
                                .build())
                        .toList());

        // Compute scores by category
        Map<String, ReadinessScore> scores = computeScores(company, savedFindings);
        readinessScoreRepository.saveAll(scores.values());

        // Build response
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("companyId", companyId);
        result.put("companyName", company.getName());
        result.put("totalFindings", savedFindings.size());
        result.put("criticalCount", savedFindings.stream()
                .filter(f -> f.getSeverity() == Finding.Severity.CRITICAL).count());
        result.put("warningCount", savedFindings.stream()
                .filter(f -> f.getSeverity() == Finding.Severity.WARNING).count());
        result.put("infoCount", savedFindings.stream()
                .filter(f -> f.getSeverity() == Finding.Severity.INFO).count());
        result.put("findings", savedFindings.stream()
                .map(FindingDto::fromEntity).toList());
        result.put("scores", scores.values().stream()
                .map(s -> ReadinessScoreDto.builder()
                        .category(s.getCategory())
                        .score(s.getScore())
                        .computedAt(s.getComputedAt())
                        .build())
                .toList());

        Map<String, BigDecimal> categoryScores = new LinkedHashMap<>();
        scores.forEach((category, score) -> categoryScores.put(category, score.getScore()));
        result.put("overallScore", weightedOverall(categoryScores));
        result.put("coverage", coverageService.summarise(savedCoverage));
        result.put("ruleVersions", rulesEngine.getRuleMetadata());

        log.info("Compliance check complete: {} findings, {} scores",
                savedFindings.size(), scores.size());

        // Send email notification
        long criticalCount = savedFindings.stream()
                .filter(f -> f.getSeverity() == Finding.Severity.CRITICAL)
                .count();
        emailService.sendComplianceCheckComplete(
                company.getOwner().getEmail(),
                company.getName(),
                savedFindings.size(),
                (int) criticalCount
        );

        return result;
    }

    /**
     * Get findings for a company
     */
    public List<FindingDto> getFindings(UUID companyId, String category, User user) {
        companyService.requireAccess(companyId, user);

        List<Finding> findings;
        if (category != null && !category.isEmpty()) {
            findings = findingRepository.findByCompanyIdAndCategory(companyId, category);
        } else {
            findings = findingRepository.findByCompanyId(companyId);
        }
        return findings.stream().map(FindingDto::fromEntity).toList();
    }

    /**
     * Get the latest readiness score for each category.
     * Scores are ordered newest first, so the first row seen per category is the latest.
     */
    public List<ReadinessScoreDto> getScores(UUID companyId, User user) {
        companyService.requireAccess(companyId, user);

        Map<String, ReadinessScore> latestByCategory = new LinkedHashMap<>();
        for (ReadinessScore score : readinessScoreRepository.findByCompanyIdOrderByComputedAtDesc(companyId)) {
            latestByCategory.putIfAbsent(score.getCategory(), score);
        }

        return latestByCategory.values().stream()
                .map(s -> ReadinessScoreDto.builder()
                        .category(s.getCategory())
                        .score(s.getScore())
                        .computedAt(s.getComputedAt())
                        .build())
                .toList();
    }

    /**
     * Get score history for before/after tracking.
     * Returns scores grouped by check run (timestamp).
     */
    public List<Map<String, Object>> getScoreHistory(UUID companyId, User user) {
        companyService.requireAccess(companyId, user);

        List<ReadinessScore> allScores = readinessScoreRepository.findByCompanyIdOrderByComputedAtDesc(companyId);

        // Group by computation timestamp (rounded to second)
        Map<java.time.LocalDateTime, List<ReadinessScore>> byTimestamp = allScores.stream()
                .collect(Collectors.groupingBy(
                        s -> s.getComputedAt().withNano(0),
                        LinkedHashMap::new,
                        Collectors.toList()));

        List<Map<String, Object>> history = new ArrayList<>();
        for (var entry : byTimestamp.entrySet()) {
            Map<String, Object> run = new LinkedHashMap<>();
            run.put("computedAt", entry.getKey());

            Map<String, BigDecimal> categoryScores = new LinkedHashMap<>();

            for (ReadinessScore score : entry.getValue()) {
                categoryScores.put(score.getCategory(), score.getScore());
            }

            run.put("categoryScores", categoryScores);
            run.put("overallScore", weightedOverall(categoryScores));
            history.add(run);
        }

        return history;
    }

    /**
     * Mark a finding as resolved
     */
    @Transactional
    public void resolveFinding(Long findingId, User user) {
        Finding finding = findingRepository.findById(findingId)
                .orElseThrow(() -> new IllegalArgumentException("Finding not found: " + findingId));
        companyService.requireAccess(finding.getCompany().getId(), user);
        finding.setResolved(true);
        findingRepository.save(finding);
    }

    /**
     * Compute readiness scores by category
     */
    private Map<String, ReadinessScore> computeScores(Company company, List<Finding> findings) {
        Map<String, ReadinessScore> scores = new LinkedHashMap<>();

        // Group findings by category
        Map<String, List<Finding>> byCategory = findings.stream()
                .collect(Collectors.groupingBy(Finding::getCategory));

        // Base score per category
        BigDecimal baseScore = new BigDecimal("100");

        for (String category : CATEGORY_WEIGHTS.keySet()) {
            List<Finding> categoryFindings = byCategory.getOrDefault(category, List.of());

            // Deductions
            BigDecimal deduction = BigDecimal.ZERO;
            for (Finding f : categoryFindings) {
                if (!f.isResolved()) {
                    deduction = switch (f.getSeverity()) {
                        case CRITICAL -> deduction.add(new BigDecimal("25"));
                        case WARNING -> deduction.add(new BigDecimal("10"));
                        case INFO -> deduction.add(new BigDecimal("2"));
                    };
                }
            }

            BigDecimal score = baseScore.subtract(deduction).max(BigDecimal.ZERO);
            if (score.compareTo(new BigDecimal("100")) > 0) {
                score = new BigDecimal("100");
            }

            scores.put(category, ReadinessScore.builder()
                    .company(company)
                    .category(category)
                    .score(score.setScale(2, RoundingMode.HALF_UP))
                    .build());
        }

        return scores;
    }

    /**
     * Weighted mean over the categories present. Weights are normalised by the weight actually seen, so
     * a missing category does not silently shrink the overall score.
     */
    private BigDecimal weightedOverall(Map<String, BigDecimal> categoryScores) {
        BigDecimal weighted = BigDecimal.ZERO;
        BigDecimal totalWeight = BigDecimal.ZERO;

        for (var entry : categoryScores.entrySet()) {
            BigDecimal weight = CATEGORY_WEIGHTS.get(entry.getKey());
            if (weight == null || entry.getValue() == null) {
                continue;
            }
            weighted = weighted.add(weight.multiply(entry.getValue()));
            totalWeight = totalWeight.add(weight);
        }

        if (totalWeight.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }
        return weighted.divide(totalWeight, 2, RoundingMode.HALF_UP);
    }
}
