package com.fundraise.engine.extraction;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fundraise.engine.entity.EquityEvent;
import com.fundraise.engine.entity.ShareClass;
import com.fundraise.engine.service.parser.CapTableParser;
import com.fundraise.engine.service.parser.ParsedCapTable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Measures cap table extraction against a labelled answer key.
 *
 * The rules can only be as good as the facts feeding them, so this harness reports the number rather
 * than assuming it. A null in the answer key means "the parser should leave this unknown": guessing an
 * instrument type or turning a blank price into zero counts as an error here, because that is exactly
 * how a silent misread reaches a founder as a confident finding.
 *
 * Run with: ./mvnw test -Dtest=CapTableAccuracyTest
 * The report is written to target/extraction-report.md.
 */
class CapTableAccuracyTest {

    private static final List<String> FIELDS = List.of(
            "round", "instrument", "shares", "price", "date", "board", "pas3", "nonResident");

    private final CapTableParser parser = new CapTableParser();

    static class Manifest {
        public List<Case> cases = new ArrayList<>();
    }

    static class Case {
        public String name;
        public String file;
        public List<ExpectedEvent> events = new ArrayList<>();
        public List<ExpectedClass> classes = new ArrayList<>();
    }

    static class ExpectedEvent {
        public String round;
        public String instrument;
        public Long shares;
        public BigDecimal price;
        public String date;
        public String board;
        public String pas3;
        public Boolean nonResident;
    }

    static class ExpectedClass {
        public String name;
        public Long shares;
    }

    @Test
    @DisplayName("Cap table extraction meets the measured accuracy floor")
    void measuresFieldAccuracy() throws Exception {
        Path dir = resourceDir("/extraction/captable/manifest.json");
        ObjectMapper mapper = new ObjectMapper()
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        Manifest manifest = mapper.readValue(dir.resolve("manifest.json").toFile(), Manifest.class);

        Map<String, int[]> perField = new LinkedHashMap<>();
        FIELDS.forEach(field -> perField.put(field, new int[]{0, 0}));

        List<String> notes = new ArrayList<>();
        int rowsSeen = 0;
        int rowsSkipped = 0;
        int classFields = 0;
        int classCorrect = 0;

        for (Case testCase : manifest.cases) {
            ParsedCapTable parsed = parser.parse(dir.resolve(testCase.file), testCase.file);
            rowsSeen += parsed.getTotalRowsParsed();
            rowsSkipped += Math.max(0, parsed.getTotalRowsParsed() - parsed.getEquityEvents().size());

            if (parsed.getEquityEvents().size() != testCase.events.size()) {
                notes.add(String.format("%s: expected %d events, parsed %d",
                        testCase.name, testCase.events.size(), parsed.getEquityEvents().size()));
            }

            for (int i = 0; i < testCase.events.size(); i++) {
                ExpectedEvent expected = testCase.events.get(i);
                EquityEvent actual = i < parsed.getEquityEvents().size()
                        ? parsed.getEquityEvents().get(i)
                        : null;

                record(perField, "round", expected.round, actual != null ? actual.getRoundName() : null);
                record(perField, "instrument", expected.instrument,
                        actual != null && actual.getInstrumentType() != null
                                ? actual.getInstrumentType().name() : null);
                record(perField, "shares", expected.shares,
                        actual != null ? actual.getSharesIssued() : null);
                record(perField, "price", expected.price,
                        actual != null ? actual.getPricePerShare() : null);
                record(perField, "date", expected.date,
                        actual != null && actual.getEventDate() != null
                                ? actual.getEventDate().toString() : null);
                record(perField, "board", expected.board,
                        actual != null && actual.getBoardResolutionDate() != null
                                ? actual.getBoardResolutionDate().toString() : null);
                record(perField, "pas3", expected.pas3,
                        actual != null && actual.getPas3FiledDate() != null
                                ? actual.getPas3FiledDate().toString() : null);
                record(perField, "nonResident", expected.nonResident,
                        actual != null ? actual.getNonResidentInvestor() : null);
            }

            for (ExpectedClass expected : testCase.classes) {
                // Match by name: the answer key should not depend on the order rows happen to be stored in.
                ShareClass actual = parsed.getShareClasses().stream()
                        .filter(shareClass -> expected.name.equals(shareClass.getClassName()))
                        .findFirst()
                        .orElse(null);

                classFields += 2;
                if (actual != null) {
                    classCorrect++;
                }
                if (actual != null && equalValue(expected.shares, actual.getTotalShares())) {
                    classCorrect++;
                }
            }
        }

        int correct = perField.values().stream().mapToInt(counts -> counts[0]).sum();
        int total = perField.values().stream().mapToInt(counts -> counts[1]).sum();
        double accuracy = total == 0 ? 0 : (double) correct / total;
        double abstentionRate = rowsSeen == 0 ? 0 : (double) rowsSkipped / rowsSeen;

        String report = buildReport(perField, correct, total, accuracy,
                rowsSeen, rowsSkipped, abstentionRate, classCorrect, classFields, notes);
        Files.createDirectories(Paths.get("target"));
        Files.writeString(Paths.get("target/extraction-report.md"), report);
        System.out.println(report);

        assertEquals(1.0, accuracy(perField, "round"), "Round names must be read exactly");
        assertEquals(1.0, accuracy(perField, "shares"), "Share counts must survive Indian digit grouping");
        assertEquals(1.0, accuracy(perField, "date"), "Dates must normalise exactly");
        assertTrue(accuracy >= 0.90, "Overall field accuracy fell below the floor:\n" + report);
        assertTrue(abstentionRate <= 0.20, "Too many rows were silently dropped:\n" + report);
        assertTrue(accuracy(perField, "instrument") >= 0.80,
                "Instrument mapping regressed:\n" + report);
    }

    private String buildReport(Map<String, int[]> perField, int correct, int total, double accuracy,
                               int rowsSeen, int rowsSkipped, double abstentionRate,
                               int classCorrect, int classFields, List<String> notes) {
        StringBuilder sb = new StringBuilder();
        sb.append("# Cap table extraction accuracy\n\n");
        sb.append("Generated by `CapTableAccuracyTest` from `src/test/resources/extraction/captable`.\n");
        sb.append("A null in the answer key means the parser should have left the value unknown.\n\n");

        sb.append("| Field | Correct | Total | Accuracy |\n|---|---|---|---|\n");
        for (String field : FIELDS) {
            int[] counts = perField.get(field);
            sb.append(String.format("| %s | %d | %d | %.1f%% |%n",
                    field, counts[0], counts[1], counts[1] == 0 ? 0.0 : 100.0 * counts[0] / counts[1]));
        }
        sb.append(String.format("%n**Overall field accuracy: %d/%d (%.1f%%)**%n%n", correct, total, accuracy * 100));
        sb.append(String.format("Rows parsed: %d of %d (abstention %.1f%%)%n%n",
                rowsSeen - rowsSkipped, rowsSeen, abstentionRate * 100));
        sb.append(String.format("Share class fields: %d/%d%n", classCorrect, classFields));

        if (!notes.isEmpty()) {
            sb.append("\n## Notes\n\n");
            notes.forEach(note -> sb.append("- ").append(note).append('\n'));
        }
        sb.append("\n## Known weaknesses this exposes\n\n");
        sb.append("- An unrecognised instrument name is silently mapped to COMMON.\n");
        sb.append("- A blank price becomes 0 rather than remaining unknown.\n");
        sb.append("- A row with no share count is skipped entirely and only counted as abstention.\n");

        return sb.toString();
    }

    private double accuracy(Map<String, int[]> perField, String field) {
        int[] counts = perField.get(field);
        return counts[1] == 0 ? 0 : (double) counts[0] / counts[1];
    }

    private void record(Map<String, int[]> perField, String field, Object expected, Object actual) {
        int[] counts = perField.get(field);
        counts[1]++;
        if (equalValue(expected, actual)) {
            counts[0]++;
        }
    }

    private boolean equalValue(Object expected, Object actual) {
        if (expected == null) {
            return actual == null;
        }
        if (actual == null) {
            return false;
        }
        if (expected instanceof BigDecimal expectedDecimal && actual instanceof BigDecimal actualDecimal) {
            return expectedDecimal.compareTo(actualDecimal) == 0;
        }
        if (expected instanceof Number expectedNumber && actual instanceof Number actualNumber) {
            return expectedNumber.longValue() == actualNumber.longValue();
        }
        return expected.toString().equals(actual.toString());
    }

    private Path resourceDir(String resource) throws Exception {
        return Paths.get(getClass().getResource(resource).toURI()).getParent();
    }
}
