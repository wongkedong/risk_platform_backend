package com.jxrisk.recon;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DiffEngineTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    void goldenFixturesPassWithExitCodeZeroAndReports(@TempDir Path tempDir) throws Exception {
        Path fixtures = locateFixtures();
        Path outputDir = tempDir.resolve("recon-report");
        int exitCode = ReconCliMain.run(new String[]{
                "--manifest", fixtures.resolve("manifest.json").toString(),
                "--output-dir", outputDir.toString()
        });
        assertEquals(ReconCliMain.EXIT_OK, exitCode);

        Path reportJson = outputDir.resolve("report.json");
        Path reportMd = outputDir.resolve("report.md");
        assertTrue(Files.isRegularFile(reportJson), "report.json must be generated");
        assertTrue(Files.isRegularFile(reportMd), "report.md must be generated");
        JsonNode report = MAPPER.readTree(Files.readString(reportJson, StandardCharsets.UTF_8));
        assertEquals(5, report.get("summary").get("totalCases").asInt());
        assertEquals(0, report.get("summary").get("blocked").asInt());
        assertEquals(0, report.get("summary").get("knownBugDiffs").asInt());
        assertEquals(0, report.get("summary").get("precisionTails").asInt());
        assertEquals("PASS", report.get("gate").get("result").asText());
        assertEquals(0, report.get("gate").get("exitCode").asInt());
        List<String> caseIds = new ArrayList<>();
        report.get("cases").forEach(node -> caseIds.add(node.get("caseId").asText()));
        assertTrue(caseIds.containsAll(List.of(
                "SAMPLE-A-DWD-AST-INFO",
                "SAMPLE-B-LIQ-ASSET-RATIO",
                "SAMPLE-C-PRM-ST-0004-RAW",
                "SAMPLE-C-PRM-ST-0004-DISPLAY",
                "SAMPLE-D-STRESS-ASYNC")));
        String markdown = Files.readString(reportMd, StandardCharsets.UTF_8);
        assertTrue(markdown.contains("SAMPLE-A-DWD-AST-INFO"));
        assertTrue(markdown.contains("SAMPLE-C-PRM-ST-0004-DISPLAY"));
    }

    @Test
    void amountDeviation002IsBlockerWithExitCode2(@TempDir Path tempDir) throws Exception {
        Map<String, Object> oldRow = baseRow();
        Map<String, Object> newRow = baseRow();
        newRow.put("AMT", "100.02");
        RunResult result = runSingleCase(tempDir, oldRow, newRow, List.of(), List.of(), Map.of());
        assertEquals(ReconCliMain.EXIT_BLOCKER, result.exitCode());
        assertEquals(1, result.caseNode().get("blockers").asInt());
        JsonNode diff = findDiff(result.caseNode(), "AMT");
        assertNotNull(diff);
        assertEquals(DiffEngine.BLOCKER, diff.get("level").asText());
    }

    @Test
    void navDeviation0005IsBlockerWithExitCode2(@TempDir Path tempDir) throws Exception {
        Map<String, Object> oldRow = baseRow();
        Map<String, Object> newRow = baseRow();
        newRow.put("NET_VALUE", "1.2350");
        RunResult result = runSingleCase(tempDir, oldRow, newRow, List.of(), List.of(), Map.of());
        assertEquals(ReconCliMain.EXIT_BLOCKER, result.exitCode());
        JsonNode diff = findDiff(result.caseNode(), "NET_VALUE");
        assertNotNull(diff);
        assertEquals(DiffEngine.BLOCKER, diff.get("level").asText());
    }

    @Test
    void nullVersusZeroIsBlockerWithExitCode2(@TempDir Path tempDir) throws Exception {
        Map<String, Object> oldRow = baseRow();
        oldRow.put("AMT", null);
        Map<String, Object> newRow = baseRow();
        newRow.put("AMT", 0);
        RunResult result = runSingleCase(tempDir, oldRow, newRow, List.of(), List.of(), Map.of());
        assertEquals(ReconCliMain.EXIT_BLOCKER, result.exitCode());
        JsonNode diff = findDiff(result.caseNode(), "AMT");
        assertNotNull(diff);
        assertEquals(DiffEngine.BLOCKER, diff.get("level").asText());
        assertTrue(diff.get("reason").asText().contains("kind mismatch"));
    }

    @Test
    void nanValueIsBlockerWithExitCode2(@TempDir Path tempDir) throws Exception {
        Path caseDir = Files.createDirectories(tempDir.resolve("nan-case"));
        writeSchema(caseDir.resolve("schema.json"), List.of(
                column("PORT_ID", "ID", "VARCHAR", null, false),
                column("AMT", "AMOUNT", "DECIMAL", 2, false),
                column("NET_VALUE", "NAV", "DECIMAL", 4, false),
                column("RATE", "RATE", "DECIMAL", 8, false)));
        Map<String, Object> oldRow = baseRow();
        writeJsonArray(caseDir.resolve("old.json"), List.of(oldRow));
        String nanJson = "[{\"PORT_ID\":\"P1\",\"AMT\":\"100.00\",\"NET_VALUE\":\"1.2345\",\"RATE\":NaN}]";
        Files.writeString(caseDir.resolve("new.json"), nanJson, StandardCharsets.UTF_8);
        writeManifest(caseDir, "T5-03-NAN", "nan", List.of(), List.of(), List.of());
        Path outputDir = tempDir.resolve("out-nan");
        int exitCode = ReconCliMain.run(new String[]{
                "--manifest", caseDir.resolve("manifest.json").toString(),
                "--output-dir", outputDir.toString()
        });
        assertEquals(ReconCliMain.EXIT_BLOCKER, exitCode);
        JsonNode report = readReport(outputDir);
        JsonNode caseNode = report.get("cases").get(0);
        JsonNode diff = findDiff(caseNode, "RATE");
        assertNotNull(diff);
        assertEquals(DiffEngine.BLOCKER, diff.get("level").asText());
        assertTrue(diff.get("reason").asText().contains("NaN"));
    }

    @Test
    void knownLegacyBugFixAndPrecisionTailAreClassifiedAndTailReturnsExitCode1(@TempDir Path tempDir) throws Exception {
        Path caseDir = Files.createDirectories(tempDir.resolve("graded-case"));
        writeSchema(caseDir.resolve("schema.json"), List.of(
                column("PORT_ID", "ID", "VARCHAR", null, false),
                column("MANAGERS", "STRING", "VARCHAR", null, false),
                column("RAT", "RATIO", "DECIMAL", null, false)));
        List<Map<String, Object>> oldRows = new ArrayList<>();
        List<Map<String, Object>> newRows = new ArrayList<>();
        for (int i = 1; i <= 1000; i++) {
            String portId = String.format("P-%04d", i);
            Map<String, Object> oldRow = new LinkedHashMap<>();
            oldRow.put("PORT_ID", portId);
            oldRow.put("MANAGERS", "张三");
            oldRow.put("RAT", "0.10000000");
            Map<String, Object> newRow = new LinkedHashMap<>(oldRow);
            if (i == 1) {
                oldRow.put("MANAGERS", "MAMAGERS");
                newRow.put("MANAGERS", "MANAGERS");
            }
            if (i == 2) {
                newRow.put("RAT", "0.100000005");
            }
            oldRows.add(oldRow);
            newRows.add(newRow);
        }
        writeJsonArray(caseDir.resolve("old.json"), oldRows);
        writeJsonArray(caseDir.resolve("new.json"), newRows);
        Map<String, Object> expected = new LinkedHashMap<>();
        expected.put("level", "KNOWN_LEGACY_BUG_FIX");
        expected.put("ticket", "PH1-002");
        expected.put("column", "MANAGERS");
        expected.put("key", "P-0001");
        expected.put("oldValue", "MAMAGERS");
        expected.put("newValue", "MANAGERS");
        Map<String, Object> approved = new LinkedHashMap<>();
        approved.put("ticket", "PH1-002");
        approved.put("caseId", "T5-04-GRADED");
        approved.put("column", "MANAGERS");
        approved.put("key", "P-0001");
        approved.put("reason", "旧时笔误 MAMAGERS 修正为 MANAGERS");
        writeManifest(caseDir, "T5-04-GRADED", "graded", List.of(expected), List.of(approved), List.of());

        Path outputDir = tempDir.resolve("out-graded");
        int exitCode = ReconCliMain.run(new String[]{
                "--manifest", caseDir.resolve("manifest.json").toString(),
                "--output-dir", outputDir.toString()
        });
        assertEquals(ReconCliMain.EXIT_WARN, exitCode);
        JsonNode report = readReport(outputDir);
        JsonNode caseNode = report.get("cases").get(0);
        assertEquals(0, caseNode.get("blockers").asInt());
        assertEquals(1, caseNode.get("knownBugs").asInt());
        assertEquals(1, caseNode.get("tails").asInt());
        assertEquals("WARN", caseNode.get("status").asText());
        assertEquals("PASS", report.get("gate").get("result").asText());
        assertTrue(hasDiffLevel(caseNode, DiffEngine.KNOWN_LEGACY_BUG_FIX));
        assertTrue(hasDiffLevel(caseNode, DiffEngine.ACCEPTABLE_PRECISION_TAIL));
    }

    @Test
    void unapprovedKnownFixIsBlocker(@TempDir Path tempDir) throws Exception {
        Map<String, Object> oldRow = baseRow();
        oldRow.put("MANAGERS", "MAMAGERS");
        Map<String, Object> newRow = baseRow();
        newRow.put("MANAGERS", "MANAGERS");
        Map<String, Object> expected = new LinkedHashMap<>();
        expected.put("level", "KNOWN_LEGACY_BUG_FIX");
        expected.put("ticket", "PH1-NOT-APPROVED");
        expected.put("column", "MANAGERS");
        expected.put("key", "P1");
        RunResult result = runSingleCase(tempDir, oldRow, newRow, List.of(expected), List.of(), Map.of());
        assertEquals(ReconCliMain.EXIT_BLOCKER, result.exitCode());
        assertEquals(1, result.caseNode().get("unapprovedKnownBugs").asInt());
        assertEquals(DiffEngine.BLOCKER, findDiff(result.caseNode(), "MANAGERS").get("level").asText());
    }

    @Test
    void overThresholdTailBecomesBlocker(@TempDir Path tempDir) throws Exception {
        Path caseDir = Files.createDirectories(tempDir.resolve("tail-over-case"));
        writeSchema(caseDir.resolve("schema.json"), List.of(
                column("PORT_ID", "ID", "VARCHAR", null, false),
                column("RAT", "RATIO", "DECIMAL", null, false)));
        List<Map<String, Object>> oldRows = new ArrayList<>();
        List<Map<String, Object>> newRows = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            Map<String, Object> oldRow = new LinkedHashMap<>();
            oldRow.put("PORT_ID", "P-" + i);
            oldRow.put("RAT", "0.50000000");
            Map<String, Object> newRow = new LinkedHashMap<>(oldRow);
            if (i == 1) {
                newRow.put("RAT", "0.500000005");
            }
            oldRows.add(oldRow);
            newRows.add(newRow);
        }
        writeJsonArray(caseDir.resolve("old.json"), oldRows);
        writeJsonArray(caseDir.resolve("new.json"), newRows);
        writeManifest(caseDir, "TAIL-OVER", "tail over", List.of(), List.of(), List.of());
        Path outputDir = tempDir.resolve("out-tail-over");
        int exitCode = ReconCliMain.run(new String[]{
                "--manifest", caseDir.resolve("manifest.json").toString(),
                "--output-dir", outputDir.toString()
        });
        assertEquals(ReconCliMain.EXIT_BLOCKER, exitCode);
        JsonNode caseNode = readReport(outputDir).get("cases").get(0);
        assertEquals(1, caseNode.get("overThresholdTails").asInt());
        assertEquals(DiffEngine.BLOCKER, findDiff(caseNode, "RAT").get("level").asText());
    }

    @Test
    void redLineTailBecomesBlocker(@TempDir Path tempDir) throws Exception {
        Path caseDir = Files.createDirectories(tempDir.resolve("redline-case"));
        writeSchema(caseDir.resolve("schema.json"), List.of(
                column("PORT_ID", "ID", "VARCHAR", null, false),
                column("NET_VALUE", "NAV", "DECIMAL", 4, true)));
        Map<String, Object> oldRow = new LinkedHashMap<>();
        oldRow.put("PORT_ID", "P1");
        oldRow.put("NET_VALUE", "1.2345");
        Map<String, Object> newRow = new LinkedHashMap<>();
        newRow.put("PORT_ID", "P1");
        newRow.put("NET_VALUE", "1.23455");
        writeJsonArray(caseDir.resolve("old.json"), List.of(oldRow));
        writeJsonArray(caseDir.resolve("new.json"), List.of(newRow));
        writeManifest(caseDir, "RED-LINE", "red line", List.of(), List.of(), List.of());
        Path outputDir = tempDir.resolve("out-redline");
        int exitCode = ReconCliMain.run(new String[]{
                "--manifest", caseDir.resolve("manifest.json").toString(),
                "--output-dir", outputDir.toString()
        });
        assertEquals(ReconCliMain.EXIT_BLOCKER, exitCode);
        JsonNode diff = findDiff(readReport(outputDir).get("cases").get(0), "NET_VALUE");
        assertEquals(DiffEngine.BLOCKER, diff.get("level").asText());
        assertTrue(diff.get("reason").asText().contains("red-line"));
    }

    @Test
    void missingManifestReturnsConfigErrorExitCode3(@TempDir Path tempDir) {
        int exitCode = ReconCliMain.run(new String[]{
                "--manifest", tempDir.resolve("does-not-exist.json").toString(),
                "--output-dir", tempDir.resolve("out").toString()
        });
        assertEquals(ReconCliMain.EXIT_CONFIG_ERROR, exitCode);
    }

    @Test
    void missingColumnAndDuplicateKeyAreBlockers(@TempDir Path tempDir) throws Exception {
        Path caseDir = Files.createDirectories(tempDir.resolve("structural-case"));
        writeSchema(caseDir.resolve("schema.json"), List.of(
                column("PORT_ID", "ID", "VARCHAR", null, false),
                column("AMT", "AMOUNT", "DECIMAL", 2, false),
                column("RATE", "RATE", "DECIMAL", 8, false)));
        Map<String, Object> oldRow = baseRow();
        Map<String, Object> newRow = baseRow();
        newRow.remove("RATE");
        writeJsonArray(caseDir.resolve("old.json"), List.of(oldRow, baseRow()));
        writeJsonArray(caseDir.resolve("new.json"), List.of(newRow, newRow));
        writeManifest(caseDir, "STRUCTURAL", "structural", List.of(), List.of(), List.of());
        Path outputDir = tempDir.resolve("out-structural");
        int exitCode = ReconCliMain.run(new String[]{
                "--manifest", caseDir.resolve("manifest.json").toString(),
                "--output-dir", outputDir.toString()
        });
        assertEquals(ReconCliMain.EXIT_BLOCKER, exitCode);
        JsonNode caseNode = readReport(outputDir).get("cases").get(0);
        assertTrue(caseNode.get("structural").get("missingColumns").asInt() >= 1);
        assertEquals("FAIL", caseNode.get("status").asText());
        assertTrue(hasDiffLevel(caseNode, DiffEngine.BLOCKER));
    }

    private RunResult runSingleCase(Path tempDir,
                                    Map<String, Object> oldRow,
                                    Map<String, Object> newRow,
                                    List<Map<String, Object>> expectedDiffs,
                                    List<Map<String, Object>> approvedKnownBugs,
                                    Map<String, Object> toleranceProfile) throws Exception {
        Path caseDir = Files.createDirectories(tempDir.resolve("case-" + System.nanoTime()));
        writeSchema(caseDir.resolve("schema.json"), List.of(
                column("PORT_ID", "ID", "VARCHAR", null, false),
                column("AMT", "AMOUNT", "DECIMAL", 2, false),
                column("NET_VALUE", "NAV", "DECIMAL", 4, true),
                column("RATE", "RATE", "DECIMAL", 8, false),
                column("MANAGERS", "STRING", "VARCHAR", null, false)));
        writeJsonArray(caseDir.resolve("old.json"), List.of(oldRow));
        writeJsonArray(caseDir.resolve("new.json"), List.of(newRow));
        String caseId = approvedKnownBugs.isEmpty() ? "INJECTED" : "T5-04-GRADED";
        writeManifest(caseDir, caseId, "injected", expectedDiffs, approvedKnownBugs, List.of(), toleranceProfile);
        Path outputDir = caseDir.resolve("out");
        int exitCode = ReconCliMain.run(new String[]{
                "--manifest", caseDir.resolve("manifest.json").toString(),
                "--output-dir", outputDir.toString()
        });
        JsonNode report = readReport(outputDir);
        return new RunResult(exitCode, report.get("cases").get(0), report);
    }

    private static Map<String, Object> baseRow() {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("PORT_ID", "P1");
        row.put("AMT", "100.00");
        row.put("NET_VALUE", "1.2345");
        row.put("RATE", "0.08500000");
        row.put("MANAGERS", "张三");
        return row;
    }

    private static Map<String, Object> column(String name, String category, String logicalType,
                                              Integer outputScale, boolean redLine) {
        Map<String, Object> column = new LinkedHashMap<>();
        column.put("name", name);
        column.put("category", category);
        column.put("logicalType", logicalType);
        if (outputScale != null) {
            column.put("outputScale", outputScale);
        }
        column.put("redLine", redLine);
        return column;
    }

    private static void writeSchema(Path path, List<Map<String, Object>> columns) throws IOException {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("columns", columns);
        Files.writeString(path, MAPPER.writeValueAsString(schema), StandardCharsets.UTF_8);
    }

    private static void writeJsonArray(Path path, List<Map<String, Object>> rows) throws IOException {
        Files.writeString(path, MAPPER.writeValueAsString(rows), StandardCharsets.UTF_8);
    }

    private static void writeManifest(Path caseDir,
                                      String caseId,
                                      String title,
                                      List<Map<String, Object>> expectedDiffs,
                                      List<Map<String, Object>> approvedKnownBugs,
                                      List<String> ignoreColumns) throws IOException {
        writeManifest(caseDir, caseId, title, expectedDiffs, approvedKnownBugs, ignoreColumns, Map.of());
    }

    private static void writeManifest(Path caseDir,
                                      String caseId,
                                      String title,
                                      List<Map<String, Object>> expectedDiffs,
                                      List<Map<String, Object>> approvedKnownBugs,
                                      List<String> ignoreColumns,
                                      Map<String, Object> toleranceProfile) throws IOException {
        Map<String, Object> caseSpec = new LinkedHashMap<>();
        caseSpec.put("caseId", caseId);
        caseSpec.put("sampleType", "FIN_QUERY");
        caseSpec.put("title", title);
        caseSpec.put("oldFile", "old.json");
        caseSpec.put("newFile", "new.json");
        caseSpec.put("schemaFile", "schema.json");
        caseSpec.put("dataFormat", "JSON");
        caseSpec.put("keyColumns", List.of("PORT_ID"));
        caseSpec.put("compareMode", "SET");
        caseSpec.put("ignoreColumns", ignoreColumns);
        caseSpec.put("expectedDiffs", expectedDiffs);
        if (toleranceProfile != null && !toleranceProfile.isEmpty()) {
            caseSpec.put("toleranceProfile", toleranceProfile);
        }
        Map<String, Object> manifest = new LinkedHashMap<>();
        manifest.put("version", "1.0");
        manifest.put("timezone", "Asia/Shanghai");
        manifest.put("maxTailRatio", 0.001);
        manifest.put("maxTailRows", 20);
        manifest.put("approvedKnownBugs", approvedKnownBugs);
        manifest.put("cases", List.of(caseSpec));
        Files.writeString(caseDir.resolve("manifest.json"),
                MAPPER.writeValueAsString(manifest), StandardCharsets.UTF_8);
    }

    private static JsonNode readReport(Path outputDir) throws IOException {
        Path reportJson = outputDir.resolve("report.json");
        assertTrue(Files.isRegularFile(reportJson), "report.json must be generated");
        return MAPPER.readTree(Files.readString(reportJson, StandardCharsets.UTF_8));
    }

    private static JsonNode findDiff(JsonNode caseNode, String column) {
        for (JsonNode diff : caseNode.get("diffs")) {
            if (column.equals(diff.get("column").asText())) {
                return diff;
            }
        }
        return null;
    }

    private static boolean hasDiffLevel(JsonNode caseNode, String level) {
        for (JsonNode diff : caseNode.get("diffs")) {
            if (level.equals(diff.get("level").asText())) {
                return true;
            }
        }
        return false;
    }

    private static Path locateFixtures() {
        Path current = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        for (int i = 0; i < 5 && current != null; i++) {
            Path candidate = current.resolve("fixtures").resolve("manifest.json");
            if (Files.isRegularFile(candidate)) {
                return candidate.getParent();
            }
            Path nested = current.resolve("tools/reconciliation-tool/fixtures/manifest.json");
            if (Files.isRegularFile(nested)) {
                return nested.getParent();
            }
            current = current.getParent();
        }
        throw new IllegalStateException("fixtures/manifest.json not found from "
                + System.getProperty("user.dir"));
    }

    private record RunResult(int exitCode, JsonNode caseNode, JsonNode report) {
    }
}
