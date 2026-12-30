package com.jxrisk.perf;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Phase 4A lightweight performance benchmark (JDK 17 HttpClient + fixed thread pools,
 * zero external heavy dependencies).
 *
 * <p>Scenario A measures dashboard throughput and P95/P99 across monitoring overview,
 * performance rank narrow table and declarative semantic view query. Scenario B verifies
 * resource bulkhead isolation by flooding background {@code local-deterministic} stress
 * tasks while foreground interactive queries are measured against a baseline.</p>
 */
public class PerfBenchmarkMain {

    private static final Pattern API_CODE_OK = Pattern.compile("\"code\"\\s*:\\s*\"0\"");
    private static final Pattern CODE_50301 = Pattern.compile("\"code\"\\s*:\\s*\"50301\"");

    public static void main(String[] args) {
        Map<String, String> options = parseArgs(args);
        Config config;
        try {
            config = Config.from(options);
        } catch (RuntimeException ex) {
            System.err.println("Invalid arguments: " + ex.getMessage());
            System.exit(2);
            return;
        }
        try {
            int exitCode = run(config);
            System.exit(exitCode);
        } catch (Exception ex) {
            System.err.println("[FAIL] Benchmark execution failed: " + ex.getMessage());
            ex.printStackTrace(System.err);
            System.exit(2);
        }
    }

    private static int run(Config config) throws Exception {
        String token = resolveToken(config);
        long[] stressIds = discoverStressConfig(config, token);

        List<Endpoint> endpoints = List.of(
                new Endpoint("monitoring-overview",
                        "GET",
                        "/api/v1/monitoring/runtime/overview/summary?bizDate=2026-12-30",
                        null),
                new Endpoint("performance-rank-narrow",
                        "GET",
                        "/api/v1/performance/winrate/summary?portId=DEMO_PTL_001&bizDate=2026-12-30",
                        null),
                new Endpoint("semantic-view-query",
                        "POST",
                        "/api/v1/datamid/semantic/views/v_portfolio_kpi_overview/query",
                        "{\"pageNo\":1,\"pageSize\":20}"));

        for (Endpoint endpoint : endpoints) {
            for (int i = 0; i < 3; i++) {
                send(config, endpoint, token);
            }
        }

        System.out.println("[INFO] Running scenario A: " + config.threads + " threads, "
                + config.durationSeconds + "s ...");
        BenchmarkReportWriter.LoadStats scenarioA = runLoad(config, endpoints, token, config.threads,
                Duration.ofSeconds(config.durationSeconds));
        boolean passA = scenarioA.errors() == 0 && scenarioA.p95Ms() < config.maxP95Ms;
        System.out.printf("[%s] Scenario A: requests=%d, qps=%.2f, p50=%.2fms, p95=%.2fms, "
                        + "p99=%.2fms, errors=%d, errorRate=%.2f%%%n",
                passA ? "PASS" : "FAIL", scenarioA.totalRequests(), scenarioA.qps(),
                scenarioA.p50Ms(), scenarioA.p95Ms(), scenarioA.p99Ms(),
                scenarioA.errors(), scenarioA.errorRatePercent());

        List<Endpoint> interactiveEndpoints = List.of(endpoints.get(0), endpoints.get(1));
        System.out.println("[INFO] Running scenario B: baseline foreground measurement ...");
        BenchmarkReportWriter.LoadStats baseline = runLoad(config, interactiveEndpoints, token, config.threads,
                Duration.ofSeconds(config.baselineSeconds));
        System.out.println("[INFO] Scenario B: foreground under background stress-test load ...");
        BackgroundRunner background = new BackgroundRunner(config, token, stressIds[1], stressIds[0]);
        background.start();
        Thread.sleep(300L);
        BenchmarkReportWriter.LoadStats underLoad = runLoad(config, interactiveEndpoints, token, config.threads,
                Duration.ofSeconds(config.durationSeconds));
        background.stop();

        BenchmarkReportWriter.BackgroundStats backgroundStats = background.snapshot();
        double degradationPercent = degradationPercent(baseline.p95Ms(), underLoad.p95Ms());
        boolean passB = underLoad.errors() == 0
                && underLoad.p95Ms() < config.maxP95Ms
                && degradationPercent <= config.maxDegradationPercent
                && backgroundStats.accepted() > 0;
        System.out.printf("[%s] Scenario B: baselineP95=%.2fms, underLoadP95=%.2fms, "
                        + "degradation=%.2f%%, fgErrors=%d, bgSubmitted=%d, bgAccepted=%d, "
                        + "bgRejected=%d%n",
                passB ? "PASS" : "FAIL", baseline.p95Ms(), underLoad.p95Ms(),
                degradationPercent, underLoad.errors(), backgroundStats.submitted(),
                backgroundStats.accepted(), backgroundStats.rejected());

        BenchmarkReportWriter.ScenarioBStats scenarioB = new BenchmarkReportWriter.ScenarioBStats(baseline, underLoad,
                degradationPercent, backgroundStats, passB);
        String notes = "Scenario A endpoints: monitoring overview narrow table, performance rank narrow "
                + "table, declarative semantic view. Scenario B foreground endpoints: interactive dashboard "
                + "monitoring overview and performance rank queries while local-deterministic stress-test "
                + "tasks are submitted continuously in the background.";
        BenchmarkReportWriter.ReportData report = new BenchmarkReportWriter.ReportData(
                BenchmarkReportWriter.nowText(), config.baseUrl, config.threads,
                config.durationSeconds, config.maxP95Ms, config.maxDegradationPercent,
                passA, scenarioA, passB, scenarioB, notes);
        Path output = Path.of(config.output);
        BenchmarkReportWriter.write(output, report);
        System.out.println("[OK] Report written to " + output.toAbsolutePath());
        return passA && passB ? 0 : 1;
    }

    // ------------------------------------------------------------------ auth / config discovery

    private static String resolveToken(Config config) throws Exception {
        if (config.token != null && !config.token.isBlank()) {
            return config.token.trim();
        }
        HttpResponse<String> captcha = sendRaw(config, "GET", "/api/v1/auth/captcha", null, null);
        requireStatus(captcha.statusCode(), captcha.body(), "GET /api/v1/auth/captcha");
        String captchaId = jsonString(captcha.body(), "captchaId");
        if (captchaId == null || captchaId.isBlank()) {
            throw new IllegalStateException("Captcha response missing captchaId: " + captcha.body());
        }
        String captchaCode = config.captchaCode;
        if (captchaCode == null || captchaCode.isBlank()) {
            captchaCode = System.getenv("PERF_CAPTCHA_CODE");
        }
        if (captchaCode == null || captchaCode.isBlank()) {
            captchaCode = resolveCaptchaViaDocker(config, captchaId);
        }
        if (captchaCode == null) {
            captchaCode = "";
        }
        String loginBody = "{\"username\":\"" + jsonEscape(config.username)
                + "\",\"password\":\"" + jsonEscape(config.password)
                + "\",\"captchaId\":\"" + jsonEscape(captchaId)
                + "\",\"captchaCode\":\"" + jsonEscape(captchaCode.trim()) + "\"}";
        HttpResponse<String> login = sendRaw(config, "POST", "/api/v1/auth/login", loginBody, null);
        if (login.statusCode() != 200 || !API_CODE_OK.matcher(login.body()).find()) {
            throw new IllegalStateException("Login failed (HTTP " + login.statusCode() + "): "
                    + login.body() + "; pass --captcha-code or --token when captcha cannot be resolved");
        }
        String token = jsonString(login.body(), "accessToken");
        if (token == null || token.isBlank()) {
            throw new IllegalStateException("Login response missing accessToken: " + login.body());
        }
        System.out.println("[INFO] Logged in as " + config.username);
        return token;
    }

    private static String resolveCaptchaViaDocker(Config config, String captchaId) {
        String containerId = firstNonBlankLine(runProcess("docker",
                "ps", "--filter", "label=com.docker.compose.service=mysql", "--format", "{{.ID}}"));
        if (containerId == null) {
            return null;
        }
        String safeId = captchaId.replace("'", "''");
        String sql = "SELECT captcha_value FROM sys_captcha_code WHERE id = '" + safeId + "' LIMIT 1;";
        String value = firstNonBlankLine(runProcess("docker", "exec",
                "-e", "MYSQL_PWD=" + config.dbPassword,
                containerId, "mysql", "-uroot", "-N", "-B", config.dbName, "-e", sql));
        return value == null ? null : value.trim();
    }

    private static String runProcess(String... command) {
        try {
            Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append('\n');
                }
            }
            if (!process.waitFor(8, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return null;
            }
            if (process.exitValue() != 0) {
                return null;
            }
            return output.toString();
        } catch (Exception ex) {
            return null;
        }
    }

    private static String firstNonBlankLine(String text) {
        if (text == null) {
            return null;
        }
        for (String line : text.split("\\R")) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty()) {
                return trimmed;
            }
        }
        return null;
    }

    private static long[] discoverStressConfig(Config config, String token) throws Exception {
        HttpResponse<String> scenarios = sendRaw(config, "GET",
                "/api/v1/stresstest/config/scenarios", null, token);
        HttpResponse<String> templates = sendRaw(config, "GET",
                "/api/v1/stresstest/config/templates", null, token);
        Long scenarioId = findIdNearCode(scenarios.body(), "scenarioCode", "ST_SCENE_RATE_50BP");
        if (scenarioId == null) {
            scenarioId = firstId(scenarios.body());
        }
        Long templateId = findIdNearCode(templates.body(), "templateCode", "ST_TPL_RATE");
        if (templateId == null) {
            templateId = firstId(templates.body());
        }
        if (scenarioId == null || templateId == null) {
            throw new IllegalStateException("Unable to discover stress-test template/scenario ids; "
                    + "scenario HTTP " + scenarios.statusCode() + ", template HTTP " + templates.statusCode());
        }
        return new long[]{scenarioId, templateId};
    }

    private static Long findIdNearCode(String body, String codeField, String codeValue) {
        if (body == null) {
            return null;
        }
        Pattern codePattern = Pattern.compile("\"" + Pattern.quote(codeField) + "\"\\s*:\\s*\""
                + Pattern.quote(codeValue) + "\"");
        Matcher matcher = codePattern.matcher(body);
        if (!matcher.find()) {
            return null;
        }
        int start = Math.max(0, matcher.start() - 240);
        String window = body.substring(start, matcher.end());
        Matcher idMatcher = Pattern.compile("\"id\"\\s*:\\s*(\\d+)").matcher(window);
        Long id = null;
        while (idMatcher.find()) {
            id = Long.parseLong(idMatcher.group(1));
        }
        return id;
    }

    private static Long firstId(String body) {
        if (body == null) {
            return null;
        }
        Matcher matcher = Pattern.compile("\"id\"\\s*:\\s*(\\d+)").matcher(body);
        return matcher.find() ? Long.parseLong(matcher.group(1)) : null;
    }

    // ------------------------------------------------------------------ load generation

    private static BenchmarkReportWriter.LoadStats runLoad(Config config, List<Endpoint> endpoints, String token,
                                     int threads, Duration duration) throws Exception {
        ConcurrentLinkedQueue<Sample> samples = new ConcurrentLinkedQueue<>();
        ExecutorService pool = Executors.newFixedThreadPool(threads, runnable -> {
            Thread thread = new Thread(runnable, "perf-worker");
            thread.setDaemon(true);
            return thread;
        });
        CountDownLatch gate = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        long deadlineNanos = System.nanoTime() + duration.toNanos();
        long startNanos = System.nanoTime();
        AtomicInteger threadSeq = new AtomicInteger();
        for (int t = 0; t < threads; t++) {
            final int threadId = threadSeq.getAndIncrement();
            pool.submit(() -> {
                try {
                    gate.await();
                    int index = threadId;
                    while (System.nanoTime() < deadlineNanos) {
                        Endpoint endpoint = endpoints.get(index++ % endpoints.size());
                        samples.add(executeSample(config, endpoint, token));
                    }
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } finally {
                    done.countDown();
                }
            });
        }
        gate.countDown();
        done.await(duration.toSeconds() + 30, TimeUnit.SECONDS);
        long elapsedNanos = System.nanoTime() - startNanos;
        pool.shutdownNow();
        pool.awaitTermination(5, TimeUnit.SECONDS);
        return aggregate(samples, elapsedNanos, endpoints);
    }

    private static Sample executeSample(Config config, Endpoint endpoint, String token) {
        long start = System.nanoTime();
        try {
            HttpResponse<String> response = sendRaw(config, endpoint.method, endpoint.path,
                    endpoint.body, token);
            long elapsed = System.nanoTime() - start;
            boolean success = response.statusCode() == 200
                    && API_CODE_OK.matcher(response.body()).find();
            String error = success ? null : ("HTTP " + response.statusCode() + " " + shorten(response.body()));
            return new Sample(endpoint.id, elapsed, success, error);
        } catch (Exception ex) {
            long elapsed = System.nanoTime() - start;
            return new Sample(endpoint.id, elapsed, false, ex.getClass().getSimpleName()
                    + ": " + ex.getMessage());
        }
    }

    private static BenchmarkReportWriter.LoadStats aggregate(ConcurrentLinkedQueue<Sample> samples, long elapsedNanos,
                                       List<Endpoint> endpoints) {
        List<Sample> all = new ArrayList<>(samples);
        Map<String, List<Sample>> byEndpoint = new LinkedHashMap<>();
        for (Endpoint endpoint : endpoints) {
            byEndpoint.put(endpoint.id, new ArrayList<>());
        }
        for (Sample sample : all) {
            byEndpoint.computeIfAbsent(sample.endpoint, key -> new ArrayList<>()).add(sample);
        }
        Map<String, BenchmarkReportWriter.EndpointStats> endpointStats = new LinkedHashMap<>();
        for (Endpoint endpoint : endpoints) {
            List<Sample> list = byEndpoint.get(endpoint.id);
            endpointStats.put(endpoint.id, endpointStats(endpoint.id, list, elapsedNanos));
        }
        return overall(all, elapsedNanos, endpointStats);
    }

    private static BenchmarkReportWriter.LoadStats overall(List<Sample> samples, long elapsedNanos,
                                     Map<String, BenchmarkReportWriter.EndpointStats> endpointStats) {
        long elapsedMs = Math.max(1L, TimeUnit.NANOSECONDS.toMillis(elapsedNanos));
        int total = samples.size();
        long errors = samples.stream().filter(sample -> !sample.success).count();
        double[] percentiles = percentiles(samples);
        double qps = elapsedNanos <= 0 ? 0 : total / (elapsedNanos / 1_000_000_000.0);
        double errorRate = total == 0 ? 0 : (errors * 100.0 / total);
        return new BenchmarkReportWriter.LoadStats(total, errors, errorRate, qps, percentiles[0], percentiles[1],
                percentiles[2], elapsedMs, endpointStats);
    }

    private static BenchmarkReportWriter.EndpointStats endpointStats(String endpoint,
                                                                    List<Sample> samples,
                                                                    long elapsedNanos) {
        int total = samples.size();
        long errors = samples.stream().filter(sample -> !sample.success).count();
        double[] percentiles = percentiles(samples);
        double qps = elapsedNanos <= 0 ? 0 : total / (elapsedNanos / 1_000_000_000.0);
        double errorRate = total == 0 ? 0 : (errors * 100.0 / total);
        return new BenchmarkReportWriter.EndpointStats(endpoint, total, errors, errorRate,
                qps, percentiles[0], percentiles[1], percentiles[2]);
    }

    private static double[] percentiles(List<Sample> samples) {
        if (samples.isEmpty()) {
            return new double[]{0, 0, 0};
        }
        double[] values = new double[samples.size()];
        for (int i = 0; i < samples.size(); i++) {
            values[i] = samples.get(i).latencyNanos / 1_000_000.0;
        }
        java.util.Arrays.sort(values);
        return new double[]{
                percentile(values, 50.0),
                percentile(values, 95.0),
                percentile(values, 99.0)
        };
    }

    private static double percentile(double[] sortedValues, double percentile) {
        if (sortedValues.length == 0) {
            return 0;
        }
        int index = (int) Math.ceil(percentile / 100.0 * sortedValues.length) - 1;
        index = Math.max(0, Math.min(sortedValues.length - 1, index));
        return sortedValues[index];
    }

    private static double degradationPercent(double baselineP95, double underLoadP95) {
        if (baselineP95 <= 0) {
            return underLoadP95 <= 0 ? 0 : 100.0;
        }
        return Math.max(0.0, (underLoadP95 - baselineP95) * 100.0 / baselineP95);
    }

    // ------------------------------------------------------------------ HTTP helpers

    private static Sample send(Config config, Endpoint endpoint, String token) {
        return executeSample(config, endpoint, token);
    }

    private static HttpResponse<String> sendRaw(Config config, String method, String path,
                                                String body, String token)
            throws IOException, InterruptedException {
        HttpRequest.Builder builder = HttpRequest.newBuilder(
                        URI.create(config.normalizedBaseUrl() + path))
                .timeout(Duration.ofSeconds(15))
                .header("Accept", "application/json");
        if (token != null && !token.isBlank()) {
            builder.header("Authorization", "Bearer " + token);
        }
        if ("GET".equalsIgnoreCase(method)) {
            builder.GET();
        } else {
            builder.header("Content-Type", "application/json");
            builder.method(method, HttpRequest.BodyPublishers.ofString(
                    body == null ? "{}" : body, StandardCharsets.UTF_8));
        }
        return config.httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private static void requireStatus(int status, String body, String action) {
        if (status != 200) {
            throw new IllegalStateException(action + " failed with HTTP " + status + ": " + body);
        }
    }

    private static String jsonString(String body, String field) {
        if (body == null) {
            return null;
        }
        Pattern pattern = Pattern.compile("\"" + Pattern.quote(field) + "\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"");
        Matcher matcher = pattern.matcher(body);
        if (!matcher.find()) {
            return null;
        }
        return matcher.group(1).replace("\\\"", "\"").replace("\\\\", "\\");
    }

    private static String jsonEscape(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static String shorten(String text) {
        if (text == null) {
            return "";
        }
        String singleLine = text.replaceAll("\\s+", " ").trim();
        return singleLine.length() <= 160 ? singleLine : singleLine.substring(0, 160) + "...";
    }

    private static Map<String, String> parseArgs(String[] args) {
        Map<String, String> options = new LinkedHashMap<>();
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            if (!arg.startsWith("--")) {
                continue;
            }
            String key = arg.substring(2);
            String value = "true";
            int equals = key.indexOf('=');
            if (equals >= 0) {
                value = key.substring(equals + 1);
                key = key.substring(0, equals);
            } else if (i + 1 < args.length && !args[i + 1].startsWith("--")) {
                value = args[++i];
            }
            options.put(key, value);
        }
        return options;
    }

    // ------------------------------------------------------------------ model

    private record Endpoint(String id, String method, String path, String body) {
    }

    private record Sample(String endpoint, long latencyNanos, boolean success, String error) {
    }


    private static final class BackgroundRunner {
        private final Config config;
        private final String token;
        private final long templateId;
        private final long scenarioId;
        private final AtomicBoolean running = new AtomicBoolean(false);
        private final AtomicInteger sequence = new AtomicInteger();
        private final AtomicLong submitted = new AtomicLong();
        private final AtomicLong accepted = new AtomicLong();
        private final AtomicLong rejected = new AtomicLong();
        private final AtomicLong errors = new AtomicLong();
        private ExecutorService pool;

        private BackgroundRunner(Config config, String token, long templateId, long scenarioId) {
            this.config = config;
            this.token = token;
            this.templateId = templateId;
            this.scenarioId = scenarioId;
        }

        void start() {
            running.set(true);
            int threads = Math.max(1, config.backgroundThreads);
            pool = Executors.newFixedThreadPool(threads, runnable -> {
                Thread thread = new Thread(runnable, "perf-bg-" + sequence.incrementAndGet());
                thread.setDaemon(true);
                return thread;
            });
            String body = "{\"templateId\":" + templateId + ",\"scenarioId\":" + scenarioId
                    + ",\"portIds\":[\"DEMO_PTL_001\"],\"bizDate\":\"2026-12-30\","
                    + "\"engineType\":\"local-deterministic\"}";
            for (int i = 0; i < threads; i++) {
                pool.submit(() -> {
                    while (running.get()) {
                        submitted.incrementAndGet();
                        try {
                            HttpResponse<String> response = sendRaw(config, "POST",
                                    "/api/v1/stresstest/tasks", body, token);
                            String responseBody = response.body() == null ? "" : response.body();
                            if (response.statusCode() == 200 && API_CODE_OK.matcher(responseBody).find()) {
                                accepted.incrementAndGet();
                            } else if (response.statusCode() == 429 || response.statusCode() == 503
                                    || CODE_50301.matcher(responseBody).find()) {
                                rejected.incrementAndGet();
                            } else {
                                errors.incrementAndGet();
                            }
                        } catch (InterruptedException ex) {
                            Thread.currentThread().interrupt();
                            return;
                        } catch (Exception ex) {
                            errors.incrementAndGet();
                        }
                        try {
                            Thread.sleep(150L);
                        } catch (InterruptedException ex) {
                            Thread.currentThread().interrupt();
                            return;
                        }
                    }
                });
            }
        }

        void stop() {
            running.set(false);
            if (pool != null) {
                pool.shutdownNow();
                try {
                    pool.awaitTermination(3, TimeUnit.SECONDS);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
            }
        }

        BenchmarkReportWriter.BackgroundStats snapshot() {
            return new BenchmarkReportWriter.BackgroundStats(submitted.get(), accepted.get(),
                    rejected.get(), errors.get());
        }
    }

    private static final class Config {
        private final String baseUrl;
        private final String username;
        private final String password;
        private final String captchaCode;
        private final String token;
        private final String dbName;
        private final String dbPassword;
        private final int threads;
        private final int backgroundThreads;
        private final int durationSeconds;
        private final int baselineSeconds;
        private final long maxP95Ms;
        private final double maxDegradationPercent;
        private final String output;
        private final HttpClient httpClient;

        private Config(String baseUrl, String username, String password, String captchaCode,
                       String token, String dbName, String dbPassword, int threads,
                       int backgroundThreads, int durationSeconds, int baselineSeconds,
                       long maxP95Ms, double maxDegradationPercent, String output) {
            this.baseUrl = baseUrl;
            this.username = username;
            this.password = password;
            this.captchaCode = captchaCode;
            this.token = token;
            this.dbName = dbName;
            this.dbPassword = dbPassword;
            this.threads = threads;
            this.backgroundThreads = backgroundThreads;
            this.durationSeconds = durationSeconds;
            this.baselineSeconds = baselineSeconds;
            this.maxP95Ms = maxP95Ms;
            this.maxDegradationPercent = maxDegradationPercent;
            this.output = output;
            this.httpClient = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(5))
                    .version(HttpClient.Version.HTTP_1_1)
                    .build();
        }

        static Config from(Map<String, String> options) {
            String baseUrl = options.getOrDefault("base-url", "http://localhost:8080");
            String username = options.getOrDefault("username", "padmin");
            String password = options.getOrDefault("password", "Admin@12345");
            String captchaCode = options.get("captcha-code");
            String token = options.get("token");
            String dbName = options.getOrDefault("db-name", envOr("MYSQL_DATABASE", "cebrisk"));
            String dbPassword = options.getOrDefault("db-password", envOr("DB_PASSWORD", "demo"));
            int threads = intOption(options, "threads", 20);
            int backgroundThreads = intOption(options, "background-threads", 6);
            int durationSeconds = intOption(options, "duration-seconds", 5);
            int baselineSeconds = intOption(options, "baseline-seconds", 2);
            long maxP95Ms = (long) doubleOption(options, "max-p95-ms", 200.0);
            double maxDegradationPercent = doubleOption(options, "max-degradation-percent", 50.0);
            String output = options.getOrDefault("output", "perf-report.md");
            return new Config(baseUrl, username, password, captchaCode, token, dbName, dbPassword,
                    threads, backgroundThreads, durationSeconds, baselineSeconds,
                    maxP95Ms, maxDegradationPercent, output);
        }

        String normalizedBaseUrl() {
            return baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        }

        private static String envOr(String name, String defaultValue) {
            String value = System.getenv(name);
            return value == null || value.isBlank() ? defaultValue : value;
        }

        private static int intOption(Map<String, String> options, String key, int defaultValue) {
            String raw = options.get(key);
            if (raw == null || raw.isBlank()) {
                return defaultValue;
            }
            try {
                return Integer.parseInt(raw.trim());
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("--" + key + " must be an integer: " + raw);
            }
        }

        private static double doubleOption(Map<String, String> options, String key, double defaultValue) {
            String raw = options.get(key);
            if (raw == null || raw.isBlank()) {
                return defaultValue;
            }
            try {
                return Double.parseDouble(raw.trim());
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("--" + key + " must be a number: " + raw);
            }
        }
    }
}
