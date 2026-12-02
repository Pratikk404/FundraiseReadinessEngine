package com.fundraise.engine.rules;

import com.fundraise.engine.entity.Company;
import com.fundraise.engine.entity.EquityEvent;
import com.fundraise.engine.entity.Finding;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DpiitRecognitionRuleTest {

    private DpiitRecognitionRule rule;

    @BeforeEach
    void setUp() {
        rule = new DpiitRecognitionRule();
    }

    @Nested
    @DisplayName("Current rounds after the angel tax abolition")
    class CurrentRounds {

        @Test
        @DisplayName("No findings when a recognised company is inside the ten-year window")
        void noFindingsWhenRecentlyRecognized() {
            List<Finding> findings = rule.evaluate(context(
                    company(Company.DpiitStatus.RECOGNIZED, LocalDate.of(2023, 3, 15), LocalDate.of(2023, 4, 1)),
                    List.of()));

            assertTrue(findings.isEmpty(), "Should have no findings, but got: " + findings);
        }

        @Test
        @DisplayName("Missing recognition is INFO, not a critical angel tax exposure")
        void notRecognizedIsInfo() {
            List<Finding> findings = rule.evaluate(context(
                    company(Company.DpiitStatus.NOT_RECOGNIZED, LocalDate.of(2024, 1, 10), null),
                    List.of()));

            assertEquals(1, findings.size(), "Should be a single informational finding: " + findings);
            Finding finding = findings.get(0);
            assertEquals(Finding.Severity.INFO, finding.getSeverity());
            assertTrue(finding.getDescription().contains("1 April 2024"),
                    "Should state the cutoff for the abolition");
            assertTrue(finding.getDescription().contains("s.140"),
                    "Should name the benefit recognition still unlocks");
            assertFalse(finding.getDescription().contains("exposes the company to angel tax"),
                    "Should no longer claim current angel tax exposure");
        }

        @Test
        @DisplayName("No historical finding when every priced round is after the cutoff")
        void postCutoffRoundsAreNotFlaggedHistorically() {
            Company company = company(Company.DpiitStatus.NOT_RECOGNIZED, LocalDate.of(2024, 1, 10), null);

            List<Finding> findings = rule.evaluate(context(company, List.of(
                    event(company, "Angel", EquityEvent.InstrumentType.PREFERRED_A,
                            new BigDecimal("20.00"), LocalDate.of(2025, 1, 1)))));

            assertEquals(1, findings.size(), "Only the recognition INFO should fire: " + findings);
            assertEquals(Finding.Severity.INFO, findings.get(0).getSeverity());
        }
    }

    @Nested
    @DisplayName("Historical exposure on pre-cutoff rounds")
    class HistoricalExposure {

        @Test
        @DisplayName("Warns about rounds priced before 1 April 2024 when no recognition is on record")
        void warnsOnPreCutoffRounds() {
            Company company = company(Company.DpiitStatus.NOT_RECOGNIZED, LocalDate.of(2024, 1, 10), null);

            List<Finding> findings = rule.evaluate(context(company, List.of(
                    event(company, "Angel", EquityEvent.InstrumentType.PREFERRED_A,
                            new BigDecimal("20.00"), LocalDate.of(2024, 2, 1)))));

            Finding historical = findings.stream()
                    .filter(f -> f.getSeverity() == Finding.Severity.WARNING)
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("Expected a historical exposure warning: " + findings));

            assertTrue(historical.getDescription().contains("not retrospective"),
                    "Should explain the abolition is not retrospective");
            assertTrue(historical.getDescription().contains("Angel"),
                    "Should name the affected round");
            assertTrue(historical.getDescription().contains("possible"),
                    "Should present exposure as possible, not confirmed");
        }

        @Test
        @DisplayName("Notes the non-resident window for issues from April 2023")
        void mentionsNonResidentWindow() {
            Company company = company(Company.DpiitStatus.NOT_RECOGNIZED, LocalDate.of(2023, 1, 10), null);

            List<Finding> findings = rule.evaluate(context(company, List.of(
                    event(company, "Seed", EquityEvent.InstrumentType.PREFERRED_A,
                            new BigDecimal("15.00"), LocalDate.of(2023, 9, 1)))));

            assertTrue(findings.stream()
                            .anyMatch(f -> f.getDescription().contains("non-resident")),
                    "Should mention that April 2023 also brought non-resident money into the charge: " + findings);
        }

        @Test
        @DisplayName("ESOP pool reservations before the cutoff are not treated as priced rounds")
        void esopPoolIsNotAPricedRound() {
            Company company = company(Company.DpiitStatus.NOT_RECOGNIZED, LocalDate.of(2024, 1, 10), null);

            List<Finding> findings = rule.evaluate(context(company, List.of(
                    event(company, "ESOP Pool", EquityEvent.InstrumentType.ESOP_POOL,
                            new BigDecimal("5.00"), LocalDate.of(2024, 1, 15)))));

            assertEquals(1, findings.size(), "ESOP pool should not trigger historical exposure: " + findings);
        }
    }

    @Nested
    @DisplayName("Startup window and unknown status")
    class StatusAndWindow {

        @Test
        @DisplayName("WARNING when the company is more than ten years past incorporation")
        void warnsWhenStartupStatusCeased() {
            List<Finding> findings = rule.evaluate(context(
                    company(Company.DpiitStatus.RECOGNIZED, LocalDate.of(2014, 1, 1), LocalDate.of(2015, 1, 1)),
                    List.of()));

            assertFalse(findings.isEmpty(), "Should warn that startup status has ceased");
            Finding finding = findings.get(0);
            assertEquals(Finding.Severity.WARNING, finding.getSeverity());
            assertTrue(finding.getDescription().contains("ceased to be a startup"),
                    "Description should say startup status has ceased: " + finding.getDescription());
            assertTrue(finding.getDescription().contains("ten-year window"),
                    "Description should reference the ten-year window");
        }

        @Test
        @DisplayName("Missing incorporation date is reported instead of silently skipped")
        void missingIncorporationDateIsReported() {
            List<Finding> findings = rule.evaluate(context(
                    company(Company.DpiitStatus.RECOGNIZED, null, LocalDate.of(2023, 4, 1)),
                    List.of()));

            assertEquals(1, findings.size(), "Should report the unverifiable window: " + findings);
            assertTrue(findings.get(0).getDescription().contains("incorporation date"),
                    "Should name the missing input");
        }

        @Test
        @DisplayName("WARNING finding when DPIIT status is unknown")
        void warningFindingWhenStatusUnknown() {
            List<Finding> findings = rule.evaluate(context(
                    company(Company.DpiitStatus.UNKNOWN, LocalDate.of(2023, 1, 1), null),
                    List.of()));

            assertFalse(findings.isEmpty(), "Should have findings for unknown status");
            assertEquals(Finding.Severity.WARNING, findings.get(0).getSeverity());
            assertTrue(findings.get(0).getDescription().contains("UNKNOWN"),
                    "Description should mention UNKNOWN status");
            assertTrue(findings.get(0).getDescription().contains("startupindia.gov.in"),
                    "Description should reference DPIIT portal");
        }
    }

    @Test
    @DisplayName("Rule metadata records the legal basis and effective date")
    void ruleMetadata() {
        assertEquals("DPIIT_RECOGNITION", rule.getRuleId());
        assertEquals("DPIIT", rule.getCategory());
        assertEquals(Finding.Severity.WARNING, rule.getSeverity());
        assertEquals(LocalDate.of(2024, 4, 1), rule.getEffectiveFrom());
        assertTrue(rule.getLegalBasis().contains("56(2)(viib)"),
                "Legal basis should cite the abolished provision");
        assertNotNull(rule.getDescription());
    }

    private Company company(Company.DpiitStatus status, LocalDate incorporation, LocalDate recognition) {
        return Company.builder()
                .id(java.util.UUID.randomUUID())
                .name("Test Startup")
                .incorporationDate(incorporation)
                .dpiitStatus(status)
                .dpiitRecognitionDate(recognition)
                .build();
    }

    private ComplianceContext context(Company company, List<EquityEvent> events) {
        return ComplianceContext.builder()
                .company(company)
                .equityEvents(events)
                .esopGrants(List.of())
                .shareClasses(List.of())
                .documents(List.of())
                .build();
    }

    private EquityEvent event(Company company, String round, EquityEvent.InstrumentType type,
                              BigDecimal price, LocalDate date) {
        return EquityEvent.builder()
                .company(company)
                .roundName(round)
                .instrumentType(type)
                .sharesIssued(1_000_000L)
                .pricePerShare(price)
                .eventDate(date)
                .build();
    }
}
