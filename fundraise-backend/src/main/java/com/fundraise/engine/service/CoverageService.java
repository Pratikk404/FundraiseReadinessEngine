package com.fundraise.engine.service;

import com.fundraise.engine.entity.RuleCoverage;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Turns per-rule coverage rows into the summary a report and the check response both use, so the
 * "what we did not check" section cannot drift between the two.
 */
@Service
public class CoverageService {

    public Map<String, Object> summarise(List<RuleCoverage> rows) {
        List<Map<String, Object>> notChecked = rows.stream()
                .filter(row -> row.getStatus() == RuleCoverage.Status.INSUFFICIENT_EVIDENCE)
                .map(row -> {
                    Map<String, Object> entry = new LinkedHashMap<>();
                    entry.put("ruleId", row.getRuleId());
                    entry.put("reason", row.getReason());
                    return entry;
                })
                .toList();

        Map<String, Object> coverage = new LinkedHashMap<>();
        coverage.put("rulesRun", rows.size());
        coverage.put("checkedCount", rows.size() - notChecked.size());
        coverage.put("notChecked", notChecked);
        return coverage;
    }

    public boolean hasGaps(List<RuleCoverage> rows) {
        return rows.stream().anyMatch(row -> row.getStatus() == RuleCoverage.Status.INSUFFICIENT_EVIDENCE);
    }
}
