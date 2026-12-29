package com.jxrisk.recon;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Writes the machine-readable {@code report.json} and human-readable {@code report.md}.
 */
public final class ReportWriter {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .enable(SerializationFeature.INDENT_OUTPUT);

    private ReportWriter() {
    }

    public static int write(Path outputDir,
                            ManifestModel.Manifest manifest,
                            List<DiffEngine.CaseResult> results,
                            Instant startedAt,
                            Instant finishedAt) {
        int blockers = 0;
        int knownBugs = 0;
        int tails = 0;
        int unapproved = 0;
        int structuralErrors = 0;
        int passed = 0;
        int warned = 0;
        int blocked = 0;
        for (DiffEngine.CaseResult result : results) {
            blockers += result.blockers();
            knownBugs += result.knownBugs();
            tails += result.tails();
            unapproved += result.unapprovedKnownBugs() + result.overThresholdTails();
            structuralErrors += result.structural().missingColumns()
                    + result.structural().extraColumns() + result.structural().typeMismatches();
            if (DiffEngine.STATUS_FAIL.equals(result.status())) {
                blocked++;
            } else if (DiffEngine.STATUS_WARN.equals(result.status())) {
                warned++;
            } else {
                passed++;
            }
        }
        int exitCode = blockers > 0 || unapproved > 0 ? 2 : (tails > 0 ? 1 : 0);
        boolean gatePass = blockers == 0 && unapproved == 0;

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("runId", "recon-" + finishedAt.toEpochMilli());
        report.put("startedAt", startedAt.toString());
        report.put("finishedAt", finishedAt.toString());
        report.put("manifestVersion", manifest.version());
        report.put("timezone", manifest.timezone());

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalCases", results.size());
        summary.put("passed", passed);
        summary.put("blocked", blocked);
        summary.put("warned", warned);
        summary.put("skipped", 0);
        summary.put("structuralErrors", structuralErrors);
        summary.put("numericMismatches", blockers);
        summary.put("knownBugDiffs", knownBugs);
        summary.put("precisionTails", tails);
        report.put("summary", summary);

        List<Map<String, Object>> cases = new ArrayList<>();
        for (DiffEngine.CaseResult result : results) {
            Map<String, Object> caseMap = new LinkedHashMap<>();
            caseMap.put("caseId", result.caseId());
            caseMap.put("sampleType", result.sampleType());
            caseMap.put("title", result.title());
            caseMap.put("status", result.status());
            Map<String, Object> structural = new LinkedHashMap<>();
            structural.put("missingColumns", result.structural().missingColumns());
            structural.put("extraColumns", result.structural().extraColumns());
            structural.put("typeMismatches", result.structural().typeMismatches());
            structural.put("messages", result.structural().messages());
            caseMap.put("structural", structural);
            Map<String, Object> rows = new LinkedHashMap<>();
            rows.put("old", result.rows().oldRows());
            rows.put("new", result.rows().newRows());
            rows.put("matched", result.rows().matched());
            rows.put("unmatchedOld", result.rows().unmatchedOld());
            rows.put("unmatchedNew", result.rows().unmatchedNew());
            rows.put("duplicates", result.rows().duplicates());
            caseMap.put("rows", rows);
            List<Map<String, Object>> diffs = new ArrayList<>();
            for (DiffEngine.Diff diff : result.diffs()) {
                Map<String, Object> diffMap = new LinkedHashMap<>();
                diffMap.put("level", diff.level());
                diffMap.put("column", diff.column());
                diffMap.put("key", diff.key());
                diffMap.put("oldValue", diff.oldValue());
                diffMap.put("newValue", diff.newValue());
                diffMap.put("delta", diff.delta());
                diffMap.put("deltaRel", diff.deltaRel());
                diffMap.put("tolerance", diff.tolerance());
                diffMap.put("ruleRef", diff.ruleRef());
                diffMap.put("ticket", diff.ticket());
                diffMap.put("reason", diff.reason());
                diffs.add(diffMap);
            }
            caseMap.put("diffs", diffs);
            caseMap.put("tailRatio", result.tailRatio());
            caseMap.put("blockers", result.blockers());
            caseMap.put("knownBugs", result.knownBugs());
            caseMap.put("tails", result.tails());
            caseMap.put("unapprovedKnownBugs", result.unapprovedKnownBugs());
            caseMap.put("overThresholdTails", result.overThresholdTails());
            caseMap.put("reason", result.reason());
            cases.add(caseMap);
        }
        report.put("cases", cases);

        Map<String, Object> gate = new LinkedHashMap<>();
        gate.put("result", gatePass ? "PASS" : "FAIL");
        gate.put("blockers", blockers);
        gate.put("approvedKnownBugs", knownBugs);
        gate.put("unapprovedTails", unapproved);
        gate.put("exitCode", exitCode);
        report.put("gate", gate);

        try {
            Files.createDirectories(outputDir);
            Files.writeString(outputDir.resolve("report.json"),
                    MAPPER.writeValueAsString(report), StandardCharsets.UTF_8);
            Files.writeString(outputDir.resolve("report.md"),
                    renderMarkdown(manifest, results, summary, gate, blockers, knownBugs, tails, unapproved, exitCode),
                    StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new ManifestModel.ConfigException("unable to write reports: " + ex.getMessage());
        }
        return exitCode;
    }

    private static String renderMarkdown(ManifestModel.Manifest manifest,
                                         List<DiffEngine.CaseResult> results,
                                         Map<String, Object> summary,
                                         Map<String, Object> gate,
                                         int blockers,
                                         int knownBugs,
                                         int tails,
                                         int unapproved,
                                         int exitCode) {
        StringBuilder md = new StringBuilder();
        md.append("# Phase 1 Financial Precision Reconciliation Report\n\n");
        md.append("- Manifest version: ").append(manifest.version()).append("\n");
        md.append("- Timezone: ").append(manifest.timezone()).append("\n");
        md.append("- Gate: **").append(gate.get("result")).append("** (exit code ").append(exitCode).append(")\n");
        md.append("- Blocker diffs: ").append(blockers)
                .append(", known legacy bug fixes: ").append(knownBugs)
                .append(", precision tails: ").append(tails)
                .append(", unapproved tails: ").append(unapproved).append("\n\n");
        md.append("## Summary\n\n");
        md.append("| Total cases | Passed | Warned | Blocked | Structural errors | Known bug diffs | Precision tails |\n");
        md.append("| --- | --- | --- | --- | --- | --- | --- |\n");
        md.append("| ").append(summary.get("totalCases"))
                .append(" | ").append(summary.get("passed"))
                .append(" | ").append(summary.get("warned"))
                .append(" | ").append(summary.get("blocked"))
                .append(" | ").append(summary.get("structuralErrors"))
                .append(" | ").append(summary.get("knownBugDiffs"))
                .append(" | ").append(summary.get("precisionTails")).append(" |\n\n");
        md.append("## Cases\n\n");
        for (DiffEngine.CaseResult result : results) {
            md.append("### ").append(result.caseId()).append(" — ").append(result.status()).append("\n\n");
            md.append("- Title: ").append(result.title()).append("\n");
            md.append("- Sample type: ").append(result.sampleType()).append("\n");
            md.append("- Rows: old=").append(result.rows().oldRows()).append(", new=").append(result.rows().newRows())
                    .append(", matched=").append(result.rows().matched())
                    .append(", unmatchedOld=").append(result.rows().unmatchedOld())
                    .append(", unmatchedNew=").append(result.rows().unmatchedNew())
                    .append(", duplicates=").append(result.rows().duplicates()).append("\n");
            md.append("- Blockers: ").append(result.blockers())
                    .append(", known bugs: ").append(result.knownBugs())
                    .append(", tails: ").append(result.tails())
                    .append(", tail ratio: ").append(result.tailRatio()).append("\n\n");
            if (!result.diffs().isEmpty()) {
                md.append("| Level | Column | Key | Old | New | Delta | Tolerance | Ticket | Reason |\n");
                md.append("| --- | --- | --- | --- | --- | --- | --- | --- | --- |\n");
                for (DiffEngine.Diff diff : result.diffs()) {
                    md.append("| ").append(escape(diff.level()))
                            .append(" | ").append(escape(diff.column()))
                            .append(" | ").append(escape(diff.key()))
                            .append(" | ").append(escape(diff.oldValue()))
                            .append(" | ").append(escape(diff.newValue()))
                            .append(" | ").append(escape(diff.delta()))
                            .append(" | ").append(escape(diff.tolerance()))
                            .append(" | ").append(escape(diff.ticket()))
                            .append(" | ").append(escape(diff.reason()))
                            .append(" |\n");
                }
                md.append("\n");
            }
        }
        return md.toString();
    }

    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("|", "\\|").replace("\n", " ");
    }
}
