package com.jxrisk.app.features.stresstest;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxdatamid.plugin.dialect.clickhouse.ClickHouseCollapseWriter;
import com.jxdatamid.spi.dialect.DataSourceDialectSpi;
import com.jxrisk.app.features.stresstest.guard.StressTestDeleteGuard;
import com.jxrisk.app.platform.auth.JwtTokenProvider;
import com.jxrisk.app.platform.cache.CacheInvalidationService;
import com.jxrisk.ext.api.DomainEvent;
import com.jxrisk.ext.api.EntityDeleteGuardExt;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({StressConfigSliceTest.ClickHouseTestConfig.class,
        StressConfigSliceTest.EventTestConfig.class})
class StressConfigSliceTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String RANDOM = UUID.randomUUID().toString().replace("-", "");
    private static final String JDBC_URL =
            "jdbc:h2:mem:stresstest_" + RANDOM + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final String CK_JDBC_URL =
            "jdbc:h2:mem:stresstest_ck_" + RANDOM + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final String API_SECRET = "stresstest-inbound-test-secret";
    private static final List<String> PERMISSIONS = List.of(
            "stresstest:config:view", "stresstest:config:write", "md:portfolio:write");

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
        registry.add("jxdatamid.plugin-dir", () -> "./target/stresstest-test-empty-plugins");
    }

    @LocalServerPort
    private int port;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private StressTestDeleteGuard deleteGuard;

    @Autowired
    private CacheInvalidationService cacheInvalidationService;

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
        for (String table : List.of("st_scenario", "st_template", "st_liquidity_coeff",
                "st_factor_calc_preset", "st_task_run")) {
            execMySql("DELETE FROM " + table);
        }
        execCk("DELETE FROM dwd_ptl_info");
        execCk("INSERT INTO dwd_ptl_info (PORT_ID, PORT_NAME, PORT_TYPE, MANAGERS, RISK_LEVEL, "
                + "START_DATE, END_DATE, INIT_NET_ASSET, CONBENCHMARK_DOWN, CREATE_USER, CREATE_TIME, "
                + "UPDATE_USER, UPDATE_TIME, _sign) VALUES "
                + "('PORT_ST_001', '演示组合001', '单组合', '演示经理', 'R2', "
                + "'2026-01-01', NULL, 1000000.0000, 0.0000, 'padmin', '2026-12-30 09:00:00', "
                + "'padmin', '2026-12-30 09:00:00', 1)");
    }

    @Test
    void t3d_1_01_flywaySchemaAndConfigCrudPublishEventAfterCommit() throws Exception {
        Map<String, Object> scenario = new LinkedHashMap<>();
        scenario.put("scenarioCode", "ST_RATE_50");
        scenario.put("scenarioName", "利率+50bp");
        scenario.put("scenarioType", "利率");
        scenario.put("shockParams", Map.of("rateShiftBp", 50));
        scenario.put("status", "ACTIVE");
        HttpResponse<String> createdScenario = postJson("/api/v1/stresstest/config/scenarios", scenario);
        assertThat(createdScenario.statusCode()).as(createdScenario.body()).isEqualTo(200);
        JsonNode scenarioData = MAPPER.readTree(createdScenario.body()).get("data");
        long scenarioId = scenarioData.get("id").asLong();
        assertThat(scenarioId).isPositive();
        assertThat(scenarioData.get("scenarioType").asText()).isEqualTo("RATE");
        assertThat(scenarioData.get("shockParams").get("rateShiftBp").asInt()).isEqualTo(50);
        assertThat(scenarioData.get("createdBy").asText()).isEqualTo("alice");
        assertThat(queryLong("SELECT COUNT(*) FROM st_scenario WHERE id = " + scenarioId
                + " AND scenario_code = 'ST_RATE_50' AND deleted = 0 AND created_by = 'alice' "
                + "AND created_at IS NOT NULL AND updated_at IS NOT NULL")).isEqualTo(1L);

        List<DomainEvent> stressEvents = stressEvents();
        assertThat(stressEvents).hasSize(1);
        appearConfigEvent(stressEvents.get(0), "CREATE", "SCENARIO");
        assertThat(stressEvents.get(0).affectedTables()).contains("st_scenario");
        assertThat(cacheInvalidationService.history()).anyMatch(record ->
                DomainEvent.EVENT_STRESSTEST_CONFIG_CHANGED.equals(record.eventType())
                        && "L1".equals(record.level()));

        Map<String, Object> invalidType = new LinkedHashMap<>(scenario);
        invalidType.put("scenarioCode", "ST_BAD");
        invalidType.put("scenarioType", "未知类型");
        HttpResponse<String> invalidResp = postJson("/api/v1/stresstest/config/scenarios", invalidType);
        assertThat(invalidResp.statusCode()).as(invalidResp.body()).isEqualTo(400);
        assertThat(MAPPER.readTree(invalidResp.body()).get("code").asText()).isEqualTo("10001");

        Map<String, Object> scenarioUpdate = new LinkedHashMap<>();
        scenarioUpdate.put("scenarioName", "利率+50bp V2");
        HttpResponse<String> updatedScenario = putJson(
                "/api/v1/stresstest/config/scenarios/" + scenarioId, scenarioUpdate);
        assertThat(updatedScenario.statusCode()).as(updatedScenario.body()).isEqualTo(200);
        assertThat(MAPPER.readTree(updatedScenario.body()).get("data").get("scenarioName").asText())
                .isEqualTo("利率+50bp V2");
        assertThat(queryString("SELECT scenario_name FROM st_scenario WHERE id = " + scenarioId))
                .isEqualTo("利率+50bp V2");

        Map<String, Object> template = new LinkedHashMap<>();
        template.put("templateCode", "ST_TPL_1");
        template.put("templateName", "债券利率冲击模板");
        template.put("scenarioIds", List.of(scenarioId));
        template.put("outputIndicators", List.of("NET_VALUE_FALL_LIGHT", "FLOW_COMP_IND_LIGHT"));
        template.put("portIds", List.of("PORT_ST_001"));
        template.put("isDefault", true);
        HttpResponse<String> createdTemplate = postJson(
                "/api/v1/stresstest/config/templates", template);
        assertThat(createdTemplate.statusCode()).as(createdTemplate.body()).isEqualTo(200);
        JsonNode templateData = MAPPER.readTree(createdTemplate.body()).get("data");
        long templateId = templateData.get("id").asLong();
        assertThat(templateData.get("templateCode").asText()).isEqualTo("ST_TPL_1");
        assertThat(templateData.get("isDefault").asBoolean()).isTrue();
        assertThat(templateData.get("portIds").toString()).contains("PORT_ST_001");
        assertThat(queryLong("SELECT COUNT(*) FROM st_template WHERE id = " + templateId
                + " AND deleted = 0 AND is_default = 1")).isEqualTo(1L);

        Map<String, Object> templateUpdate = new LinkedHashMap<>();
        templateUpdate.put("templateName", "债券利率冲击模板V2");
        HttpResponse<String> updatedTemplate = putJson(
                "/api/v1/stresstest/config/templates/" + templateId, templateUpdate);
        assertThat(updatedTemplate.statusCode()).as(updatedTemplate.body()).isEqualTo(200);
        assertThat(MAPPER.readTree(updatedTemplate.body()).get("data").get("templateName").asText())
                .isEqualTo("债券利率冲击模板V2");

        Map<String, Object> coeff = new LinkedHashMap<>();
        coeff.put("assetClass", "债券");
        coeff.put("termBucket", "1Y以内");
        coeff.put("conversionCoeff", new BigDecimal("0.95"));
        coeff.put("redemptionShockRate", new BigDecimal("0.15"));
        coeff.put("effectiveDate", "2026-12-30");
        HttpResponse<String> createdCoeff = postJson(
                "/api/v1/stresstest/config/liquidity-coeffs", coeff);
        assertThat(createdCoeff.statusCode()).as(createdCoeff.body()).isEqualTo(200);
        JsonNode coeffData = MAPPER.readTree(createdCoeff.body()).get("data");
        long coeffId = coeffData.get("id").asLong();
        assertThat(coeffData.get("conversionCoeff").decimalValue())
                .isEqualByComparingTo(new BigDecimal("0.950000"));
        assertThat(queryString("SELECT conversion_coeff FROM st_liquidity_coeff WHERE id = " + coeffId))
                .isEqualTo("0.950000");
        assertThat(queryString("SELECT effective_date FROM st_liquidity_coeff WHERE id = " + coeffId))
                .isEqualTo("2026-12-30");

        Map<String, Object> coeffUpdate = new LinkedHashMap<>();
        coeffUpdate.put("conversionCoeff", new BigDecimal("0.90"));
        coeffUpdate.put("redemptionShockRate", new BigDecimal("0.20"));
        HttpResponse<String> updatedCoeff = putJson(
                "/api/v1/stresstest/config/liquidity-coeffs/" + coeffId, coeffUpdate);
        assertThat(updatedCoeff.statusCode()).as(updatedCoeff.body()).isEqualTo(200);
        assertThat(MAPPER.readTree(updatedCoeff.body()).get("data").get("conversionCoeff").decimalValue())
                .isEqualByComparingTo(new BigDecimal("0.900000"));
        assertThat(queryString("SELECT conversion_coeff FROM st_liquidity_coeff WHERE id = " + coeffId))
                .isEqualTo("0.900000");

        Map<String, Object> preset = new LinkedHashMap<>();
        preset.put("presetCode", "FP_RATE_50");
        preset.put("presetName", "利率敏感度50bp");
        preset.put("params", Map.of("factor", "RATE", "shockBp", 50));
        HttpResponse<String> createdPreset = postJson(
                "/api/v1/stresstest/config/factor-presets", preset);
        assertThat(createdPreset.statusCode()).as(createdPreset.body()).isEqualTo(200);
        long presetId = MAPPER.readTree(createdPreset.body()).get("data").get("id").asLong();
        HttpResponse<String> listedPresets = get("/api/v1/stresstest/config/factor-presets");
        assertThat(listedPresets.statusCode()).as(listedPresets.body()).isEqualTo(200);
        assertThat(MAPPER.readTree(listedPresets.body()).get("data").size()).isEqualTo(1);

        HttpResponse<String> deletedPreset = delete(
                "/api/v1/stresstest/config/factor-presets/" + presetId);
        assertThat(deletedPreset.statusCode()).as(deletedPreset.body()).isEqualTo(200);
        assertThat(queryLong("SELECT deleted FROM st_factor_calc_preset WHERE id = " + presetId))
                .isEqualTo(1L);

        assertThat(delete("/api/v1/stresstest/config/templates/" + templateId).statusCode()).isEqualTo(200);
        assertThat(delete("/api/v1/stresstest/config/scenarios/" + scenarioId).statusCode()).isEqualTo(200);
        assertThat(delete("/api/v1/stresstest/config/liquidity-coeffs/" + coeffId).statusCode()).isEqualTo(200);
        assertThat(queryLong("SELECT deleted FROM st_template WHERE id = " + templateId)).isEqualTo(1L);
        assertThat(queryLong("SELECT deleted FROM st_scenario WHERE id = " + scenarioId)).isEqualTo(1L);
        assertThat(queryLong("SELECT deleted FROM st_liquidity_coeff WHERE id = " + coeffId)).isEqualTo(1L);

        assertThat(get("/api/v1/stresstest/config/scenarios").body()).contains("\"data\":[]");
        assertThat(get("/api/v1/stresstest/config/templates").body()).contains("\"data\":[]");
        assertThat(get("/api/v1/stresstest/config/liquidity-coeffs").body()).contains("\"data\":[]");
        assertThat(get("/api/v1/stresstest/config/factor-presets").body()).contains("\"data\":[]");

        List<DomainEvent> events = stressEvents();
        assertThat(events).allMatch(event ->
                DomainEvent.EVENT_STRESSTEST_CONFIG_CHANGED.equals(event.eventType())
                        && Boolean.TRUE.equals(event.payload().get("invalidateL1")));
        assertThat(events.stream().map(event -> String.valueOf(event.payload().get("operation"))))
                .contains("CREATE", "UPDATE", "DELETE");
        assertThat(events).hasSize(11);
    }

    @Test
    void t3d_1_02_deleteGuardBlocksPortfolioReferencedByTemplateAndReturns40961001() throws Exception {
        Map<String, Object> template = new LinkedHashMap<>();
        template.put("templateCode", "ST_TPL_GUARD");
        template.put("templateName", "守卫模板");
        template.put("scenarioIds", List.of(1));
        template.put("outputIndicators", List.of("NET_VALUE_FALL_LIGHT"));
        template.put("portIds", List.of("PORT_ST_001"));
        HttpResponse<String> createdTemplate = postJson(
                "/api/v1/stresstest/config/templates", template);
        assertThat(createdTemplate.statusCode()).as(createdTemplate.body()).isEqualTo(200);
        long templateId = MAPPER.readTree(createdTemplate.body()).get("data").get("id").asLong();

        EntityDeleteGuardExt.GuardDecision byTemplate = deleteGuard.beforeDelete(
                new EntityDeleteGuardExt.DeleteContext("PORTFOLIO", "PORT_ST_001", "alice", "default"));
        assertThat(byTemplate.allowed()).isFalse();
        assertThat(byTemplate.reason()).contains("压测模板");

        HttpResponse<String> blocked = delete("/api/v1/md/portfolios/PORT_ST_001?bizDate=2026-12-30");
        assertThat(blocked.statusCode()).as(blocked.body()).isEqualTo(409);
        JsonNode blockedBody = MAPPER.readTree(blocked.body());
        assertThat(blockedBody.get("code").asText()).isEqualTo("61001");

        HttpResponse<String> requestedDelete = get("/api/v1/stresstest/config/templates");
        assertThat(requestedDelete.statusCode()).isEqualTo(200);
        assertThat(delete("/api/v1/stresstest/config/templates/" + templateId).statusCode()).isEqualTo(200);

        execMySql("INSERT INTO st_task_run (task_id, template_snapshot_json, scenario_snapshot_json, "
                + "biz_date, port_ids_json, engine_type, status, progress, created_by, created_at, "
                + "updated_by, updated_at, deleted) VALUES ('TASK_ST_001', '{}', '{}', "
                + "'2026-12-30', '[\"PORT_ST_001\"]', 'local-deterministic', 'QUEUED', 0, "
                + "'alice', '2026-12-30 09:00:00', 'alice', '2026-12-30 09:00:00', 0)");
        EntityDeleteGuardExt.GuardDecision byTask = deleteGuard.beforeDelete(
                new EntityDeleteGuardExt.DeleteContext("PORTFOLIO", "PORT_ST_001", "alice", "default"));
        assertThat(byTask.allowed()).isFalse();
        assertThat(byTask.reason()).contains("压测任务");

        EntityDeleteGuardExt.GuardDecision unreferenced = deleteGuard.beforeDelete(
                new EntityDeleteGuardExt.DeleteContext("PORTFOLIO", "PORT_ST_999", "alice", "default"));
        assertThat(unreferenced.allowed()).isTrue();

        execMySql("UPDATE st_task_run SET deleted = 1 WHERE task_id = 'TASK_ST_001'");
        HttpResponse<String> allowedDelete = delete("/api/v1/md/portfolios/PORT_ST_001?bizDate=2026-12-30");
        assertThat(allowedDelete.statusCode()).as(allowedDelete.body()).isEqualTo(200);
    }

    // ------------------------------------------------------------------ helpers

    private List<DomainEvent> stressEvents() {
        return eventRecorder.events.stream()
                .filter(event -> DomainEvent.EVENT_STRESSTEST_CONFIG_CHANGED.equals(event.eventType()))
                .toList();
    }

    private static void appearConfigEvent(DomainEvent event, String operation, String resource) {
        assertThat(event.eventType()).isEqualTo(DomainEvent.EVENT_STRESSTEST_CONFIG_CHANGED);
        assertThat(String.valueOf(event.payload().get("operation"))).isEqualTo(operation);
        assertThat(String.valueOf(event.payload().get("resource"))).isEqualTo(resource);
        assertThat(event.state()).isEqualTo(DomainEvent.STATE_SUCCEEDED);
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

    private HttpResponse<String> putJson(String path, Object body) throws Exception {
        String json = MAPPER.writeValueAsString(body == null ? Map.of() : body);
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(10))
                .PUT(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + token)
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> delete(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(10))
                .DELETE()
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
        ClickHouseCollapseWriter clickHouseCollapseWriter() {
            return new ClickHouseCollapseWriter(null, null) {
                @Override
                public DataSourceDialectSpi.BatchWriteResult write(DataSourceDialectSpi.BatchWritePlan plan) {
                    return new DataSourceDialectSpi.BatchWriteResult(0L, 0L, 0L, 0L, true, null);
                }
            };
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
            st.execute("CREATE TABLE li_portfolio_indicator (PORTFOLIO_ID VARCHAR(64))");
            st.execute("CREATE TABLE li_individ_asset_del (PRT_BAG_ID VARCHAR(64), FINPROD_ID VARCHAR(64))");
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize stress-test MySQL test database", ex);
        }
    }

    private static List<String> migrationStatements(String resource) throws Exception {
        String script;
        try (var in = StressConfigSliceTest.class.getResourceAsStream(resource)) {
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
            st.execute("CREATE TABLE dwd_ptl_info ("
                    + "PORT_ID VARCHAR(64), PORT_NAME VARCHAR(200), PORT_RE VARCHAR(100), "
                    + "CCY VARCHAR(16), INVEST_TYPE VARCHAR(32), PORT_TYPE VARCHAR(32), "
                    + "MANAGERS VARCHAR(200), RISK_LEVEL VARCHAR(16), VDATE DATE, MDATE DATE, "
                    + "START_DATE DATE, END_DATE DATE, AGENCY VARCHAR(200), SALEAREA VARCHAR(200), "
                    + "ASSIST_MANAGERS VARCHAR(200), INIT_NET_ASSET DECIMAL(30,4), "
                    + "CON_BENCHMARK VARCHAR(64), CON_BENCHMARK_UP VARCHAR(64), "
                    + "CON_BENCHMARK_DOWN VARCHAR(64), CONBENCHMARK_DOWN DECIMAL(30,4), "
                    + "PORT_SERIES VARCHAR(64), PARENT_PORT_ID VARCHAR(64), CALEDAR_TYPE VARCHAR(32), "
                    + "SPV_IN_RATEGY VARCHAR(64), BRAND_TYPE VARCHAR(64), PRODUCT_TYPE VARCHAR(64), "
                    + "PRODUCT_DETAIL_TYPE VARCHAR(64), PRODUCT_FORM VARCHAR(64), "
                    + "EVALUATE_PROVIDING_FREQUENCY VARCHAR(64), CASH_MANAGEMENT VARCHAR(32), "
                    + "WAREHOUSE_CONSTRUCTION VARCHAR(32), SINGLE_INVESTMENT VARCHAR(32), "
                    + "CREATE_USER VARCHAR(64), CREATE_TIME TIMESTAMP, UPDATE_USER VARCHAR(64), "
                    + "UPDATE_TIME TIMESTAMP, _sign INT DEFAULT 1)");
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize stress-test ClickHouse test database", ex);
        }
    }
}
