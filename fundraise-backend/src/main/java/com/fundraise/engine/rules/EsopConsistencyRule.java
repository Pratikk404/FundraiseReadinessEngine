package com.fundraise.engine.rules;

import com.fundraise.engine.entity.Document;
import com.fundraise.engine.entity.EquityEvent;
import com.fundraise.engine.entity.EsopGrant;
import com.fundraise.engine.entity.Finding;

import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Component
/**
 * Checks that ESOP grants are consistent with the cap table.
 *
 * Common failure: founders promise ESOPs verbally or via email,
 * but never reflect them in the cap table or get board approval.
 * During diligence, investors ask for the ESOP register and
 * find mismatches.
 */
public class EsopConsistencyRule implements ComplianceRule {

    @Override
    public String getRuleId() {
        return "ESOP_CONSISTENCY";
    }

    @Override
    public String getCategory() {
        return "ESOP";
    }

    @Override
    public Finding.Severity getSeverity() {
        return Finding.Severity.CRITICAL;
    }

    @Override
    public String getDescription() {
        return "Checks that ESOP grants match the cap table and have board approval";
    }

    @Override
    public List<String> uncheckedInputs(ComplianceContext context) {
        List<String> unchecked = new ArrayList<>();

        if (context.getEsopGrants() == null || context.getEsopGrants().isEmpty()) {
            unchecked.add("ESOP grant register — no grants or promises were provided, so informal promises cannot be ruled out");
            return unchecked;
        }

        if (context.getEquityEvents().stream()
                .noneMatch(e -> e.getInstrumentType() == EquityEvent.InstrumentType.ESOP_POOL)) {
            unchecked.add("Declared ESOP pool — no pool was found in the cap table, so grants could not be measured against it");
        }

        if (!hasSchemeDocument(context)) {
            unchecked.add("ESOP scheme and shareholder approval — no scheme document was provided, so the "
                    + "special resolution behind the grants could not be verified");
        }

        return unchecked;
    }

    @Override
    public List<Finding> evaluate(ComplianceContext context) {
        List<Finding> findings = new ArrayList<>();

        List<EsopGrant> informalGrants = context.getInformalEsopGrants();
        if (!informalGrants.isEmpty()) {
            long informalShares = informalGrants.stream().mapToLong(EsopGrant::getShares).sum();
            String grantees = informalGrants.stream()
                    .map(EsopGrant::getGrantee)
                    .filter(g -> g != null)
                    .reduce((a, b) -> a + ", " + b)
                    .orElse("unknown");

            findings.add(Finding.builder()
                    .company(context.getCompany())
                    .ruleId(getRuleId())
                    .category(getCategory())
                    .severity(getSeverity())
                    .description(String.format(
                            "%d ESOP grant(s) totaling %,d shares are NOT board-approved. " +
                            "Grantees: %s. These grants must receive board resolution " +
                            "before fundraise diligence.",
                            informalGrants.size(), informalShares, grantees))
                    .build());
        }

        // Check if total ESOP grants exceed any declared ESOP pool in cap table
        long totalEsopFromGrants = context.getTotalEsopShares();
        long totalEsopFromCapTable = context.getEquityEvents().stream()
                .filter(e -> e.getInstrumentType() == EquityEvent.InstrumentType.ESOP_POOL)
                .mapToLong(EquityEvent::getSharesIssued)
                .sum();

        if (totalEsopFromCapTable > 0 && totalEsopFromGrants > totalEsopFromCapTable) {
            findings.add(Finding.builder()
                    .company(context.getCompany())
                    .ruleId(getRuleId())
                    .category(getCategory())
                    .severity(Finding.Severity.WARNING)
                    .description(String.format(
                            "ESOP grants (%,d shares) exceed the ESOP pool declared in cap table (%,d shares). " +
                            "This indicates either unauthorized grants or an insufficient pool allocation.",
                            totalEsopFromGrants, totalEsopFromCapTable))
                    .build());
        }

        addFormalityFindings(findings, context);

        return findings;
    }

    /**
     * Rule 12 formalities that do not depend on reading any document's contents: who may receive options,
     * the minimum vesting gap, and whether the scheme itself is on file.
     */
    private void addFormalityFindings(List<Finding> findings, ComplianceContext context) {
        List<EsopGrant> restrictedGrantees = context.getEsopGrants().stream()
                .filter(grant -> Boolean.TRUE.equals(grant.getPromoterOrMajorHolder()))
                .toList();

        if (!restrictedGrantees.isEmpty()) {
            addRestrictedGranteeFinding(findings, context, restrictedGrantees);
        }

        for (EsopGrant grant : context.getEsopGrants()) {
            if (grant.getGrantDate() == null || grant.getVestingDate() == null) {
                continue;
            }
            long days = ChronoUnit.DAYS.between(grant.getGrantDate(), grant.getVestingDate());
            if (days < 365) {
                findings.add(Finding.builder()
                        .company(context.getCompany())
                        .ruleId(getRuleId())
                        .category(getCategory())
                        .severity(Finding.Severity.WARNING)
                        .description(String.format(
                                "ESOP grant to %s vests after %d day(s). Rule 12(6)(a) requires at least one " +
                                "year between the grant and vesting.",
                                grant.getGrantee() != null ? grant.getGrantee() : "an unnamed grantee", days))
                        .build());
            }
        }

    }

    /**
     * Rule 12 leaves promoters and holders above 10% out of "employee"; the proviso lifts that for a
     * recognised startup for ten years from incorporation. That is a rule reading another rule's facts,
     * so the check reads the company's status directly rather than relying on evaluation order.
     */
    private void addRestrictedGranteeFinding(List<Finding> findings, ComplianceContext context,
                                             List<EsopGrant> grants) {
        String grantees = grants.stream()
                .map(EsopGrant::getGrantee)
                .filter(Objects::nonNull)
                .collect(Collectors.joining(", "));
        String who = grantees.isEmpty() ? "unnamed grantees" : grantees;
        LocalDate incorporation = context.getCompany().getIncorporationDate();

        if (!context.hasDpiitRecognition()) {
            findings.add(Finding.builder()
                    .company(context.getCompany())
                    .ruleId(getRuleId())
                    .category(getCategory())
                    .severity(Finding.Severity.CRITICAL)
                    .description(String.format(
                            "%d ESOP grant(s) to promoters or holders above 10%% (%s). Rule 12 excludes them from " +
                            "the definition of employee, so these options are not valid without DPIIT recognition.",
                            grants.size(), who))
                    .build());
            return;
        }

        if (incorporation == null) {
            findings.add(Finding.builder()
                    .company(context.getCompany())
                    .ruleId(getRuleId())
                    .category(getCategory())
                    .severity(Finding.Severity.WARNING)
                    .description(String.format(
                            "%d ESOP grant(s) go to promoters or holders above 10%% (%s). The Rule 12 relaxation " +
                            "runs ten years from incorporation, and the incorporation date is not recorded.",
                            grants.size(), who))
                    .build());
            return;
        }

        long ageInYears = ChronoUnit.YEARS.between(incorporation, LocalDate.now());
        if (ageInYears > 10) {
            findings.add(Finding.builder()
                    .company(context.getCompany())
                    .ruleId(getRuleId())
                    .category(getCategory())
                    .severity(Finding.Severity.CRITICAL)
                    .description(String.format(
                            "%d ESOP grant(s) go to promoters or holders above 10%% (%s), and the company is %d " +
                            "years from incorporation. The Rule 12 relaxation runs only ten years from " +
                            "incorporation, so these grants are no longer covered.",
                            grants.size(), who, ageInYears))
                    .build());
            return;
        }

        findings.add(Finding.builder()
                .company(context.getCompany())
                .ruleId(getRuleId())
                .category(getCategory())
                .severity(Finding.Severity.INFO)
                .description(String.format(
                        "%d ESOP grant(s) go to promoters or holders above 10%% (%s). Rule 12 permits this for a " +
                        "recognised startup until %s, and both conditions currently hold.",
                        grants.size(), who, incorporation.plusYears(10)))
                .build());
    }

    private boolean hasSchemeDocument(ComplianceContext context) {
        return context.getDocuments().stream()
                .anyMatch(doc -> doc.getType() == Document.DocumentType.ESOP_SCHEME);
    }
}
