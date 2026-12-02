package com.fundraise.engine.rules;

import com.fundraise.engine.entity.EquityEvent;
import com.fundraise.engine.entity.Finding;
import com.fundraise.engine.entity.ShareClass;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Component
/**
 * Checks that share classes declared in incorporation documents are consistent with the cap table.
 *
 * Runs in both directions: a class declared but never issued, and an instrument type issued with no
 * declared class. The second is the provenance gap investors actually ask about — shares on the cap
 * table with no authority behind them.
 *
 * Class names drift ("Series A CCPS" vs "Compulsory Convertible Preference Shares (Series A)"), so
 * names are mapped through a controlled vocabulary. A name that cannot be mapped is reported rather
 * than silently treated as ordinary equity.
 */
public class ShareClassConsistencyRule implements ComplianceRule {

    @Override
    public String getRuleId() {
        return "SHARE_CLASS_CONSISTENCY";
    }

    @Override
    public String getCategory() {
        return "SHARE_STRUCTURE";
    }

    @Override
    public Finding.Severity getSeverity() {
        return Finding.Severity.WARNING;
    }

    @Override
    public String getDescription() {
        return "Checks that share classes in the cap table and the incorporation documents match, in both directions";
    }

    @Override
    public List<String> uncheckedInputs(ComplianceContext context) {
        List<String> unchecked = new ArrayList<>();
        if (context.getShareClasses() == null || context.getShareClasses().isEmpty()) {
            unchecked.add("Declared share classes (MOA/AOA) — nothing to align the cap table against");
        }
        if (context.getEquityEvents() == null || context.getEquityEvents().isEmpty()) {
            unchecked.add("Cap table equity events — no issued classes to compare against the documents");
        }
        return unchecked;
    }

    @Override
    public List<Finding> evaluate(ComplianceContext context) {
        List<Finding> findings = new ArrayList<>();

        Map<String, Long> classShares = context.getShareClasses().stream()
                .filter(sc -> sc.getTotalShares() != null)
                .collect(Collectors.toMap(
                        ShareClass::getClassName,
                        ShareClass::getTotalShares,
                        Long::sum,
                        LinkedHashMap::new));

        Map<EquityEvent.InstrumentType, Long> eventShares = context.getEquityEvents().stream()
                .collect(Collectors.groupingBy(
                        EquityEvent::getInstrumentType,
                        Collectors.summingLong(EquityEvent::getSharesIssued)));

        long totalFromClass = classShares.values().stream().mapToLong(Long::longValue).sum();
        long totalFromEvents = eventShares.values().stream().mapToLong(Long::longValue).sum();

        if (!classShares.isEmpty() && totalFromEvents > 0 && totalFromClass != totalFromEvents) {
            findings.add(Finding.builder()
                    .company(context.getCompany())
                    .ruleId(getRuleId())
                    .category(getCategory())
                    .severity(Finding.Severity.WARNING)
                    .description(String.format(
                            "Total shares from share classes (%,d) does not match total from equity events (%,d). " +
                            "This indicates inconsistency between incorporation documents and cap table.",
                            totalFromClass, totalFromEvents))
                    .build());
        }

        // Coverage already reports a missing document set; every class would otherwise be flagged.
        if (classShares.isEmpty()) {
            return findings;
        }

        Set<EquityEvent.InstrumentType> declaredTypes = EnumSet.noneOf(EquityEvent.InstrumentType.class);

        for (ShareClass shareClass : context.getShareClasses()) {
            EquityEvent.InstrumentType type = instrumentTypeFromClass(shareClass.getClassName());

            if (type == null) {
                findings.add(Finding.builder()
                        .company(context.getCompany())
                        .ruleId(getRuleId())
                        .category(getCategory())
                        .severity(Finding.Severity.INFO)
                        .description(String.format(
                                "Share class '%s' could not be mapped to a known instrument type. " +
                                "Confirm the naming so it can be matched against the cap table.",
                                shareClass.getClassName()))
                        .build());
                continue;
            }

            declaredTypes.add(type);

            if (!eventShares.containsKey(type)) {
                findings.add(Finding.builder()
                        .company(context.getCompany())
                        .ruleId(getRuleId())
                        .category(getCategory())
                        .severity(Finding.Severity.INFO)
                        .description(String.format(
                                "Share class '%s' is declared in documents but has no corresponding " +
                                "equity events in the cap table.",
                                shareClass.getClassName()))
                        .build());
            }
        }

        // Reverse direction: shares issued under a type no document declares.
        for (var entry : eventShares.entrySet()) {
            if (entry.getValue() > 0 && !declaredTypes.contains(entry.getKey())) {
                findings.add(Finding.builder()
                        .company(context.getCompany())
                        .ruleId(getRuleId())
                        .category(getCategory())
                        .severity(Finding.Severity.WARNING)
                        .description(String.format(
                                "%,d shares are issued as %s but no share class of that type is declared in " +
                                "the incorporation documents. Every issued class should trace to an authorised class.",
                                entry.getValue(), entry.getKey()))
                        .build());
            }
        }

        return findings;
    }

    /**
     * Maps a free-text class name onto the instrument vocabulary. Returns null when the name is not
     * recognisable, so the caller can report it instead of guessing.
     */
    private EquityEvent.InstrumentType instrumentTypeFromClass(String className) {
        if (className == null) {
            return null;
        }

        String normalized = className.toUpperCase(Locale.ROOT)
                .replace('_', ' ')
                .replace('-', ' ')
                .trim();

        if (normalized.contains("ESOP") || normalized.contains("OPTION") || normalized.contains("EMPLOYEE")) {
            return EquityEvent.InstrumentType.ESOP_POOL;
        }
        if (normalized.contains("CONVERTIBLE NOTE") || normalized.contains("NOTE")) {
            return EquityEvent.InstrumentType.CONVERTIBLE_NOTE;
        }
        if (normalized.contains("SAFE")) {
            return EquityEvent.InstrumentType.SAFE;
        }
        if (normalized.contains("SERIES B") || normalized.contains("PREF B") || normalized.contains("PREFERRED B")) {
            return EquityEvent.InstrumentType.PREFERRED_B;
        }
        if (normalized.contains("SERIES A") || normalized.contains("PREF A") || normalized.contains("PREFERRED")
                || normalized.contains("CCPS") || normalized.contains("PREFERENCE")) {
            return EquityEvent.InstrumentType.PREFERRED_A;
        }
        if (normalized.contains("ORDINARY") || normalized.contains("COMMON") || normalized.contains("EQUITY")) {
            return EquityEvent.InstrumentType.COMMON;
        }
        return null;
    }
}
