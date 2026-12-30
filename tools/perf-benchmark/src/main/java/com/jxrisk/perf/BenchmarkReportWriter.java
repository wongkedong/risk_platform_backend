package com.jxrisk.perf;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

/**
 * Writes the standard Markdown performance report ({@code perf-report.md}) for scenarios
 * A (dashboard throughput / P95) and B (bulkhead isolation under background recomputation).
 */
public final class BenchmarkReportWriter {

    private BenchmarkReportWriter() {
    }

    public record EndpointStats(
            String endpoint,
            long requests,
            long errors,
            double errorRatePercent,
            double qps,
            double p50Ms,
            double p95Ms,
            double p99Ms) {
    }

    public record LoadStats(
            long totalRequests,
            long errors,
            double errorRatePercent,
            double qps,
            double p50Ms,
            double p95Ms,
            double p99Ms,
            long elapsedMs,
            Map<String, EndpointStats> endpoints) {
    }

    public record BackgroundStats(
            long submitted,
            long accepted,
            long rejected,
            long errors) {
    }

    public record ScenarioBStats(
            LoadStats baseline,
            LoadStats underLoad,
            double degradationPercent,
            BackgroundStats background,
            boolean passed) {
    }

    public record ReportData(
            String generatedAt,
            String baseUrl,
            int threads,
            int durationSeconds,
            long maxP95Ms,
            double maxDegradationPercent,
            boolean scenarioAPassed,
            LoadStats scenarioA,
            boolean scenarioBPassed,
            ScenarioBStats scenarioB,
            String notes) {
    }

    public static void write(Path outputPath, ReportData data) throws IOException {
        StringBuilder md = new StringBuilder();
        md.append("# Phase 4A Performance Benchmark Report\n\n");
        md.append("- Generated at: ").append(data.generatedAt()).append("\n");
        md.append("- Base URL: `").append(data.baseUrl()).append("`\n");
        md.append("- Scenario A concurrency: ").append(data.threads()).append(" threads, ");
        md.append(data.durationSeconds()).append("s\n");
        md.append("- P95 target: < ").append(data.maxP95Ms()).append(" ms, error rate target: 0%\n");
        md.append("- Scenario B max allowed P95 degradation: ")
                .append(String.format("%.1f%%", data.maxDegradationPercent())).append("\n\n");

        md.append("## Scenario A - High-frequency dashboard throughput and P95\n\n");
        md.append("Result: **").append(data.scenarioAPassed() ? "PASS" : "FAIL").append("**\n\n");
        appendLoadStats(md, data.scenarioA());

        md.append("\n## Scenario B - Resource bulkhead isolation\n\n");
        md.append("Background compute-heavy workload: concurrent `local-deterministic` stress-test ");
        md.append("task submissions while foreground query-fast/dashboard requests run.\n\n");
        md.append("Result: **").append(data.scenarioBPassed() ? "PASS" : "FAIL").append("**\n\n");
        ScenarioBStats b = data.scenarioB();
        md.append("### Foreground baseline (no background load)\n\n");
        appendLoadStats(md, b.baseline());
        md.append("\n### Foreground under background recomputation\n\n");
        appendLoadStats(md, b.underLoad());
        md.append("\n### Isolation comparison\n\n");
        md.append("| Metric | Baseline | Under background load |\n");
        md.append("| :--- | ---: | ---: |\n");
        md.append("| P50 (ms) | ").append(fmt(b.baseline().p50Ms())).append(" | ")
                .append(fmt(b.underLoad().p50Ms())).append(" |\n");
        md.append("| P95 (ms) | ").append(fmt(b.baseline().p95Ms())).append(" | ")
                .append(fmt(b.underLoad().p95Ms())).append(" |\n");
        md.append("| P99 (ms) | ").append(fmt(b.baseline().p99Ms())).append(" | ")
                .append(fmt(b.underLoad().p99Ms())).append(" |\n");
        md.append("| Error rate (%) | ").append(fmt(b.baseline().errorRatePercent())).append(" | ")
                .append(fmt(b.underLoad().errorRatePercent())).append(" |\n");
        md.append("| Foreground P95 degradation (%) | — | ")
                .append(fmt(b.degradationPercent())).append(" |\n\n");
        BackgroundStats bg = b.background();
        md.append("### Background stress-test submission\n\n");
        md.append("| Submitted | Accepted | Bulkhead rejected | Other errors |\n");
        md.append("| ---: | ---: | ---: | ---: |\n");
        md.append("| ").append(bg.submitted()).append(" | ").append(bg.accepted()).append(" | ")
                .append(bg.rejected()).append(" | ").append(bg.errors()).append(" |\n");

        if (data.notes() != null && !data.notes().isBlank()) {
            md.append("\n## Notes\n\n").append(data.notes()).append("\n");
        }
        Path parent = outputPath.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.writeString(outputPath, md.toString(), StandardCharsets.UTF_8);
    }

    private static void appendLoadStats(StringBuilder md, LoadStats stats) {
        md.append("| Metric | Value |\n");
        md.append("| :--- | ---: |\n");
        md.append("| Total requests | ").append(stats.totalRequests()).append(" |\n");
        md.append("| Errors | ").append(stats.errors()).append(" |\n");
        md.append("| Error rate (%) | ").append(fmt(stats.errorRatePercent())).append(" |\n");
        md.append("| QPS | ").append(fmt(stats.qps())).append(" |\n");
        md.append("| P50 (ms) | ").append(fmt(stats.p50Ms())).append(" |\n");
        md.append("| P95 (ms) | ").append(fmt(stats.p95Ms())).append(" |\n");
        md.append("| P99 (ms) | ").append(fmt(stats.p99Ms())).append(" |\n");
        md.append("| Duration (ms) | ").append(stats.elapsedMs()).append(" |\n\n");

        if (stats.endpoints() != null && !stats.endpoints().isEmpty()) {
            md.append("| Endpoint | Requests | Errors | QPS | P50 (ms) | P95 (ms) | P99 (ms) |\n");
            md.append("| :--- | ---: | ---: | ---: | ---: | ---: | ---: |\n");
            for (EndpointStats endpoint : stats.endpoints().values()) {
                md.append("| ").append(endpoint.endpoint())
                        .append(" | ").append(endpoint.requests())
                        .append(" | ").append(endpoint.errors())
                        .append(" | ").append(fmt(endpoint.qps()))
                        .append(" | ").append(fmt(endpoint.p50Ms()))
                        .append(" | ").append(fmt(endpoint.p95Ms()))
                        .append(" | ").append(fmt(endpoint.p99Ms()))
                        .append(" |\n");
            }
        }
    }

    private static String fmt(double value) {
        return String.format("%.2f", value);
    }

    public static String nowText() {
        return LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
    }
}
