package com.jxrisk.app.features.stresstest;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxdatamid.plugin.dialect.clickhouse.ClickHouseCollapseWriter;
import com.jxdatamid.spi.dialect.DataSourceDialectSpi;
import com.jxrisk.app.datamid.queue.IsolatedExecutorConfig;
import com.jxrisk.app.platform.auth.JwtTokenProvider;
import com.jxrisk.app.platform.cache.CacheInvalidationService;
import com.jxrisk.ext.api.DomainEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({StressExecutionEngineTest.ClickHouseTestConfig.class,
        StressExecutionEngineTest.EventTestConfig.class})
class StressExecutionEngineTest {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);
    private static final String RANDOM = UUID.randomUUID().toString().replace("-", "");
    private static final String JDBC_URL =
            "jdbc:h2:mem:stresstest_engine_" + RANDOM + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final String CK_JDBC_URL =
            "jdbc:h2:mem:stresstest_engine_ck_" + RANDOM + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final String API_SECRET = "stresstest-engine-test-secret";
    private static final List<String> PERMISSIONS = List.of(
            "stresstest:config:view", "stresstest:config:write");

    static {
        initializeMySqlDatabase();
        initializeClickHouseDatabase();
    }

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("jxdatamid.metadata.jdbc-url", () -> JDBC_URL);
        registry.add("jxdatamid.metadata.username", () -> "sa");
        registry.add("jxdatamid.metadata.password", () -> "");
        registry.add("acl.persistence.jdbc-url", () -> JDBC_URL);
        registry.add("acl.persistence.username", () -> "sa");
        registry.add("acl.persistence.password", () -> "");
        registry.add("spring.flyway.enabled", () -> "false");
        registry.add("platform.security.jwt.secret",
                () -> "test-platform-jwt-secret-0123456789abcdefghijklmnopqrstuvwxyz");
        registry.add("platform.security.captcha.enabled", () -> "false");
        registry.add("platform.clickhouse.enabled", () -> "false");
        registry.add("features.integration.risk-inbound.api-secret", () -> API_SECRET);
        registry.add("features.stresstest.local-phase-delay-ms", () -> "1000");
        registry.add("jxdatamid.plugin-dir", () -> "./target/stresstest-engine-test-empty-plugins");
    }

    @LocalServerPort
    private int port;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private CacheInvalidationService cacheInvalidationService;

    @Autowired
    private IsolatedExecutorConfig isolatedExecutorConfig;

    @Autowired
    private ClickHouseTestConfig.CapturingCollapseWriter capturingCollapseWriter;

    @Autowired
    private EventTestConfig.EventRecorder eventRecorder;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3)).build();

    private String token;

    @BeforeEach
    void setUp() throws Exception {
        token = jwtTokenProvider.generateAccessToken("alice", "ORG-ROOT", "N", PERMISSIONS);
        eventRecorder.clear();
        cacheInvalidationService.clearHistory();
        capturingCollapseWriter.clear();
        for (String table : List.of("st_scenario", "st_template", "st_task_run",
                "st_liquidity_coeff", "st_factor_calc_preset", "jx_acl_task", "jx_acl_idempotency")) {
            execMySql("DELETE FROM " + table);
        }
        for (String table : List.of("tag_ptl_fin_daily", "tag_ptl_risk_daily")) {
            execCk("DELETE FROM " + table);
        }
        execCk("INSERT INTO tag_ptl_fin_daily (PORT_ID, VALID_DATE, NAV, NET_ASSET, _sign) "
                + "VALUES ('DEMO_PTL_001', '2026-12-30', 1.000000, 1000000.000000, 1)");
        execCk("INSERT INTO tag_ptl_risk_daily (PORT_ID, VALID_DATE, PTL_DURATION, _sign) "
                + "VALUES ('DEMO_PTL_001', '2026-12-30', 4.000000, 1)");
    }

    @Test
    void t3d_2_01_localEngineTaskSucceedsWritesResultsCalcProcAndSseProgress() throws Exception {
        long[] ids = createRateScenarioAndTemplate();
        long scenarioId = ids[0];
        long templateId = ids[1];

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("templateId", templateId);
        body.put("scenarioId", scenarioId);
        body.put("portIds", List.of("DEMO_PTL_001"));
        body.put("bizDate", "2026-12-30");
        body.put("engineType", "local-deterministic");
        HttpResponse<String> submitted = postJson("/api/v1/stresstest/tasks", body);
        assertThat(submitted.statusCode()).as(submitted.body()).isEqualTo(200);
        JsonNode submittedData = MAPPER.readTree(submitted.body()).get("data");
        String taskId = submittedData.get("taskId").asText();
        assertThat(taskId).isNotBlank();
        assertThat(submittedData.get("state").asText()).isEqualTo("QUEUED");

        awaitUntil(() -> "SUCCEEDED".equals(taskStatus(taskId)), Duration.ofSeconds(15));

        HttpResponse<String> detail = get("/api/v1/stresstest/tasks/" + taskId);
        assertThat(detail.statusCode()).as(detail.body()).isEqualTo(200);
        JsonNode detailData = MAPPER.readTree(detail.body()).get("data");
        assertThat(detailData.get("status").asText()).isEqualTo("SUCCEEDED");
        assertThat(detailData.get("progress").asInt()).isEqualTo(100);
        assertThat(detailData.get("engineType").asText()).isEqualTo("local-deterministic");
        assertThat(detailData.get("durationMs").isNumber()).isTrue();
        assertThat(detailData.get("portIds").toString()).contains("DEMO_PTL_001");

        assertThat(queryLong("SELECT COUNT(*) FROM st_task_run WHERE task_id = '" + taskId
                + "' AND status = 'SUCCEEDED' AND progress = 100 AND duration_ms IS NOT NULL")).isEqualTo(1L);

        List<DataSourceDialectSpi.BatchWritePlan> portPlans =
                capturingCollapseWriter.plansFor("tag_st_port_ind_value");
        assertThat(portPlans).hasSize(1);
        Map<String, Object> portRow = portPlans.get(0).rows().get(0);
        assertThat(portRow.get("TEST_ID")).isEqualTo(taskId);
        assertThat(portRow.get("PORT_ID")).isEqualTo("DEMO_PTL_001");
        assertThat(portRow.get("NEXT_OPEN_START_DATE")).isNotNull();
        assertThat(portRow).containsKeys("AVG_REMAIN_DURAION_CTH", "P_INVESTER_PERCENT", "I_INVESTER_PERCENT");
        assertThat((BigDecimal) portRow.get("NV_FALL_AMT_LIGHT")).isEqualByComparingTo("-20000.000000");
        assertThat((BigDecimal) portRow.get("NET_VALUE_FALL_LIGHT")).isEqualByComparingTo("-0.020000");
        assertThat((BigDecimal) portRow.get("PRESS_NV_LIGHT")).isEqualByComparingTo("980000.000000");
        assertThat((BigDecimal) portRow.get("P_INVESTER_PERCENT")).isEqualByComparingTo("0.300000");
        assertThat((BigDecimal) portRow.get("I_INVESTER_PERCENT")).isEqualByComparingTo("0.700000");
        assertThat((BigDecimal) portRow.get("AVG_REMAIN_DURAION_CTH")).isEqualByComparingTo("4.000000");

        List<DataSourceDialectSpi.BatchWritePlan> assetPlans =
                capturingCollapseWriter.plansFor("tag_st_asset_ind_value");
        assertThat(assetPlans).hasSize(1);
        Map<String, Object> assetRow = assetPlans.get(0).rows().get(0);
        assertThat(assetRow.get("TEST_ID")).isEqualTo(taskId);
        assertThat(assetRow.get("SEC_ID")).isNotNull();
        assertThat(assetRow.get("MDATE")).isNotNull();
        assertThat(assetRow.get("ST_OBJ_TYPE")).isNotNull();
        assertThat(assetRow.get("OUPON_SPECIES")).isNotNull();
        assertThat((BigDecimal) assetRow.get("M_DURATION")).isEqualByComparingTo("4.000000");

        List<DataSourceDialectSpi.BatchWritePlan> expPlans =
                capturingCollapseWriter.plansFor("tag_st_port_ind_value_exp");
        assertThat(expPlans).hasSize(1);
        List<Map<String, Object>> expRows = expPlans.get(0).rows();
        assertThat(expRows).isNotEmpty();
        boolean foundCoreExplain = false;
        for (Map<String, Object> row : expRows) {
            assertThat(row.get("TEST_ID")).isEqualTo(taskId);
            assertThat(row.get("PORT_ID")).isEqualTo("DEMO_PTL_001");
            assertThat(row.get("CODE")).isNotNull();
            assertThat(row.get("IND_ID")).isNotNull();
            assertThat(row.get("LEVEL")).isNotNull();
            assertThat(String.valueOf(row.get("CALC_PROC"))).contains("Δy");
            if ("NET_VALUE_FALL_AMT".equals(row.get("IND_ID")) && "轻".equals(row.get("LEVEL"))) {
                foundCoreExplain = true;
                assertThat((BigDecimal) row.get("IND_VALUE")).isEqualByComparingTo("-20000.000000");
                assertThat(String.valueOf(row.get("CALC_PROC"))).contains("-20000.000000");
            }
        }
        assertThat(foundCoreExplain).isTrue();

        HttpResponse<String> eventsResp = get("/api/v1/acl/tasks/" + taskId + "/events");
        assertThat(eventsResp.statusCode()).as(eventsResp.body()).isEqualTo(200);
        JsonNode eventsData = MAPPER.readTree(eventsResp.body()).get("data");
        List<String> progressPhases = new ArrayList<>();
        List<Integer> progressPercents = new ArrayList<>();
        List<Long> seqs = new ArrayList<>();
        boolean succeededTerminal = false;
        for (JsonNode event : eventsData) {
            seqs.add(event.get("seq").asLong());
            if ("progress".equals(event.get("type").asText())) {
                progressPhases.add(event.get("phase").asText());
                progressPercents.add(event.get("progressPercent").asInt());
            }
            if ("terminal".equals(event.get("type").asText())
                    && "SUCCEEDED".equals(event.get("state").asText())
                    && event.get("progressPercent").asInt() == 100) {
                succeededTerminal = true;
            }
        }
        assertThat(succeededTerminal).isTrue();
        assertThat(progressPhases).containsSubsequence("LOADING_DATA", "CALCULATING", "WRITING_RESULT");
        assertThat(progressPercents).contains(20, 60, 90);
        assertThat(seqs).isSorted();

        List<DomainEvent> completedEvents = eventRecorder.events.stream()
                .filter(event -> DomainEvent.EVENT_STRESSTEST_COMPLETED.equals(event.eventType()))
                .toList();
        assertThat(completedEvents).hasSize(1);
        DomainEvent completed = completedEvents.get(0);
        assertThat(completed.state()).isEqualTo(DomainEvent.STATE_SUCCEEDED);
        assertThat(String.valueOf(completed.payload().get("taskId"))).isEqualTo(taskId);
        assertThat(String.valueOf(completed.payload().get("status"))).isEqualTo("SUCCEEDED");
        assertThat(String.valueOf(completed.payload().get("engineType"))).isEqualTo("local-deterministic");

        HttpResponse<String> listed = get("/api/v1/stresstest/tasks?page=1&pageSize=10");
        assertThat(listed.statusCode()).as(listed.body()).isEqualTo(200);
        JsonNode listData = MAPPER.readTree(listed.body()).get("data");
        assertThat(listData.get("total").asLong()).isGreaterThanOrEqualTo(1L);
        assertThat(listData.get("items").toString()).contains(taskId);
    }

    @Test
    void t3d_2_02_factorCalcSimulateMatchesManualBaselineWithSixDecimalsAndNoPersistence()
            throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("portId", "DEMO_PTL_001");
        body.put("bizDate", "2026-12-30");
        body.put("factorType", "RATE");
        body.put("shockBp", 50);
        HttpResponse<String> response = postJson("/api/v1/stresstest/factor-calc/simulate", body);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        JsonNode data = MAPPER.readTree(response.body()).get("data");
        assertThat(data.get("portId").asText()).isEqualTo("DEMO_PTL_001");
        BigDecimal baseNav = data.get("baseNav").decimalValue();
        BigDecimal shockedNav = data.get("shockedNav").decimalValue();
        BigDecimal pnl = data.get("pnl").decimalValue();
        BigDecimal drawdownPct = data.get("drawdownPct").decimalValue();
        assertThat(baseNav).isEqualByComparingTo("1000000.000000");
        assertThat(shockedNav).isEqualByComparingTo("980000.000000");
        assertThat(pnl).isEqualByComparingTo("-20000.000000");
        assertThat(drawdownPct).isEqualByComparingTo("-2.000000");
        assertThat(response.body()).contains("\"baseNav\":1000000.000000")
                .contains("\"shockedNav\":980000.000000")
                .contains("\"pnl\":-20000.000000")
                .contains("\"drawdownPct\":-2.000000");
        assertThat(data.get("calcProc").asText()).contains("Δy", "-20000.000000", "-2.000000");

        Map<String, Object> creditBody = new LinkedHashMap<>();
        creditBody.put("portId", "DEMO_PTL_001");
        creditBody.put("bizDate", "2026-12-30");
        creditBody.put("factorType", "CREDIT_SPREAD");
        creditBody.put("shockBp", 80);
        creditBody.put("baseNav", new BigDecimal("1000000"));
        creditBody.put("modifiedDuration", new BigDecimal("4"));
        HttpResponse<String> creditResp = postJson(
                "/api/v1/stresstest/factor-calc/simulate", creditBody);
        assertThat(creditResp.statusCode()).as(creditResp.body()).isEqualTo(200);
        JsonNode creditData = MAPPER.readTree(creditResp.body()).get("data");
        assertThat(creditData.get("pnl").decimalValue()).isEqualByComparingTo("-32000.000000");
        assertThat(creditData.get("shockedNav").decimalValue()).isEqualByComparingTo("968000.000000");
        assertThat(creditData.get("drawdownPct").decimalValue()).isEqualByComparingTo("-3.200000");
        assertThat(creditData.get("calcProc").asText()).contains("信用利差");

        assertThat(capturingCollapseWriter.plansFor("tag_st_port_ind_value")).isEmpty();
        assertThat(capturingCollapseWriter.plansFor("tag_st_asset_ind_value")).isEmpty();
        assertThat(capturingCollapseWriter.plansFor("tag_st_port_ind_value_exp")).isEmpty();
        assertThat(queryLong("SELECT COUNT(*) FROM st_task_run")).isZero();
    }

    @Test
    void t3d_2_03_cancelRunningTaskTransitionsToCancelledWithoutResultWritesOrThreadLeak()
            throws Exception {
        long[] ids = createRateScenarioAndTemplate();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("templateId", ids[1]);
        body.put("scenarioId", ids[0]);
        body.put("portIds", List.of("DEMO_PTL_001"));
        body.put("bizDate", "2026-12-30");
        body.put("engineType", "local-deterministic");
        HttpResponse<String> submitted = postJson("/api/v1/stresstest/tasks", body);
        assertThat(submitted.statusCode()).as(submitted.body()).isEqualTo(200);
        String taskId = MAPPER.readTree(submitted.body()).get("data").get("taskId").asText();

        awaitUntil(() -> {
            try {
                JsonNode data = MAPPER.readTree(get("/api/v1/stresstest/tasks/" + taskId).body()).get("data");
                return "RUNNING".equals(data.get("status").asText()) && data.get("progress").asInt() >= 60;
            } catch (Exception ex) {
                return false;
            }
        }, Duration.ofSeconds(5));

        HttpResponse<String> cancelled = postJson(
                "/api/v1/stresstest/tasks/" + taskId + "/cancel", Map.of());
        assertThat(cancelled.statusCode()).as(cancelled.body()).isEqualTo(200);
        assertThat(MAPPER.readTree(cancelled.body()).get("data").get("state").asText())
                .isEqualTo("CANCELLED");

        awaitUntil(() -> "CANCELLED".equals(taskStatus(taskId)), Duration.ofSeconds(5));
        awaitUntil(() -> isolatedExecutorConfig.pool(IsolatedExecutorConfig.QUEUE_FIN_HEAVY)
                .getActiveCount() == 0, Duration.ofSeconds(5));
        Thread.sleep(200);

        JsonNode detail = MAPPER.readTree(get("/api/v1/stresstest/tasks/" + taskId).body()).get("data");
        assertThat(detail.get("status").asText()).isEqualTo("CANCELLED");
        assertThat(detail.get("progress").asInt()).isEqualTo(100);
        assertThat(queryString("SELECT state FROM jx_acl_task WHERE task_id = '" + taskId + "'"))
                .isEqualTo("CANCELLED");
        assertThat(queryLong("SELECT COUNT(*) FROM st_task_run WHERE task_id = '" + taskId
                + "' AND status = 'CANCELLED'")).isEqualTo(1L);
        assertThat(capturingCollapseWriter.plansFor("tag_st_port_ind_value")).isEmpty();
        assertThat(capturingCollapseWriter.plansFor("tag_st_asset_ind_value")).isEmpty();
        assertThat(capturingCollapseWriter.plansFor("tag_st_port_ind_value_exp")).isEmpty();

        List<DomainEvent> completedEvents = eventRecorder.events.stream()
                .filter(event -> DomainEvent.EVENT_STRESSTEST_COMPLETED.equals(event.eventType()))
                .toList();
        assertThat(completedEvents).anyMatch(event ->
                taskId.equals(String.valueOf(event.payload().get("taskId")))
                        && "CANCELLED".equals(String.valueOf(event.payload().get("status"))));
        assertThat(completedEvents).noneMatch(event ->
                taskId.equals(String.valueOf(event.payload().get("taskId")))
                        && "SUCCEEDED".equals(String.valueOf(event.payload().get("status"))));

        HttpResponse<String> eventsResp = get("/api/v1/acl/tasks/" + taskId + "/events");
        JsonNode eventsData = MAPPER.readTree(eventsResp.body()).get("data");
        boolean cancelledTerminal = false;
        for (JsonNode event : eventsData) {
            if ("terminal".equals(event.get("type").asText())
                    && "CANCELLED".equals(event.get("state").asText())) {
                cancelledTerminal = true;
            }
        }
        assertThat(cancelledTerminal).isTrue();
        assertThat(isolatedExecutorConfig.pool(IsolatedExecutorConfig.QUEUE_FIN_HEAVY)
                .getActiveCount()).isZero();
    }

    // ------------------------------------------------------------------ helpers

    private long[] createRateScenarioAndTemplate() throws Exception {
        Map<String, Object> scenario = new LinkedHashMap<>();
        scenario.put("scenarioCode", "ST_T2_RATE_50");
        scenario.put("scenarioName", "利率+50bp");
        scenario.put("scenarioType", "RATE");
        scenario.put("shockParams", Map.of("rateShiftBp", 50));
        HttpResponse<String> scenarioResp = postJson("/api/v1/stresstest/config/scenarios", scenario);
        assertThat(scenarioResp.statusCode()).as(scenarioResp.body()).isEqualTo(200);
        long scenarioId = MAPPER.readTree(scenarioResp.body()).get("data").get("id").asLong();

        Map<String, Object> template = new LinkedHashMap<>();
        template.put("templateCode", "ST_T2_TPL");
        template.put("templateName", "利率冲击模板");
        template.put("scenarioIds", List.of(scenarioId));
        template.put("outputIndicators", List.of("NET_VALUE_FALL_LIGHT"));
        template.put("portIds", List.of("DEMO_PTL_001"));
        HttpResponse<String> templateResp = postJson("/api/v1/stresstest/config/templates", template);
        assertThat(templateResp.statusCode()).as(templateResp.body()).isEqualTo(200);
        long templateId = MAPPER.readTree(templateResp.body()).get("data").get("id").asLong();
        return new long[]{scenarioId, templateId};
    }

    private String taskStatus(String taskId) {
        try {
            HttpResponse<String> response = get("/api/v1/stresstest/tasks/" + taskId);
            if (response.statusCode() != 200) {
                return "";
            }
            return MAPPER.readTree(response.body()).get("data").get("status").asText();
        } catch (Exception ex) {
            return "";
        }
    }

    private static void awaitUntil(BooleanSupplier condition, Duration timeout) throws Exception {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < deadline) {
            if (condition.getAsBoolean()) {
                return;
            }
            Thread.sleep(20L);
        }
        assertThat(condition.getAsBoolean()).as("condition not met within " + timeout).isTrue();
    }

    private HttpResponse<String> postJson(String path, Object body) throws Exception {
        String json = MAPPER.writeValueAsString(body == null ? Map.of() : body);
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(10))
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + token)
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(10))
                .GET()
                .header("Authorization", "Bearer " + token)
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private static long queryLong(String sql) throws Exception {
        try (Connection conn = DriverManager.getConnection(JDBC_URL, "sa", "");
             PreparedStatement ps = conn.prepareStatement(sql);
             var rs = ps.executeQuery()) {
            rs.next();
            return rs.getLong(1);
        }
    }

    private static String queryString(String sql) throws Exception {
        try (Connection conn = DriverManager.getConnection(JDBC_URL, "sa", "");
             PreparedStatement ps = conn.prepareStatement(sql);
             var rs = ps.executeQuery()) {
            rs.next();
            return rs.getString(1);
        }
    }

    private static void execMySql(String sql, Object... params) throws Exception {
        exec(JDBC_URL, sql, params);
    }

    private static void execCk(String sql, Object... params) throws Exception {
        exec(CK_JDBC_URL, sql, params);
    }

    private static void exec(String url, String sql, Object... params) throws Exception {
        try (Connection conn = DriverManager.getConnection(url, "sa", "");
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            ps.executeUpdate();
        }
    }

    // ------------------------------------------------------------------ test configs

    @TestConfiguration
    static class ClickHouseTestConfig {

        @Bean(name = "clickHouseJdbcTemplate")
        JdbcTemplate clickHouseJdbcTemplate() {
            return new JdbcTemplate(new DriverManagerDataSource(CK_JDBC_URL, "sa", ""));
        }

        @Bean(name = "clickHouseCollapseWriter")
        CapturingCollapseWriter clickHouseCollapseWriter() {
            return new CapturingCollapseWriter();
        }

        static class CapturingCollapseWriter extends ClickHouseCollapseWriter {

            private final List<DataSourceDialectSpi.BatchWritePlan> plans = new CopyOnWriteArrayList<>();

            CapturingCollapseWriter() {
                super(null, null);
            }

            @Override
            public DataSourceDialectSpi.BatchWriteResult write(DataSourceDialectSpi.BatchWritePlan plan) {
                plans.add(plan);
                return new DataSourceDialectSpi.BatchWriteResult(
                        plan.rows().size(), plan.rows().size(), 0L, 0L, true, null);
            }

            List<DataSourceDialectSpi.BatchWritePlan> plansFor(String table) {
                List<DataSourceDialectSpi.BatchWritePlan> found = new ArrayList<>();
                for (DataSourceDialectSpi.BatchWritePlan plan : plans) {
                    if (table.equals(plan.targetTable())) {
                        found.add(plan);
                    }
                }
                return List.copyOf(found);
            }

            void clear() {
                plans.clear();
            }
        }
    }

    @TestConfiguration
    static class EventTestConfig {

        @Bean
        EventRecorder eventRecorder() {
            return new EventRecorder();
        }

        static class EventRecorder {

            private final List<DomainEvent> events = new CopyOnWriteArrayList<>();

            @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
            public void onDomainEvent(DomainEvent event) {
                events.add(event);
            }

            void clear() {
                events.clear();
            }
        }
    }

    // ------------------------------------------------------------------ databases

    private static void initializeMySqlDatabase() {
        try (Connection conn = DriverManager.getConnection(JDBC_URL, "sa", "");
             Statement st = conn.createStatement()) {
            for (String ddl : migrationStatements("/db/migration/V1_0_0__init_jx_acl_tables.sql")) {
                st.execute(ddl);
            }
            for (String ddl : migrationStatements("/db/migration/V3_4_0__init_stresstest_tables.sql")) {
                st.execute(ddl);
            }
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize stress engine MySQL test database", ex);
        }
    }

    private static List<String> migrationStatements(String resource) throws Exception {
        String script;
        try (var in = StressExecutionEngineTest.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("migration script missing: " + resource);
            }
            script = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        StringBuilder cleaned = new StringBuilder();
        for (String line : script.split("\\R")) {
            if (!line.trim().startsWith("--")) {
                cleaned.append(line).append('\n');
            }
        }
        return List.of(cleaned.toString().split(";")).stream()
                .map(String::trim)
                .filter(sql -> !sql.isEmpty())
                .toList();
    }

    private static void initializeClickHouseDatabase() {
        try (Connection conn = DriverManager.getConnection(CK_JDBC_URL, "sa", "");
             Statement st = conn.createStatement()) {
            st.execute("CREATE TABLE tag_ptl_fin_daily ("
                    + "PORT_ID VARCHAR(64), VALID_DATE DATE, NAV DECIMAL(30, 14), "
                    + "NET_ASSET DECIMAL(30, 4), _sign INT DEFAULT 1)");
            st.execute("CREATE TABLE tag_ptl_risk_daily ("
                    + "PORT_ID VARCHAR(64), VALID_DATE DATE, PTL_DURATION DECIMAL(30, 14), "
                    + "_sign INT DEFAULT 1)");
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize stress engine ClickHouse test database", ex);
        }
    }
}
