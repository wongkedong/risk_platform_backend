package com.jxrisk.app.features.performance;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxdatamid.plugin.dialect.clickhouse.ClickHouseCollapseWriter;
import com.jxdatamid.spi.dialect.DataSourceDialectSpi;
import com.jxrisk.app.features.performance.guard.PerformanceDeleteGuard;
import com.jxrisk.app.platform.auth.JwtTokenProvider;
import com.jxrisk.app.platform.cache.CacheInvalidationService;
import com.jxrisk.ext.api.DomainEvent;
import com.jxrisk.ext.api.EntityDeleteGuardExt;
import com.jxrisk.ext.api.masterdata.MasterDataReadContract;
import com.jxrisk.ext.api.masterdata.PortfolioSummary;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({PerformanceScaleAndGroupTest.ClickHouseTestConfig.class,
        PerformanceScaleAndGroupTest.EventTestConfig.class})
class PerformanceScaleAndGroupTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String RANDOM = UUID.randomUUID().toString().replace("-", "");
    private static final String JDBC_URL =
            "jdbc:h2:mem:performance_" + RANDOM + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final String CK_JDBC_URL =
            "jdbc:h2:mem:performance_ck_" + RANDOM + ";MODE=MySQL;NON_KEYWORDS=RANK;DB_CLOSE_DELAY=-1";
    private static final String API_SECRET = "performance-inbound-test-secret";
    private static final List<String> PERMISSIONS = List.of(
            "performance:scale:view", "performance:scale:write");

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
        registry.add("jxdatamid.plugin-dir", () -> "./target/performance-test-empty-plugins");
    }

    @LocalServerPort
    private int port;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private PerformanceDeleteGuard deleteGuard;

    @Autowired
    private CacheInvalidationService cacheInvalidationService;

    @Autowired
    private EventTestConfig.EventRecorder eventRecorder;

    @MockitoBean
    private MasterDataReadContract masterDataReadContract;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3)).build();

    private String token;

    @BeforeEach
    void setUp() throws Exception {
        token = jwtTokenProvider.generateAccessToken("alice", "ORG-ROOT", "N", PERMISSIONS);
        eventRecorder.clear();
        cacheInvalidationService.clearHistory();
        for (String table : List.of("user_scale_config", "ptl_panel_info", "tm_chart_panel_collect")) {
            execMySql("DELETE FROM " + table);
        }
        for (String table : List.of("tag_ptl_group", "tag_ptl_group_fund", "tag_ptl_performance_rank")) {
            execCk("DELETE FROM " + table);
        }
        seedCompetitionData();
        when(masterDataReadContract.findPortfoliosByIds(anyCollection(), any(LocalDate.class)))
                .thenAnswer(invocation -> {
                    Collection<?> ids = invocation.getArgument(0);
                    List<PortfolioSummary> summaries = new ArrayList<>();
                    for (Object rawId : ids) {
                        String id = String.valueOf(rawId);
                        summaries.add(new PortfolioSummary(
                                id, "契约组合-" + id, "单组合", "演示经理", "R2",
                                List.of("演示机构"), List.of("总行"), List.of("演示助理"),
                                LocalDate.of(2026, 1, 1), null, LocalDate.of(2026, 12, 30)));
                    }
                    return summaries;
                });
    }

    @Test
    void t3c_1_01_scaleConfigCrudPersistsAndPublishesAfterCommit() throws Exception {
        Map<String, Object> create = new LinkedHashMap<>();
        create.put("userId", "alice");
        create.put("configName", "企业规模分档");
        create.put("intervalType", "左开右闭");
        create.put("thresholds", List.of("100", "500"));
        create.put("bucketingResult", List.of("≤100", "100-500", ">500"));
        create.put("createDept", "风险部");
        HttpResponse<String> created = postJson("/api/v1/performance/scale-configs", create, token);
        assertThat(created.statusCode()).as(created.body()).isEqualTo(200);
        JsonNode createdData = MAPPER.readTree(created.body()).get("data");
        long id = createdData.get("id").asLong();
        assertThat(id).isPositive();
        assertThat(createdData.get("thresholds").size()).isEqualTo(2);
        assertThat(createdData.get("bucketingResult").size()).isEqualTo(3);
        assertThat(createdData.get("createUser").asText()).isEqualTo("alice");

        assertThat(queryLong("SELECT COUNT(*) FROM user_scale_config WHERE USER_ID = 'alice'")).isEqualTo(1L);
        assertThat(queryString("SELECT THRESHOLDS FROM user_scale_config WHERE ID = " + id))
                .isEqualTo("[\"100\",\"500\"]");
        assertThat(queryString("SELECT BUCKETING_RESULT FROM user_scale_config WHERE ID = " + id))
                .contains("≤100");
        assertThat(queryString("SELECT CREATE_USER FROM user_scale_config WHERE ID = " + id))
                .isEqualTo("alice");
        assertThat(queryLong("SELECT COUNT(*) FROM user_scale_config WHERE ID = " + id
                + " AND CREATE_TIME IS NOT NULL AND UPDATE_TIME IS NOT NULL AND UPDATE_USER = 'alice'"))
                .isEqualTo(1L);

        assertThat(eventRecorder.events).hasSize(1);
        DomainEvent createEvent = eventRecorder.events.get(0);
        assertThat(createEvent.eventType()).isEqualTo(DomainEvent.EVENT_PERFORMANCE_CONFIG_CHANGED);
        assertThat(String.valueOf(createEvent.payload().get("operation"))).isEqualTo("CREATE");
        assertThat(createEvent.affectedTables()).contains("user_scale_config");
        assertThat(cacheInvalidationService.history()).anyMatch(record ->
                DomainEvent.EVENT_PERFORMANCE_CONFIG_CHANGED.equals(record.eventType())
                        && "L1".equals(record.level())
                        && record.affectedTables().contains("user_scale_config"));

        Map<String, Object> update = new LinkedHashMap<>();
        update.put("configName", "企业规模分档V2");
        update.put("thresholds", List.of("200", "800"));
        update.put("bucketingResult", List.of("≤200", "200-800", ">800"));
        HttpResponse<String> updated = putJson("/api/v1/performance/scale-configs/" + id, update, token);
        assertThat(updated.statusCode()).as(updated.body()).isEqualTo(200);
        JsonNode updatedData = MAPPER.readTree(updated.body()).get("data");
        assertThat(updatedData.get("configName").asText()).isEqualTo("企业规模分档V2");
        assertThat(queryString("SELECT THRESHOLDS FROM user_scale_config WHERE ID = " + id))
                .isEqualTo("[\"200\",\"800\"]");
        assertThat(eventRecorder.events).hasSize(2);
        assertThat(String.valueOf(eventRecorder.events.get(1).payload().get("operation")))
                .isEqualTo("UPDATE");

        HttpResponse<String> deleted = delete("/api/v1/performance/scale-configs/" + id, token);
        assertThat(deleted.statusCode()).as(deleted.body()).isEqualTo(200);
        assertThat(MAPPER.readTree(deleted.body()).get("data").get("deleted").asBoolean()).isTrue();
        assertThat(queryLong("SELECT COUNT(*) FROM user_scale_config WHERE ID = " + id)).isZero();
        assertThat(eventRecorder.events).hasSize(3);
        assertThat(String.valueOf(eventRecorder.events.get(2).payload().get("operation")))
                .isEqualTo("DELETE");

        HttpResponse<String> listed = get("/api/v1/performance/scale-configs?userId=alice", token);
        assertThat(listed.statusCode()).as(listed.body()).isEqualTo(200);
        assertThat(MAPPER.readTree(listed.body()).get("data").size()).isZero();
    }

    @Test
    void t3c_1_02_overlappingOrInvalidScaleConfigRejectedWith10001() throws Exception {
        Map<String, Object> duplicate = new LinkedHashMap<>();
        duplicate.put("userId", "alice");
        duplicate.put("configName", "重叠分档");
        duplicate.put("thresholds", List.of("100", "100"));
        duplicate.put("bucketingResult", List.of("≤100", "100", ">100"));
        HttpResponse<String> response = postJson("/api/v1/performance/scale-configs", duplicate, token);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(400);
        assertThat(MAPPER.readTree(response.body()).get("code").asText()).isEqualTo("10001");

        Map<String, Object> descending = new LinkedHashMap<>(duplicate);
        descending.put("thresholds", List.of("200", "100"));
        descending.put("bucketingResult", List.of("≤200", "200-100", ">100"));
        HttpResponse<String> descendingResp =
                postJson("/api/v1/performance/scale-configs", descending, token);
        assertThat(descendingResp.statusCode()).as(descendingResp.body()).isEqualTo(400);
        assertThat(MAPPER.readTree(descendingResp.body()).get("code").asText()).isEqualTo("10001");

        Map<String, Object> wrongBuckets = new LinkedHashMap<>(duplicate);
        wrongBuckets.put("thresholds", List.of("100"));
        wrongBuckets.put("bucketingResult", List.of("≤100"));
        HttpResponse<String> wrongBucketsResp =
                postJson("/api/v1/performance/scale-configs", wrongBuckets, token);
        assertThat(wrongBucketsResp.statusCode()).as(wrongBucketsResp.body()).isEqualTo(400);
        assertThat(MAPPER.readTree(wrongBucketsResp.body()).get("code").asText()).isEqualTo("10001");

        Map<String, Object> missingThresholds = new LinkedHashMap<>();
        missingThresholds.put("userId", "alice");
        missingThresholds.put("bucketingResult", List.of("≤100", ">100"));
        HttpResponse<String> missingResp =
                postJson("/api/v1/performance/scale-configs", missingThresholds, token);
        assertThat(missingResp.statusCode()).as(missingResp.body()).isEqualTo(400);
        assertThat(MAPPER.readTree(missingResp.body()).get("code").asText()).isEqualTo("10001");

        assertThat(queryLong("SELECT COUNT(*) FROM user_scale_config")).isZero();
        assertThat(eventRecorder.events).isEmpty();
    }

    @Test
    void t3c_1_03_competitionGroupsFundsAndRanksUseExplicitProjectionAndEnrichNames() throws Exception {
        HttpResponse<String> groups = get(
                "/api/v1/performance/competition-groups?page=1&pageSize=10", token);
        assertThat(groups.statusCode()).as(groups.body()).isEqualTo(200);
        JsonNode groupData = MAPPER.readTree(groups.body()).get("data");
        assertThat(groupData.get("total").asLong()).isEqualTo(1L);
        JsonNode groupItem = groupData.get("items").get(0);
        assertThat(groupItem.get("groupId").asText()).isEqualTo("GRP_001");
        assertThat(groupItem.get("groupName").asText()).isEqualTo("同业一组");
        assertThat(groupItem.get("sharpeMedian1M").isNumber()).isTrue();
        assertThat(groupItem.get("sharpeMedian1M").decimalValue())
                .isEqualByComparingTo(new BigDecimal("1.25"));
        assertThat(groupItem.get("calmarMedian1M").decimalValue())
                .isEqualByComparingTo(new BigDecimal("0.80"));

        HttpResponse<String> funds = get(
                "/api/v1/performance/competition-groups/GRP_001/funds?validDate=2026-12-30", token);
        assertThat(funds.statusCode()).as(funds.body()).isEqualTo(200);
        JsonNode fundData = MAPPER.readTree(funds.body()).get("data");
        assertThat(fundData.size()).isEqualTo(1);
        JsonNode fundItem = fundData.get(0);
        assertThat(fundItem.get("secId").asText()).isEqualTo("DEMO_PTL_001");
        assertThat(fundItem.get("sharp1M").decimalValue())
                .isEqualByComparingTo(new BigDecimal("0.95"));
        assertThat(fundItem.get("karma1M").decimalValue())
                .isEqualByComparingTo(new BigDecimal("1.10"));
        assertThat(fundItem.get("secName").asText()).isEqualTo("契约组合-DEMO_PTL_001");
        assertThat(fundItem.get("portfolioName").asText()).isEqualTo("契约组合-DEMO_PTL_001");
        assertThat(fundItem.get("managerName").asText()).isEqualTo("演示经理");

        HttpResponse<String> ranks = get(
                "/api/v1/performance/competition-groups/ranks"
                        + "?portId=DEMO_PTL_001&startDate=2026-01-01&endDate=2026-12-31", token);
        assertThat(ranks.statusCode()).as(ranks.body()).isEqualTo(200);
        JsonNode rankData = MAPPER.readTree(ranks.body()).get("data");
        assertThat(rankData.get("total").asLong()).isEqualTo(1L);
        JsonNode rankItem = rankData.get("items").get(0);
        assertThat(rankItem.get("portId").asText()).isEqualTo("DEMO_PTL_001");
        assertThat(rankItem.get("rankScore").decimalValue())
                .isEqualByComparingTo(new BigDecimal("88.5000"));
        assertThat(rankItem.get("portName").asText()).isEqualTo("契约组合-DEMO_PTL_001");
        assertThat(rankItem.get("portfolioName").asText()).isEqualTo("契约组合-DEMO_PTL_001");
        assertThat(rankItem.get("startDate").asText()).startsWith("2026-12-01");

        String repositorySource = Files.readString(
                Path.of("src/main/java/com/jxrisk/app/features/performance/group/CompetitionGroupRepository.java"),
                StandardCharsets.UTF_8);
        assertThat(repositorySource).doesNotContain("SELECT *");
        assertThat(repositorySource).doesNotContain("SELECT  *");
        assertThat(repositorySource).doesNotContain("INSERT INTO ");
        assertThat(repositorySource).doesNotContain("DELETE FROM ");
        assertThat(repositorySource).contains("SHARPE_MEDIAN_1M", "CALMAR_MEDIAN_1M",
                "SHARP_1M", "KARMA_1M");
    }

    @Test
    void t3c_1_04_deleteGuardDeniesReferencedPortfolio() throws Exception {
        execMySql("INSERT INTO ptl_panel_info (PANEL_ID, PANEL_NAME, CONTENT, RELATE_ID) "
                + "VALUES ('PANEL_P1', '演示面板', '<div data-port=\"DEMO_PTL_001\"></div>', NULL)");
        execMySql("INSERT INTO tm_chart_panel_collect (ID, PANEL_ID, TM_FIELD1) "
                + "VALUES ('COL_1', 'PANEL_OTHER', 'DEMO_PTL_002')");

        EntityDeleteGuardExt.GuardDecision deniedByPanel = deleteGuard.beforeDelete(
                new EntityDeleteGuardExt.DeleteContext("PORTFOLIO", "DEMO_PTL_001", "alice", "default"));
        assertThat(deniedByPanel.allowed()).isFalse();
        assertThat(deniedByPanel.reason()).contains("报告面板");

        EntityDeleteGuardExt.GuardDecision deniedByCollect = deleteGuard.beforeDelete(
                new EntityDeleteGuardExt.DeleteContext("PORTFOLIO", "DEMO_PTL_002", "alice", "default"));
        assertThat(deniedByCollect.allowed()).isFalse();
        assertThat(deniedByCollect.reason()).contains("面板收藏");

        EntityDeleteGuardExt.GuardDecision allowed = deleteGuard.beforeDelete(
                new EntityDeleteGuardExt.DeleteContext("PORTFOLIO", "DEMO_PTL_999", "alice", "default"));
        assertThat(allowed.allowed()).isTrue();

        EntityDeleteGuardExt.GuardDecision assetAllowed = deleteGuard.beforeDelete(
                new EntityDeleteGuardExt.DeleteContext("ASSET", "DEMO_PTL_001", "alice", "default"));
        assertThat(assetAllowed.allowed()).isTrue();
    }

    // ------------------------------------------------------------------ helpers

    private static void seedCompetitionData() throws Exception {
        execCk("INSERT INTO tag_ptl_group (GROUP_ID, GROUP_NAME, VALID_DATE, RETURN_1M, "
                + "SHARPE_MEDIAN_1M, CALMAR_MEDIAN_1M, CREATE_USER, CREATE_DEPT, CREATE_TIME, "
                + "UPDATE_USER, UPDATE_TIME, INPUT_TYPE, _sign) VALUES "
                + "('GRP_001', '同业一组', '2026-12-30', 0.0125, 1.25, 0.80, "
                + "'padmin', 'DEPT', '2026-12-30 09:00:00', 'padmin', '2026-12-30 09:00:00', 'AUTO', 1)");
        execCk("INSERT INTO tag_ptl_group_fund (SEC_ID, SEC_NAME, GROUP_ID, GROUP_NAME, VALID_DATE, "
                + "RETURN_1M, SHARP_1M, KARMA_1M, CREATE_USER, CREATE_DEPT, CREATE_TIME, "
                + "UPDATE_USER, UPDATE_TIME, INPUT_TYPE, _sign) VALUES "
                + "('DEMO_PTL_001', '演示稳健组合', 'GRP_001', '同业一组', '2026-12-30', "
                + "0.0100, 0.95, 1.10, 'padmin', 'DEPT', '2026-12-30 09:00:00', "
                + "'padmin', '2026-12-30 09:00:00', 'AUTO', 1)");
        execCk("INSERT INTO tag_ptl_performance_rank (PORT_ID, PORT_NAME, START_DATE, END_DATE, "
                + "RANK, RANK_SCORE, STATIC_RANK, _sign) VALUES "
                + "('DEMO_PTL_001', '演示稳健组合', '2026-12-01 00:00:00', '2026-12-30 00:00:00', "
                + "1, 88.5000, 2, 1)");
    }

    private HttpResponse<String> postJson(String path, Object body, String bearer) throws Exception {
        String json = MAPPER.writeValueAsString(body == null ? Map.of() : body);
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Content-Type", "application/json");
        headers.put("Authorization", "Bearer " + bearer);
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(10))
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .header("Content-Type", headers.get("Content-Type"))
                .header("Authorization", headers.get("Authorization"))
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> putJson(String path, Object body, String bearer) throws Exception {
        String json = MAPPER.writeValueAsString(body == null ? Map.of() : body);
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(10))
                .PUT(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + bearer)
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> delete(String path, String bearer) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(10))
                .DELETE()
                .header("Authorization", "Bearer " + bearer)
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> get(String path, String bearer) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(10))
                .GET()
                .header("Authorization", "Bearer " + bearer)
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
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
                    return new DataSourceDialectSpi.BatchWriteResult(
                            0L, 0L, 0L, 0L, true, null);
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
            for (String ddl : migrationStatements()) {
                st.execute(ddl);
            }
            st.execute("CREATE TABLE user_scale_config ("
                    + "ID BIGINT AUTO_INCREMENT PRIMARY KEY, "
                    + "USER_ID VARCHAR(32) NOT NULL DEFAULT 'default', "
                    + "CONFIG_NAME VARCHAR(50), "
                    + "INTERVAL_TYPE VARCHAR(16) NOT NULL DEFAULT '左开右闭', "
                    + "THRESHOLDS TEXT NOT NULL, "
                    + "BUCKETING_RESULT TEXT NOT NULL, "
                    + "CREATE_USER VARCHAR(20) NOT NULL, "
                    + "CREATE_DEPT VARCHAR(32), "
                    + "CREATE_TIME TIMESTAMP NOT NULL, "
                    + "UPDATE_USER VARCHAR(20) NOT NULL, "
                    + "UPDATE_TIME TIMESTAMP NOT NULL)");
            st.execute("CREATE TABLE ptl_panel_info ("
                    + "PANEL_ID VARCHAR(32) PRIMARY KEY, PANEL_NAME VARCHAR(100), "
                    + "CONTENT TEXT, RELATE_ID VARCHAR(32))");
            st.execute("CREATE TABLE tm_chart_panel_collect ("
                    + "ID VARCHAR(32) PRIMARY KEY, PANEL_ID VARCHAR(32), "
                    + "TM_FIELD1 VARCHAR(32), TM_FIELD2 VARCHAR(64), TM_FIELD3 VARCHAR(128))");
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize performance MySQL test database", ex);
        }
    }

    private static List<String> migrationStatements() throws Exception {
        String script;
        try (var in = PerformanceScaleAndGroupTest.class.getResourceAsStream(
                "/db/migration/V1_0_0__init_jx_acl_tables.sql")) {
            if (in == null) {
                throw new IllegalStateException("migration script missing");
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
            st.execute("CREATE TABLE tag_ptl_group ("
                    + "GROUP_ID VARCHAR(64), GROUP_NAME VARCHAR(200), VALID_DATE DATE, "
                    + "RETURN_1M DECIMAL(30,14), RETURN_3M DECIMAL(30,14), RETURN_6M DECIMAL(30,14), "
                    + "RETURN_12M DECIMAL(30,14), RETURN_1Y DECIMAL(30,14), RETURN_S DECIMAL(30,14), "
                    + "STD_1M DECIMAL(30,14), STD_3M DECIMAL(30,14), STD_6M DECIMAL(30,14), "
                    + "STD_12M DECIMAL(30,14), STD_1Y DECIMAL(30,14), STD_S DECIMAL(30,14), "
                    + "SEMIVAR_1M DECIMAL(30,14), SEMIVAR_3M DECIMAL(30,14), SEMIVAR_6M DECIMAL(30,14), "
                    + "SEMIVAR_12M DECIMAL(30,14), SEMIVAR_1Y DECIMAL(30,14), SEMIVAR_S DECIMAL(30,14), "
                    + "MAXDD_1M DECIMAL(30,14), MAXDD_3M DECIMAL(30,14), MAXDD_6M DECIMAL(30,14), "
                    + "MAXDD_12M DECIMAL(30,14), MAXDD_1Y DECIMAL(30,14), MAXDD_S DECIMAL(30,14), "
                    + "CREATE_USER VARCHAR(64), CREATE_DEPT VARCHAR(64), CREATE_TIME TIMESTAMP, "
                    + "UPDATE_USER VARCHAR(64), UPDATE_TIME TIMESTAMP, INPUT_TYPE VARCHAR(32), "
                    + "RETURN_MEDIAN_PERIOD DECIMAL(30,14), RETURN_MEDIAN_1M DECIMAL(30,14), "
                    + "RETURN_MEDIAN_3M DECIMAL(30,14), RETURN_MEDIAN_6M DECIMAL(30,14), "
                    + "RETURN_MEDIAN_1Y DECIMAL(30,14), RETURN_MEDIAN_3Y DECIMAL(30,14), "
                    + "STD_MEDIAN_PERIOD DECIMAL(30,14), STD_MEDIAN_1M DECIMAL(30,14), "
                    + "STD_MEDIAN_3M DECIMAL(30,14), STD_MEDIAN_6M DECIMAL(30,14), "
                    + "STD_MEDIAN_1Y DECIMAL(30,14), STD_MEDIAN_3Y DECIMAL(30,14), "
                    + "MDD_MEDIAN_PERIOD DECIMAL(30,14), MDD_MEDIAN_1M DECIMAL(30,14), "
                    + "MDD_MEDIAN_3M DECIMAL(30,14), MDD_MEDIAN_6M DECIMAL(30,14), "
                    + "MDD_MEDIAN_1Y DECIMAL(30,14), MDD_MEDIAN_3Y DECIMAL(30,14), "
                    + "SHARPE_MEDIAN_1M DECIMAL(30,14), SHARPE_MEDIAN_3M DECIMAL(30,14), "
                    + "SHARPE_MEDIAN_6M DECIMAL(30,14), SHARPE_MEDIAN_1Y DECIMAL(30,14), "
                    + "CALMAR_MEDIAN_1M DECIMAL(30,14), CALMAR_MEDIAN_3M DECIMAL(30,14), "
                    + "CALMAR_MEDIAN_6M DECIMAL(30,14), CALMAR_MEDIAN_1Y DECIMAL(30,14), "
                    + "_sign INT DEFAULT 1)");
            st.execute("CREATE TABLE tag_ptl_group_fund ("
                    + "SEC_ID VARCHAR(64), SEC_NAME VARCHAR(200), GROUP_ID VARCHAR(64), "
                    + "GROUP_NAME VARCHAR(200), VALID_DATE DATE, "
                    + "RETURN_1M DECIMAL(30,14), RETURN_3M DECIMAL(30,14), RETURN_6M DECIMAL(30,14), "
                    + "RETURN_12M DECIMAL(30,14), RETURN_1Y DECIMAL(30,14), RETURN_S DECIMAL(30,14), "
                    + "STD_1M DECIMAL(30,14), STD_3M DECIMAL(30,14), STD_6M DECIMAL(30,14), "
                    + "STD_12M DECIMAL(30,14), STD_1Y DECIMAL(30,14), STD_S DECIMAL(30,14), "
                    + "SEMIVAR_1M DECIMAL(30,14), SEMIVAR_3M DECIMAL(30,14), SEMIVAR_6M DECIMAL(30,14), "
                    + "SEMIVAR_12M DECIMAL(30,14), SEMIVAR_1Y DECIMAL(30,14), SEMIVAR_S DECIMAL(30,14), "
                    + "MAXDD_1M DECIMAL(30,14), MAXDD_3M DECIMAL(30,14), MAXDD_6M DECIMAL(30,14), "
                    + "MAXDD_12M DECIMAL(30,14), MAXDD_1Y DECIMAL(30,14), MAXDD_S DECIMAL(30,14), "
                    + "CREATE_USER VARCHAR(64), CREATE_DEPT VARCHAR(64), CREATE_TIME TIMESTAMP, "
                    + "UPDATE_USER VARCHAR(64), UPDATE_TIME TIMESTAMP, INPUT_TYPE VARCHAR(32), "
                    + "DAY_YIELD DECIMAL(30,14), RETURN_2Y DECIMAL(30,14), "
                    + "SHARP_1M DECIMAL(30,14), SHARP_3M DECIMAL(30,14), SHARP_6M DECIMAL(30,14), "
                    + "SHARP_12M DECIMAL(30,14), SHARP_1Y DECIMAL(30,14), SHARP_S DECIMAL(30,14), "
                    + "KARMA_1M DECIMAL(30,14), KARMA_3M DECIMAL(30,14), KARMA_6M DECIMAL(30,14), "
                    + "KARMA_12M DECIMAL(30,14), KARMA_1Y DECIMAL(30,14), KARMA_S DECIMAL(30,14), "
                    + "_sign INT DEFAULT 1)");
            st.execute("CREATE TABLE tag_ptl_performance_rank ("
                    + "PORT_ID VARCHAR(64), PORT_NAME VARCHAR(200), START_DATE TIMESTAMP, "
                    + "END_DATE TIMESTAMP, RANK INT, RANK_SCORE DECIMAL(30,14), "
                    + "NAV_S_RATE_RETURN_RATE DECIMAL(30,14), DURATION_RETURN_RATE DECIMAL(30,14), "
                    + "CREDIT_RETURN_RATE DECIMAL(30,14), SPEC_RETURN_RATE DECIMAL(30,14), "
                    + "TRADE_ERROR_RATE DECIMAL(30,14), LEVER_EFFECT_RATE DECIMAL(30,14), "
                    + "STATIC_SCORE DECIMAL(30,4), STATIC_RANK INT, "
                    + "DURATION_SCORE DECIMAL(30,4), DURATION_RANK INT, "
                    + "CREDIT_SCORE DECIMAL(30,4), CREDIT_RANK INT, "
                    + "SPEC_SCORE DECIMAL(30,4), SPEC_RANK INT, "
                    + "TRADE_ERROR_SCORE DECIMAL(30,4), TRADE_ERROR_RANK INT, "
                    + "LEVER_EFFECT_SCORE DECIMAL(30,4), LEVER_EFFECT_RANK INT, "
                    + "_sign INT DEFAULT 1)");
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize performance ClickHouse test database", ex);
        }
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
}
