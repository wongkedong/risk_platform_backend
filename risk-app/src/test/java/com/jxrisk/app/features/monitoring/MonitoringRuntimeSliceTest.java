package com.jxrisk.app.features.monitoring;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxdatamid.plugin.dialect.clickhouse.ClickHouseCollapseWriter;
import com.jxdatamid.spi.dialect.DataSourceDialectSpi;
import com.jxrisk.app.features.monitoring.runtime.MonitorLogRepository;
import com.jxrisk.app.features.monitoring.runtime.OverviewRepository;
import com.jxrisk.app.features.monitoring.runtime.RiskAnalyzeRepository;
import com.jxrisk.app.platform.auth.JwtTokenProvider;
import com.jxrisk.app.platform.cache.CaffeineResultCache;
import com.jxrisk.ext.api.DashboardWidgetExt;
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

import java.lang.reflect.Method;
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
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(MonitoringRuntimeSliceTest.ClickHouseTestConfig.class)
class MonitoringRuntimeSliceTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String RANDOM = UUID.randomUUID().toString().replace("-", "");
    private static final String JDBC_URL = "jdbc:h2:mem:monitoring_rt_" + RANDOM + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final String CK_JDBC_URL = "jdbc:h2:mem:monitoring_rt_ck_" + RANDOM + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final List<String> PERMISSIONS = List.of(
            "platform:bizdate:advance", "monitoring:runtime:view");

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
        registry.add("jxdatamid.plugin-dir", () -> "./target/monitoring-runtime-test-empty-plugins");
    }

    @LocalServerPort
    private int port;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private CaffeineResultCache resultCache;

    @Autowired
    private List<DashboardWidgetExt> dashboardWidgets;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3)).build();

    private String token;

    @BeforeEach
    void setUp() throws Exception {
        token = jwtTokenProvider.generateAccessToken("alice", "ORG-ROOT", "N", PERMISSIONS);
        resultCache.evictByNamespace("default");
        for (String table : List.of("li_isup_rectify", "li_isup_rectify_det",
                "remind_event_list", "li_isup_log", "sys_date", "jxu_sys_date")) {
            execMySql("DELETE FROM " + table);
        }
        execMySql("INSERT INTO sys_date (CUR_DATE, SYSTEM_CODE, CREATE_USER, CREATE_DEPT, CREATE_TIME, "
                + "UPDATE_USER, UPDATE_TIME) VALUES ('2026-12-29 00:00:00', 'ALL', 'alice', NULL, "
                + "CURRENT_TIMESTAMP, 'alice', CURRENT_TIMESTAMP)");
        execMySql("INSERT INTO jxu_sys_date (APP_CODE, APP_DATE, CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME) "
                + "VALUES ('ALL', '2026-12-29 00:00:00', 'alice', CURRENT_TIMESTAMP, 'alice', CURRENT_TIMESTAMP)");
        for (String table : List.of("li_isup_point_val", "li_isup_point_det_val", "dwd_risk_appetite")) {
            execCk("DELETE FROM " + table);
        }
    }

    @Test
    void t3b_2_01_overviewSummaryCachesAndReloadsAfterPlatformDateAdvance() throws Exception {
        execCk("INSERT INTO li_isup_point_val (PORTFOLIO_ID, IND_ID, SUP_DATE, SUP_FREQUENCY, SUP_VAL, "
                + "SUP_STAT, _sign) VALUES ('P1', 'I1', '2026-12-29 10:00:00', '日终', '1', 'WARNING', 1), "
                + "('P2', 'I2', '2026-12-29 10:00:00', '日终', '2', 'VIOLATION', 1), "
                + "('P3', 'I3', '2026-12-29 10:00:00', '日终', '3', 'NORMAL', 1)");
        execCk("INSERT INTO dwd_risk_appetite (PORT_ID, SEC_ID, VALID_DATE, IND_NAME, IS_WARN, IS_VIOLATE, _sign) "
                + "VALUES ('P1', 'S1', '2026-12-29', '流动性比例', '是', '是', 1)");

        HttpResponse<String> first = get("/api/v1/monitoring/runtime/overview/summary?bizDate=2026-12-29");
        assertThat(first.statusCode()).as(first.body()).isEqualTo(200);
        JsonNode firstData = MAPPER.readTree(first.body()).get("data");
        assertThat(firstData.get("totalCount").asLong()).isEqualTo(3L);
        assertThat(firstData.get("normalCount").asLong()).isEqualTo(1L);
        assertThat(firstData.get("warningCount").asLong()).isEqualTo(1L);
        assertThat(firstData.get("violationCount").asLong()).isEqualTo(1L);
        assertThat(firstData.get("portfolioCount").asLong()).isEqualTo(3L);
        assertThat(firstData.get("indicatorCount").asLong()).isEqualTo(3L);
        assertThat(firstData.get("riskAppetiteTotal").asLong()).isEqualTo(1L);
        assertThat(firstData.get("riskAppetiteWarnCount").asLong()).isEqualTo(1L);
        assertThat(firstData.get("riskAppetiteViolateCount").asLong()).isEqualTo(1L);

        execCk("INSERT INTO li_isup_point_val (PORTFOLIO_ID, IND_ID, SUP_DATE, SUP_FREQUENCY, SUP_VAL, "
                + "SUP_STAT, _sign) VALUES ('P4', 'I4', '2026-12-29 11:00:00', '日终', '4', 'WARNING', 1)");

        HttpResponse<String> cached = get("/api/v1/monitoring/runtime/overview/summary?bizDate=2026-12-29");
        assertThat(cached.statusCode()).isEqualTo(200);
        JsonNode cachedData = MAPPER.readTree(cached.body()).get("data");
        assertThat(cachedData.get("totalCount").asLong()).as("second call must hit cache").isEqualTo(3L);
        assertThat(cachedData.get("warningCount").asLong()).isEqualTo(1L);

        HttpResponse<String> advance = postJson("/api/v1/platform/biz-date/advance",
                Map.of("targetDate", "2026-12-30"));
        assertThat(advance.statusCode()).as(advance.body()).isEqualTo(200);

        HttpResponse<String> reloaded = get("/api/v1/monitoring/runtime/overview/summary?bizDate=2026-12-29");
        assertThat(reloaded.statusCode()).isEqualTo(200);
        JsonNode reloadedData = MAPPER.readTree(reloaded.body()).get("data");
        assertThat(reloadedData.get("totalCount").asLong()).as("platform date advance must force reload").isEqualTo(4L);
        assertThat(reloadedData.get("warningCount").asLong()).isEqualTo(2L);

        HttpResponse<String> trend = get("/api/v1/monitoring/runtime/overview/trend"
                + "?startDate=2026-12-29&endDate=2026-12-30");
        assertThat(trend.statusCode()).as(trend.body()).isEqualTo(200);
        JsonNode trendData = MAPPER.readTree(trend.body()).get("data");
        assertThat(trendData.size()).isEqualTo(1);
        assertThat(trendData.get(0).get("date").asText()).isEqualTo("2026-12-29");
        assertThat(trendData.get(0).get("totalCount").asLong()).isEqualTo(4L);
        assertThat(trendData.get(0).get("warningCount").asLong()).isEqualTo(2L);
        assertThat(trendData.get(0).get("riskAppetiteWarnCount").asLong()).isEqualTo(1L);

        DashboardWidgetExt widget = dashboardWidgets.stream()
                .filter(w -> "monitoring-overview".equals(w.widgetId()))
                .findFirst().orElseThrow();
        assertThat(widget.order()).isEqualTo(10);
        assertThat(widget.enabled()).isTrue();
        assertThat(widget.dataBinding().get("endpoint").toString())
                .contains("/api/v1/monitoring/runtime/overview/summary");
    }

    @Test
    void t3b_2_02_rectifyAndDetailPersistWithAuditAndMandatoryColumns() throws Exception {
        Map<String, Object> rectify = new LinkedHashMap<>();
        rectify.put("seqNo", "RECT_1");
        rectify.put("rectifyId", "RID_1");
        rectify.put("rectifyName", "整改一");
        rectify.put("inputType", "MANUAL");
        HttpResponse<String> created = postJson("/api/v1/monitoring/runtime/rectifications", rectify);
        assertThat(created.statusCode()).as(created.body()).isEqualTo(200);
        assertThat(queryMySqlInt("SELECT COUNT(*) FROM li_isup_rectify WHERE SEQ_NO = 'RECT_1' "
                + "AND RECTIFY_ID = 'RID_1' AND INPUT_TYPE = 'MANUAL' AND CREATE_USER = 'alice' "
                + "AND CREATE_TIME IS NOT NULL AND UPDATE_TIME IS NOT NULL"))
                .isEqualTo(1);

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("sn", "1");
        detail.put("issueType", "TYPE_A");
        detail.put("issueSource", "SOURCE_A");
        detail.put("issueText", "问题描述");
        detail.put("rectifyPlan", "整改计划");
        detail.put("rectifyStartDate", "2026-12-29");
        detail.put("rectifyEndDate", "2027-01-29");
        detail.put("inputType", "MANUAL");
        HttpResponse<String> createdDetail = postJson(
                "/api/v1/monitoring/runtime/rectifications/RECT_1/details", detail);
        assertThat(createdDetail.statusCode()).as(createdDetail.body()).isEqualTo(200);
        JsonNode detailData = MAPPER.readTree(createdDetail.body()).get("data");
        assertThat(detailData.get("sn").asText()).isEqualTo("1");
        assertThat(detailData.get("inputType").asText()).isEqualTo("MANUAL");
        assertThat(detailData.get("rectifyId").asText()).isEqualTo("RID_1");
        assertThat(detailData.get("seqNo").asText()).isNotBlank();
        assertThat(queryMySqlInt("SELECT COUNT(*) FROM li_isup_rectify_det WHERE RECTIFY_ID = 'RID_1' "
                + "AND SN = '1' AND INPUT_TYPE = 'MANUAL' AND CREATE_USER = 'alice' "
                + "AND CREATE_TIME IS NOT NULL AND UPDATE_TIME IS NOT NULL"))
                .isEqualTo(1);

        Map<String, Object> missingSn = new LinkedHashMap<>(detail);
        missingSn.put("sn", "");
        HttpResponse<String> badSn = postJson(
                "/api/v1/monitoring/runtime/rectifications/RECT_1/details", missingSn);
        assertThat(badSn.statusCode()).isEqualTo(400);
        assertThat(MAPPER.readTree(badSn.body()).get("code").asText()).isEqualTo("10001");

        Map<String, Object> missingInputType = new LinkedHashMap<>(detail);
        missingInputType.put("sn", "2");
        missingInputType.put("inputType", "");
        HttpResponse<String> badInput = postJson(
                "/api/v1/monitoring/runtime/rectifications/RECT_1/details", missingInputType);
        assertThat(badInput.statusCode()).isEqualTo(400);
        assertThat(MAPPER.readTree(badInput.body()).get("code").asText()).isEqualTo("10001");
        assertThat(queryMySqlInt("SELECT COUNT(*) FROM li_isup_rectify_det WHERE SN = '2'")).isZero();

        HttpResponse<String> list = get("/api/v1/monitoring/runtime/rectifications?keyword=RECT_1");
        assertThat(list.statusCode()).isEqualTo(200);
        JsonNode listData = MAPPER.readTree(list.body()).get("data");
        assertThat(listData.get("total").asLong()).isEqualTo(1L);
        assertThat(listData.get("items").get(0).get("details").size()).isEqualTo(1);

        Map<String, Object> remind = new LinkedHashMap<>();
        remind.put("id", "RMD_1");
        remind.put("remindEvent", "请处理违规事项");
        remind.put("remindUser", "alice");
        remind.put("remindDept", "风险管理部");
        remind.put("eventStatus", "PENDING");
        remind.put("inputType", "MANUAL");
        HttpResponse<String> remindCreated = postJson("/api/v1/monitoring/runtime/reminds", remind);
        assertThat(remindCreated.statusCode()).as(remindCreated.body()).isEqualTo(200);
        assertThat(queryMySqlInt("SELECT COUNT(*) FROM remind_event_list WHERE ID = 'RMD_1' "
                + "AND PRIMARY_KEY_ID IS NOT NULL AND EVENT_STATUS = 'PENDING'"))
                .isEqualTo(1);
        HttpResponse<String> reminds = get("/api/v1/monitoring/runtime/reminds?eventStatus=PENDING");
        assertThat(reminds.statusCode()).isEqualTo(200);
        assertThat(MAPPER.readTree(reminds.body()).get("data").size()).isEqualTo(1);
    }

    @Test
    void t3b_2_03_runtimeRepositoriesAreReadOnlyAndQueryPathsWork() throws Exception {
        for (Class<?> repositoryClass : List.of(OverviewRepository.class,
                RiskAnalyzeRepository.class, MonitorLogRepository.class)) {
            for (Method method : repositoryClass.getDeclaredMethods()) {
                String name = method.getName().toLowerCase();
                assertThat(name).as(repositoryClass.getSimpleName() + "." + method.getName())
                        .doesNotMatch("^(insert|update|delete|remove|save|write|create).*");
            }
        }
        for (String fileName : List.of("OverviewRepository.java", "RiskAnalyzeRepository.java",
                "MonitorLogRepository.java")) {
            Path source = Path.of("src/main/java/com/jxrisk/app/features/monitoring/runtime/" + fileName);
            String text = Files.readString(source, StandardCharsets.UTF_8);
            assertThat(text).as(fileName + " must not contain write SQL")
                    .doesNotContainPattern("(?i)\\b(insert\\s+into|delete\\s+from|update\\s+\\w+\\s+set)\\b");
        }

        execCk("INSERT INTO li_isup_point_val (PORTFOLIO_ID, IND_ID, SUP_DATE, SUP_FREQUENCY, SUP_VAL, "
                + "SUP_STAT, FOUL_DAYS, _sign) VALUES ('P1', 'I1', '2026-12-29 10:00:00', '日终', '99', "
                + "'VIOLATION', 2, 1)");
        execCk("INSERT INTO li_isup_point_det_val (PORTFOLIO_ID, IND_ID, SUP_DATE, SUP_FREQUENCY, "
                + "ASSET_CODE, ASSET_NAME, SUP_VAL, MATH_PROCESS, SUP_STAT, _sign, asset_long_code) "
                + "VALUES ('P1', 'I1', '2026-12-29 10:00:00', '日终', 'SEC_1', '资产一', '50', 'calc', "
                + "'VIOLATION', 1, 'LONG_1')");
        execMySql("INSERT INTO li_isup_log (LOG_ID, FUNCTION_ID, PORTFOLIO_ID, IND_ID, LOG_LVL, MESSAGE, "
                + "LOG_TIME, CREATE_USER, CREATE_DEPT, CREATE_TIME, UPDATE_USER, UPDATE_TIME) "
                + "VALUES ('LOG_1', 'F1', 'P1', 'I1', 'ERROR', '监控异常', '2026-12-29 10:05:00', "
                + "'alice', NULL, '2026-12-29 10:05:00', 'alice', '2026-12-29 10:05:00')");

        HttpResponse<String> results = get("/api/v1/monitoring/runtime/analysis/results"
                + "?portfolioId=P1&indId=I1&supStat=VIOLATION");
        assertThat(results.statusCode()).as(results.body()).isEqualTo(200);
        JsonNode resultsData = MAPPER.readTree(results.body()).get("data");
        assertThat(resultsData.get("total").asLong()).isEqualTo(1L);
        assertThat(resultsData.get("items").get(0).get("supStat").asText()).isEqualTo("VIOLATION");

        HttpResponse<String> details = get("/api/v1/monitoring/runtime/analysis/results/I1/details"
                + "?portfolioId=P1");
        assertThat(details.statusCode()).as(details.body()).isEqualTo(200);
        JsonNode detailsData = MAPPER.readTree(details.body()).get("data");
        assertThat(detailsData.size()).isEqualTo(1);
        assertThat(detailsData.get(0).get("assetCode").asText()).isEqualTo("SEC_1");
        assertThat(detailsData.get(0).get("assetLongCode").asText()).isEqualTo("LONG_1");

        HttpResponse<byte[]> export = getBytes("/api/v1/monitoring/runtime/analysis/results/export?indId=I1");
        assertThat(export.statusCode()).isEqualTo(200);
        assertThat(new String(export.body(), StandardCharsets.UTF_8)).contains("portfolioId").contains("P1");

        HttpResponse<String> logs = get("/api/v1/monitoring/runtime/logs"
                + "?logDate=2026-12-29&logLvl=ERROR&portfolioId=P1&indId=I1");
        assertThat(logs.statusCode()).as(logs.body()).isEqualTo(200);
        JsonNode logsData = MAPPER.readTree(logs.body()).get("data");
        assertThat(logsData.get("total").asLong()).isEqualTo(1L);
        assertThat(logsData.get("items").get(0).get("logId").asText()).isEqualTo("LOG_1");
    }

    // ------------------------------------------------------------------ helpers

    private HttpResponse<String> postJson(String path, Object body) throws Exception {
        String json = MAPPER.writeValueAsString(body == null ? Map.of() : body);
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + token)
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + token)
                .GET().build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<byte[]> getBytes(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + token)
                .GET().build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
    }

    private String baseUrl() {
        return "http://localhost:" + port;
    }

    // ------------------------------------------------------------------ databases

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
                    return DataSourceDialectSpi.BatchWriteResult.success(1L, 0L, 0L);
                }
            };
        }
    }

    private static void initializeMySqlDatabase() {
        try (Connection conn = DriverManager.getConnection(JDBC_URL, "sa", "");
             Statement st = conn.createStatement()) {
            for (String ddl : migrationStatements()) {
                st.execute(ddl);
            }
            for (String ddl : mysqlDdl()) {
                st.execute(ddl);
            }
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize monitoring runtime test database", ex);
        }
    }

    private static List<String> migrationStatements() throws Exception {
        String script;
        try (var in = MonitoringRuntimeSliceTest.class.getResourceAsStream(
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

    private static List<String> mysqlDdl() {
        return List.of(
                "CREATE TABLE sys_date (CUR_DATE TIMESTAMP NOT NULL, SYSTEM_CODE VARCHAR(50) NOT NULL, "
                        + "CREATE_USER VARCHAR(20) NOT NULL, CREATE_DEPT VARCHAR(32), "
                        + "CREATE_TIME TIMESTAMP NOT NULL, UPDATE_USER VARCHAR(20) NOT NULL, "
                        + "UPDATE_TIME TIMESTAMP NOT NULL, PRIMARY KEY (CUR_DATE, SYSTEM_CODE))",
                "CREATE TABLE jxu_sys_date (APP_CODE VARCHAR(32) PRIMARY KEY, APP_DATE TIMESTAMP, "
                        + "CREATE_USER VARCHAR(20), CREATE_TIME TIMESTAMP, UPDATE_USER VARCHAR(20), "
                        + "UPDATE_TIME TIMESTAMP)",
                "CREATE TABLE li_isup_rectify (SEQ_NO VARCHAR(32) PRIMARY KEY, RECTIFY_ID VARCHAR(32) NOT NULL, "
                        + "RECTIFY_NAME VARCHAR(256), CREATE_USER VARCHAR(20) NOT NULL, "
                        + "CREATE_TIME TIMESTAMP NOT NULL, UPDATE_USER VARCHAR(20) NOT NULL, "
                        + "UPDATE_TIME TIMESTAMP NOT NULL, INPUT_TYPE VARCHAR(20) NOT NULL)",
                "CREATE TABLE li_isup_rectify_det (SEQ_NO VARCHAR(32) PRIMARY KEY, SN VARCHAR(32) NOT NULL, "
                        + "RECTIFY_ID VARCHAR(32), issue_type VARCHAR(256), issue_source VARCHAR(256), "
                        + "ISSUE_TEXT CLOB, RECTIFY_PLAN VARCHAR(256), RECTIFY_START_DATE DATE, "
                        + "RECTIFY_END_DATE DATE, RECTIFY_PLAN_IMPL VARCHAR(256), IS_RECTIFY VARCHAR(10), "
                        + "RECTIFY_CONTACT CLOB, PROOF_MATERIAL CLOB, evaluate_sec VARCHAR(128), "
                        + "IS_RECOGNIZED VARCHAR(10), SUPERVISION_OPTION CLOB, CREATE_USER VARCHAR(20) NOT NULL, "
                        + "CREATE_TIME TIMESTAMP NOT NULL, UPDATE_USER VARCHAR(20) NOT NULL, "
                        + "UPDATE_TIME TIMESTAMP NOT NULL, INPUT_TYPE VARCHAR(20) NOT NULL)",
                "CREATE TABLE remind_event_list (PRIMARY_KEY_ID INT AUTO_INCREMENT PRIMARY KEY, "
                        + "ID VARCHAR(50) NOT NULL, REMIND_EVENT VARCHAR(50) NOT NULL, "
                        + "REMIND_USER VARCHAR(50) NOT NULL, REMIND_DEPT VARCHAR(50) NOT NULL, "
                        + "EVENT_STATUS VARCHAR(50) NOT NULL, CREATE_USER VARCHAR(50) NOT NULL, "
                        + "CREATE_DEPT VARCHAR(50), CREATE_TIME TIMESTAMP NOT NULL, "
                        + "UPDATE_USER VARCHAR(50) NOT NULL, UPDATE_TIME TIMESTAMP NOT NULL, "
                        + "INPUT_TYPE VARCHAR(50) NOT NULL)",
                "CREATE TABLE li_isup_log (LOG_ID VARCHAR(32) NOT NULL, FUNCTION_ID VARCHAR(50) NOT NULL, "
                        + "PORTFOLIO_ID VARCHAR(32), IND_ID VARCHAR(32), LOG_LVL VARCHAR(50) NOT NULL, "
                        + "MESSAGE CLOB, LOG_TIME TIMESTAMP NOT NULL, CREATE_USER VARCHAR(20) NOT NULL, "
                        + "CREATE_DEPT VARCHAR(32), CREATE_TIME TIMESTAMP NOT NULL, "
                        + "UPDATE_USER VARCHAR(20) NOT NULL, UPDATE_TIME TIMESTAMP NOT NULL, "
                        + "PRIMARY KEY (LOG_ID, FUNCTION_ID))");
    }

    private static void initializeClickHouseDatabase() {
        try (Connection conn = DriverManager.getConnection(CK_JDBC_URL, "sa", "");
             Statement st = conn.createStatement()) {
            st.execute("CREATE TABLE li_isup_point_val (PORTFOLIO_ID VARCHAR(64), IND_ID VARCHAR(64), "
                    + "SUP_DATE TIMESTAMP, SUP_FREQUENCY VARCHAR(32), SUP_VAL VARCHAR(200), "
                    + "SUP_STAT VARCHAR(64), SUP_UNITE_STAT VARCHAR(64), WARN_COND VARCHAR(200), "
                    + "APPROVE_COND VARCHAR(200), FOUL_COND VARCHAR(200), FOUL_DAYS INT, "
                    + "MATH_PROCESS VARCHAR(1000), _sign INT DEFAULT 1, CON_FOUL_DAYS INT)");
            st.execute("CREATE TABLE li_isup_point_det_val (PORTFOLIO_ID VARCHAR(64), IND_ID VARCHAR(64), "
                    + "SUP_DATE TIMESTAMP, SUP_FREQUENCY VARCHAR(32), ASSET_CODE VARCHAR(64), "
                    + "ASSET_NAME VARCHAR(200), SUP_VAL VARCHAR(200), MATH_PROCESS VARCHAR(1000), "
                    + "SUP_STAT VARCHAR(64), _sign INT DEFAULT 1, rvalue_long_text VARCHAR(1000), "
                    + "asset_long_code VARCHAR(128))");
            st.execute("CREATE TABLE dwd_risk_appetite (PORT_ID VARCHAR(64), SEC_ID VARCHAR(64), "
                    + "VALID_DATE DATE, IND_NAME VARCHAR(200), LIMIT_TYPE VARCHAR(64), "
                    + "IS_VIOLATE VARCHAR(16), IS_WARN VARCHAR(16), _sign INT DEFAULT 1)");
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize monitoring runtime ClickHouse test database", ex);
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

    private static int queryMySqlInt(String sql, Object... params) throws Exception {
        try (Connection conn = DriverManager.getConnection(JDBC_URL, "sa", "");
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                assertThat(rs.next()).isTrue();
                return rs.getInt(1);
            }
        }
    }
}
