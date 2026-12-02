package com.fundraise.engine.rules;

import com.fundraise.engine.entity.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FemaFcgprRuleTest {

    private FemaFcgprRule rule;
    private Company company;

    @BeforeEach
    void setUp() {
        rule = new FemaFcgprRule();
        company = Company.builder()
                .id(java.util.UUID.randomUUID())
                .name("FEMA Test Ltd")
                .incorporationDate(LocalDate.of(2022, 1, 1))
                .dpiitStatus(Company.DpiitStatus.RECOGNIZED)
                .build();
    }

    @Test
    @DisplayName("FC-GPR filed 50 days after issue is CRITICAL")
    void lateFcgprIsCritical() {
        List<Finding> findings = rule.evaluate(context(
                List.of(event(LocalDate.of(2024, 3, 1), LocalDate.of(2024, 4, 20), Boolean.TRUE)),
                List.of()));

        Finding late = findings.stream()
                .filter(f -> f.getSeverity() == Finding.Severity.CRITICAL)
                .findFirst()
                .orElseThrow(() -> new AssertionError("Expected a critical FC-GPR finding: " + findings));

        assertTrue(late.getDescription().contains("FC-GPR"), late.getDescription());
        assertTrue(late.getDescription().contains("compounding"), "Should point at the cure");
    }

    @Test
    @DisplayName("A timely FC-GPR with a valuation report passes")
    void timelyFilingPasses() {
        ComplianceContext context = context(
                List.of(event(LocalDate.of(2024, 3, 1), LocalDate.of(2024, 3, 25), Boolean.TRUE)),
                List.of(Document.builder()
                        .company(company)
                        .type(Document.DocumentType.VALUATION_REPORT)
                        .filename("valuation-report.pdf")
                        .build()));

        RuleAssessment assessment = rule.assess(context);

        assertEquals(RuleAssessment.Status.PASS, assessment.status(), assessment.findings().toString());
        assertTrue(assessment.findings().isEmpty());
    }

    @Test
    @DisplayName("No FC-GPR on record after the window closes is a WARNING")
    void missingFcgprWarns() {
        List<Finding> findings = rule.evaluate(context(
                List.of(event(LocalDate.of(2024, 3, 1), null, Boolean.TRUE)),
                List.of()));

        assertTrue(findings.stream()
                        .anyMatch(f -> f.getDescription().contains("No FC-GPR filing")),
                "Should flag the missing filing: " + findings);
    }

    @Test
    @DisplayName("A recent non-resident allotment is not flagged before the window closes")
    void recentAllotmentIsNotFlagged() {
        List<Finding> findings = rule.evaluate(context(
                List.of(event(LocalDate.now(), null, Boolean.TRUE)),
                List.of()));

        assertTrue(findings.isEmpty(), "The 30-day window is still open: " + findings);
    }

    @Test
    @DisplayName("Unrecorded residency is an abstention, not a domestic assumption")
    void unknownResidencyAbstains() {
        RuleAssessment assessment = rule.assess(context(
                List.of(event(LocalDate.of(2024, 3, 1), null, null)),
                List.of()));

        assertEquals(RuleAssessment.Status.INSUFFICIENT_EVIDENCE, assessment.status());
        assertTrue(assessment.unchecked().stream().anyMatch(reason -> reason.contains("residency")),
                "Should name residency as the missing input: " + assessment.unchecked());
    }

    @Test
    @DisplayName("All-domestic rounds pass without a valuation report")
    void domesticRoundsPass() {
        RuleAssessment assessment = rule.assess(context(
                List.of(event(LocalDate.of(2024, 3, 1), null, Boolean.FALSE)),
                List.of()));

        assertEquals(RuleAssessment.Status.PASS, assessment.status());
        assertTrue(assessment.unchecked().isEmpty());
    }

    private ComplianceContext context(List<EquityEvent> events, List<Document> documents) {
        return ComplianceContext.builder()
                .company(company)
                .equityEvents(events)
                .esopGrants(List.of())
                .shareClasses(List.of())
                .documents(documents)
                .build();
    }

    private EquityEvent event(LocalDate issuance, LocalDate fcgpr, Boolean nonResident) {
        return EquityEvent.builder()
                .company(company)
                .roundName("Seed")
                .instrumentType(EquityEvent.InstrumentType.PREFERRED_A)
                .sharesIssued(1_000_000L)
                .pricePerShare(new BigDecimal("10.00"))
                .eventDate(issuance)
                .fcgprFiledDate(fcgpr)
                .nonResidentInvestor(nonResident)
                .build();
    }
}
