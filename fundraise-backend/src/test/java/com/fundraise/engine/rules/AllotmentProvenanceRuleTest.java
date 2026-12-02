package com.fundraise.engine.rules;

import com.fundraise.engine.entity.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AllotmentProvenanceRuleTest {

    private AllotmentProvenanceRule rule;
    private Company company;

    @BeforeEach
    void setUp() {
        rule = new AllotmentProvenanceRule();
        company = Company.builder()
                .id(java.util.UUID.randomUUID())
                .name("Provenance Test Ltd")
                .incorporationDate(LocalDate.of(2022, 1, 1))
                .dpiitStatus(Company.DpiitStatus.RECOGNIZED)
                .build();
    }

    @Test
    @DisplayName("A complete, correctly ordered chain produces no findings")
    void completeChainPasses() {
        List<Finding> findings = rule.evaluate(context(List.of(
                event(EquityEvent.InstrumentType.PREFERRED_A, LocalDate.of(2024, 3, 1),
                        LocalDate.of(2024, 2, 20), LocalDate.of(2024, 2, 15), LocalDate.of(2024, 2, 25),
                        LocalDate.of(2024, 3, 10), LocalDate.of(2024, 3, 12), LocalDate.of(2024, 3, 20)))));

        assertTrue(findings.isEmpty(), "Should be clean: " + findings);
    }

    @Test
    @DisplayName("PAS-3 filed 20 days after a private placement is CRITICAL (15-day limit)")
    void latePas3ForPrivatePlacement() {
        List<Finding> findings = rule.evaluate(context(List.of(
                event(EquityEvent.InstrumentType.PREFERRED_A, LocalDate.of(2024, 3, 1),
                        LocalDate.of(2024, 2, 20), LocalDate.of(2024, 2, 15), LocalDate.of(2024, 2, 25),
                        LocalDate.of(2024, 3, 21), LocalDate.of(2024, 3, 12), LocalDate.of(2024, 3, 20)))));

        Finding late = findings.stream()
                .filter(f -> f.getSeverity() == Finding.Severity.CRITICAL)
                .filter(f -> f.getDescription().contains("PAS-3"))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Expected a late PAS-3 finding: " + findings));

        assertTrue(late.getDescription().contains("15 days"), late.getDescription());
    }

    @Test
    @DisplayName("The same 20-day PAS-3 delay is fine for a general allotment")
    void twentyDaysIsFineForGeneralAllotment() {
        List<Finding> findings = rule.evaluate(context(List.of(
                event(EquityEvent.InstrumentType.COMMON, LocalDate.of(2024, 3, 1),
                        LocalDate.of(2024, 2, 20), null, LocalDate.of(2024, 2, 25),
                        LocalDate.of(2024, 3, 21), null, LocalDate.of(2024, 3, 20)))));

        assertTrue(findings.isEmpty(), "General allotments get 30 days: " + findings);
    }

    @Test
    @DisplayName("A board resolution dated after the allotment is CRITICAL")
    void backdatedAllotmentIsCritical() {
        List<Finding> findings = rule.evaluate(context(List.of(
                event(EquityEvent.InstrumentType.PREFERRED_A, LocalDate.of(2024, 3, 1),
                        LocalDate.of(2024, 3, 5), LocalDate.of(2024, 2, 15), LocalDate.of(2024, 2, 25),
                        LocalDate.of(2024, 3, 10), LocalDate.of(2024, 3, 12), LocalDate.of(2024, 3, 20)))));

        assertTrue(findings.stream()
                        .anyMatch(f -> f.getSeverity() == Finding.Severity.CRITICAL
                                && f.getDescription().contains("before the board resolution")),
                "Should flag the backdated allotment: " + findings);
    }

    @Test
    @DisplayName("Allotment before the money arrives is CRITICAL")
    void allotmentBeforeFundsIsCritical() {
        List<Finding> findings = rule.evaluate(context(List.of(
                event(EquityEvent.InstrumentType.PREFERRED_A, LocalDate.of(2024, 3, 1),
                        LocalDate.of(2024, 2, 20), LocalDate.of(2024, 2, 15), LocalDate.of(2024, 3, 5),
                        LocalDate.of(2024, 3, 10), LocalDate.of(2024, 3, 12), LocalDate.of(2024, 3, 20)))));

        assertTrue(findings.stream()
                        .anyMatch(f -> f.getSeverity() == Finding.Severity.CRITICAL
                                && f.getDescription().contains("precedes receipt")),
                "Should flag allotment before funds: " + findings);
    }

    @Test
    @DisplayName("MGT-14 filed 50 days after the resolution is a WARNING")
    void lateMgt14() {
        List<Finding> findings = rule.evaluate(context(List.of(
                event(EquityEvent.InstrumentType.PREFERRED_A, LocalDate.of(2024, 3, 1),
                        LocalDate.of(2024, 2, 1), LocalDate.of(2024, 1, 1), LocalDate.of(2024, 1, 5),
                        LocalDate.of(2024, 3, 10), LocalDate.of(2024, 2, 20), LocalDate.of(2024, 3, 20)))));

        assertTrue(findings.stream().anyMatch(f -> f.getDescription().contains("MGT-14")),
                "Should flag the late MGT-14: " + findings);
    }

    @Test
    @DisplayName("An incomplete record is a WARNING naming the missing link")
    void incompleteRecordWarns() {
        List<Finding> findings = rule.evaluate(context(List.of(
                event(EquityEvent.InstrumentType.PREFERRED_A, LocalDate.of(2024, 3, 1),
                        null, null, LocalDate.of(2024, 2, 25), LocalDate.of(2024, 3, 10), null, null))));

        assertTrue(findings.stream()
                        .anyMatch(f -> f.getDescription().contains("no board resolution date")),
                "Should name the missing authority: " + findings);
    }

    @Test
    @DisplayName("No provenance at all is an abstention, not a pass and not a breach")
    void noProvenanceAbstains() {
        ComplianceContext context = context(List.of(
                event(EquityEvent.InstrumentType.PREFERRED_A, LocalDate.of(2024, 3, 1),
                        null, null, null, null, null, null)));

        RuleAssessment assessment = rule.assess(context);

        assertEquals(RuleAssessment.Status.INSUFFICIENT_EVIDENCE, assessment.status());
        assertTrue(assessment.findings().isEmpty(), "Should not invent a breach");
        assertTrue(assessment.unchecked().stream().anyMatch(reason -> reason.contains("chain of title")),
                "Should say what could not be checked: " + assessment.unchecked());
    }

    private ComplianceContext context(List<EquityEvent> events) {
        return ComplianceContext.builder()
                .company(company)
                .equityEvents(events)
                .esopGrants(List.of())
                .shareClasses(List.of())
                .documents(List.of())
                .build();
    }

    private EquityEvent event(EquityEvent.InstrumentType type, LocalDate allotment,
                              LocalDate board, LocalDate special, LocalDate funds,
                              LocalDate pas3, LocalDate mgt14, LocalDate register) {
        return EquityEvent.builder()
                .company(company)
                .roundName("Seed")
                .instrumentType(type)
                .sharesIssued(1_000_000L)
                .pricePerShare(new BigDecimal("10.00"))
                .eventDate(allotment)
                .boardResolutionDate(board)
                .specialResolutionDate(special)
                .fundsReceivedDate(funds)
                .pas3FiledDate(pas3)
                .mgt14FiledDate(mgt14)
                .registerEntryDate(register)
                .nonResidentInvestor(Boolean.FALSE)
                .build();
    }
}
