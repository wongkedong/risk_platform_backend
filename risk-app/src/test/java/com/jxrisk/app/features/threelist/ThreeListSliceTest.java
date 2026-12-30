package com.jxrisk.app.features.threelist;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxdatamid.plugin.dialect.clickhouse.ClickHouseCollapseWriter;
import com.jxdatamid.spi.dialect.DataSourceDialectSpi;
import com.jxrisk.app.platform.auth.JwtTokenProvider;
import com.jxrisk.app.platform.cache.CacheInvalidationService;
import com.jxrisk.ext.api.DomainEvent;
import com.jxrisk.ext.api.EntityDeleteGuardExt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(ThreeListSliceTest.ClickHouseTestConfig.class)
class ThreeListSliceTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String RANDOM = UUID.randomUUID().toString().replace("-", "");
    private static final String JDBC_URL = "jdbc:h2:mem:threelist_" + RANDOM + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final String CK_JDBC_URL = "jdbc:h2:mem:threelist_ck_" + RANDOM + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final List<String> PERMISSIONS = List.of("md:asset:view", "md:asset:write");

    static {
        initializeMySqlDatabase();
        initializeClickHouseDatabase();
    }

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        applyBaseProperties(registry);
    }

    @LocalServerPort
    private int port;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private CacheInvalidationService cacheInvalidationService;

    @Autowired
    private ClickHouseTestConfig.CapturingCollapseWriter collapseWriter;

    @Autowired
    private ThreeListDeleteGuard deleteGuard;

    @Autowired
    private ThreeListDashboardWidget dashboardWidget;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3)).build();

    private String token;

    @BeforeEach
    void setUp() throws Exception {
        token = jwtTokenProvider.generateAccessToken("alice", "ORG-ROOT", "N", PERMISSIONS);
        cacheInvalidationService.clearHistory();
        collapseWriter.clear();
        for (String table : List.of("export_task", "user_download_task",
                "jx_acl_cache_invalidation_log")) {
            execMySql("DELETE FROM " + table);
        }
        for (String table : List.of("tag_three_summary", "tag_three_list", "tag_three_batch",
                "tag_three_department_lead", "tag_three_risk_log")) {
            execCk("DELETE FROM " + table);
        }
    }

    @Test
    void t3b_4_01_writeSummaryAndItemWithRealColumnsQueryAndAuxiliaryEndpoints() throws Exception {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("customerId", "C1");
        summary.put("batch", "2026-12-29");
        summary.put("riskLevel", "关注");
        summary.put("custerName", "客户甲");
        summary.put("groupCompany", "集团A");
        summary.put("amountChange", new BigDecimal("100.5000"));
        HttpResponse<String> summaryResp = postJson("/api/v1/threelist/summary", summary, token);
        assertThat(summaryResp.statusCode()).as(summaryResp.body()).isEqualTo(200);
        JsonNode summaryData = MAPPER.readTree(summaryResp.body()).get("data");
        assertThat(summaryData.get("custerName").asText()).isEqualTo("客户甲");
        assertThat(summaryData.get("amountChange").decimalValue()).isEqualByComparingTo("100.5");

        DataSourceDialectSpi.BatchWritePlan summaryPlan =
                collapseWriter.latest("tag_three_summary").orElseThrow();
        assertThat(summaryPlan.columns()).contains("CUSTER_NAME", "AMOUNT_CHANGE");
        Map<String, Object> summaryRow = summaryPlan.rows().get(0);
        assertThat(summaryRow.get("CUSTOMER_ID")).isEqualTo("C1");
        assertThat(summaryRow.get("CUSTER_NAME")).isEqualTo("客户甲");
        assertThat(summaryRow.get("AMOUNT_CHANGE")).isInstanceOf(BigDecimal.class);
        assertThat(((BigDecimal) summaryRow.get("AMOUNT_CHANGE"))).isEqualByComparingTo("100.5");
        assertThat(summaryRow.get("BATCH").toString()).isEqualTo("2026-12-29");

        execCk("INSERT INTO tag_three_summary (CUSTOMER_ID, BATCH, RISK_LEVEL, CUSTER_NAME, "
                        + "GROUP_COMPANY, AMOUNT_CHANGE, IS_SUBMIT, _sign) "
                        + "VALUES ('C1', '2026-12-29', '关注', '客户甲', '集团A', 100.5, '0', 1)");
        HttpResponse<String> summaryList = get("/api/v1/threelist/summary?customerId=C1&batch=2026-12-29", token);
        assertThat(summaryList.statusCode()).as(summaryList.body()).isEqualTo(200);
        JsonNode summaryPage = MAPPER.readTree(summaryList.body()).get("data");
        assertThat(summaryPage.get("total").asLong()).isEqualTo(1L);
        JsonNode summaryItem = summaryPage.get("items").get(0);
        assertThat(summaryItem.get("custerName").asText()).isEqualTo("客户甲");
        assertThat(summaryItem.get("CUSTER_NAME").asText()).isEqualTo("客户甲");
        assertThat(summaryItem.get("amountChange").decimalValue()).isEqualByComparingTo("100.5");

        collapseWriter.clear();
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("customerId", "C1");
        item.put("secId", "SEC1");
        item.put("batch", "2026-12-29");
        item.put("custerName", "客户甲");
        item.put("lastPeriodBanlance", new BigDecimal("88.8800"));
        item.put("riskClass", "B");
        item.put("department", "金融市场部");
        HttpResponse<String> itemResp = postJson("/api/v1/threelist/items", item, token);
        assertThat(itemResp.statusCode()).as(itemResp.body()).isEqualTo(200);
        DataSourceDialectSpi.BatchWritePlan itemPlan =
                collapseWriter.latest("tag_three_list").orElseThrow();
        assertThat(itemPlan.columns()).contains("CUSTER_NAME", "LAST_PERIOD_BANLANCE");
        Map<String, Object> itemRow = itemPlan.rows().get(0);
        assertThat(itemRow.get("CUSTER_NAME")).isEqualTo("客户甲");
        assertThat(itemRow.get("LAST_PERIOD_BANLANCE")).isInstanceOf(BigDecimal.class);
        assertThat((BigDecimal) itemRow.get("LAST_PERIOD_BANLANCE")).isEqualByComparingTo("88.88");

        execCk("INSERT INTO tag_three_list (CUSTOMER_ID, SEC_ID, BATCH, CUSTER_NAME, "
                        + "LAST_PERIOD_BANLANCE, RISK_CLASS, DEPARTMENT, IS_SUBMIT, _sign) "
                        + "VALUES ('C1', 'SEC1', '2026-12-29', '客户甲', 88.88, 'B', '金融市场部', '0', 1)");
        HttpResponse<String> itemList = get("/api/v1/threelist/items?secId=SEC1", token);
        assertThat(itemList.statusCode()).as(itemList.body()).isEqualTo(200);
        JsonNode itemPage = MAPPER.readTree(itemList.body()).get("data");
        assertThat(itemPage.get("total").asLong()).isEqualTo(1L);
        JsonNode itemNode = itemPage.get("items").get(0);
        assertThat(itemNode.get("custerName").asText()).isEqualTo("客户甲");
        assertThat(itemNode.get("LAST_PERIOD_BANLANCE").decimalValue()).isEqualByComparingTo("88.88");
        assertThat(itemNode.get("lastPeriodBanlance").decimalValue()).isEqualByComparingTo("88.88");

        // batches: create + activate collapsible update on IS_VALID key
        collapseWriter.clear();
        Map<String, Object> batch = new LinkedHashMap<>();
        batch.put("batch", "2026-12-30");
        HttpResponse<String> batchResp = postJson("/api/v1/threelist/batches", batch, token);
        assertThat(batchResp.statusCode()).as(batchResp.body()).isEqualTo(200);
        collapseWriter.clear();
        HttpResponse<String> activated = postJson("/api/v1/threelist/batches/2026-12-31/activate",
                Map.of(), token);
        assertThat(activated.statusCode()).as(activated.body()).isEqualTo(200);
        DataSourceDialectSpi.BatchWritePlan batchPlan =
                collapseWriter.latest("tag_three_batch").orElseThrow();
        assertThat(batchPlan.operation())
                .isEqualTo(DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPDATE);
        assertThat(batchPlan.keyColumns()).containsExactly("IS_VALID");
        assertThat(batchPlan.rows().get(0).get("IS_VALID")).isEqualTo("1");
        assertThat(batchPlan.rows().get(0).get("BATCH").toString()).isEqualTo("2026-12-31");

        execCk("INSERT INTO tag_three_batch (BATCH, IS_VALID, _sign) VALUES ('2026-12-30', '1', 1)");
        HttpResponse<String> batches = get("/api/v1/threelist/batches?isValid=1", token);
        assertThat(batches.statusCode()).as(batches.body()).isEqualTo(200);
        JsonNode batchesData = MAPPER.readTree(batches.body()).get("data");
        assertThat(batchesData.size()).isEqualTo(1);
        assertThat(batchesData.get(0).get("batch").asText()).isEqualTo("2026-12-30");

        // department leads
        collapseWriter.clear();
        Map<String, Object> lead = new LinkedHashMap<>();
        lead.put("deptId", "D1");
        lead.put("respPerson", "张三");
        lead.put("managementPerson", "李四");
        lead.put("leadPerson", "王五");
        lead.put("remark", "负责人");
        HttpResponse<String> leadResp = postJson("/api/v1/threelist/department-leads", lead, token);
        assertThat(leadResp.statusCode()).as(leadResp.body()).isEqualTo(200);
        DataSourceDialectSpi.BatchWritePlan leadPlan =
                collapseWriter.latest("tag_three_department_lead").orElseThrow();
        assertThat(leadPlan.rows().get(0).get("DEPT_ID")).isEqualTo("D1");
        assertThat(leadPlan.rows().get(0).get("MANAGEMENT_PERSON")).isEqualTo("李四");
        assertThat(leadPlan.rows().get(0).get("CREATE_TIME")).isNotNull();
        execCk("INSERT INTO tag_three_department_lead (DEPT_ID, RESP_PERSON, MANAGEMENT_PERSON, "
                + "LEAD_PERSON, CREATE_TIME, REMARK, _sign) "
                + "VALUES ('D1', '张三', '李四', '王五', CURRENT_TIMESTAMP, '负责人', 1)");
        HttpResponse<String> leads = get("/api/v1/threelist/department-leads?deptId=D1", token);
        assertThat(leads.statusCode()).as(leads.body()).isEqualTo(200);
        JsonNode leadsData = MAPPER.readTree(leads.body()).get("data");
        assertThat(leadsData.size()).isEqualTo(1);
        assertThat(leadsData.get(0).get("managementPerson").asText()).isEqualTo("李四");

        // export via StreamExportWriter + export_task download center
        Map<String, Object> exportBody = new LinkedHashMap<>();
        exportBody.put("type", "summary");
        HttpResponse<String> exported = postJson("/api/v1/threelist/exports", exportBody, token);
        assertThat(exported.statusCode()).as(exported.body()).isEqualTo(200);
        JsonNode exportData = MAPPER.readTree(exported.body()).get("data");
        String taskId = exportData.get("taskId").asText();
        assertThat(taskId).startsWith("thl-");
        assertThat(exportData.get("state").asText()).isEqualTo("QUEUED");
        assertThat(exportData.get("totalRows").asInt()).isGreaterThanOrEqualTo(1);
        assertThat(queryMySqlInt("SELECT COUNT(*) FROM export_task WHERE TASK_ID = ? AND USER_ID = 'alice'",
                taskId)).isEqualTo(1);
        HttpResponse<String> downloads = get("/api/v1/platform/downloads?page=1&pageSize=20", token);
        assertThat(downloads.statusCode()).isEqualTo(200);
        boolean visible = false;
        for (JsonNode record : MAPPER.readTree(downloads.body()).get("data").get("items")) {
            if (taskId.equals(record.get("taskId").asText())) {
                visible = true;
            }
        }
        assertThat(visible).isTrue();

        // delete guard + widget + event/L1 invalidation
        assertThat(dashboardWidget.widgetId()).isEqualTo("threelist-summary");
        assertThat(deleteGuard.beforeDelete(new EntityDeleteGuardExt.DeleteContext(
                "ASSET", "SEC1", "alice", "default")).allowed()).isFalse();
        assertThat(deleteGuard.beforeDelete(new EntityDeleteGuardExt.DeleteContext(
                "ASSET", "SEC_UNKNOWN", "alice", "default")).allowed()).isTrue();
        assertThat(cacheInvalidationService.getHistory())
                .anyMatch(r -> DomainEvent.EVENT_THREELIST_CHANGED.equals(r.eventType())
                        && "L1".equals(r.level()));
    }

    @Test
    void t3b_4_02_writeRiskLogFillsOtherSideDefaultZeroAndNonNullColumns() throws Exception {
        Map<String, Object> summaryLog = new LinkedHashMap<>();
        summaryLog.put("riskType", "0");
        summaryLog.put("customerId", "C1");
        summaryLog.put("commentMsg", "汇总点评");
        summaryLog.put("warnLevel", "HIGH");
        HttpResponse<String> summaryLogResp = postJson("/api/v1/threelist/risk-logs", summaryLog, token);
        assertThat(summaryLogResp.statusCode()).as(summaryLogResp.body()).isEqualTo(200);
        DataSourceDialectSpi.BatchWritePlan summaryPlan =
                collapseWriter.latest("tag_three_risk_log").orElseThrow();
        Map<String, Object> summaryRow = summaryPlan.rows().get(0);
        assertThat(summaryRow.get("RISK_TYPE")).isEqualTo("0");
        assertThat(summaryRow.get("SEC_ID")).isEqualTo("0");
        assertThat(summaryRow.get("CUSTOMER_ID")).isEqualTo("C1");
        assertThat(summaryRow.get("OPINION_TIME")).isNotNull();
        assertThat(summaryRow.get("COMMENT_TIME")).isNotNull();
        assertThat(summaryRow.get("CREATE_TIME")).isNotNull();
        assertThat(summaryRow.get("UPDATE_TIME")).isNotNull();

        collapseWriter.clear();
        Map<String, Object> detailLog = new LinkedHashMap<>();
        detailLog.put("riskType", "1");
        detailLog.put("secId", "SEC1");
        detailLog.put("commentMsg", "明细点评");
        detailLog.put("warnLevel", "LOW");
        HttpResponse<String> detailLogResp = postJson("/api/v1/threelist/risk-logs", detailLog, token);
        assertThat(detailLogResp.statusCode()).as(detailLogResp.body()).isEqualTo(200);
        DataSourceDialectSpi.BatchWritePlan detailPlan =
                collapseWriter.latest("tag_three_risk_log").orElseThrow();
        Map<String, Object> detailRow = detailPlan.rows().get(0);
        assertThat(detailRow.get("RISK_TYPE")).isEqualTo("1");
        assertThat(detailRow.get("SEC_ID")).isEqualTo("SEC1");
        assertThat(detailRow.get("CUSTOMER_ID")).isEqualTo("0");
        assertThat(detailRow.get("COMMENT_TIME")).isNotNull();

        execCk("INSERT INTO tag_three_risk_log (SEC_ID, CUSTOMER_ID, OPINION_TIME, COMMENT_MSG, "
                + "COMMENT_TIME, WARN_LEVEL, CREATE_TIME, UPDATE_TIME, RISK_TYPE, _sign) "
                + "VALUES ('0', 'C1', CURRENT_TIMESTAMP, '汇总点评', CURRENT_TIMESTAMP, 'HIGH', "
                + "CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, '0', 1)");
        HttpResponse<String> logs = get("/api/v1/threelist/risk-logs?riskType=0&customerId=C1", token);
        assertThat(logs.statusCode()).as(logs.body()).isEqualTo(200);
        JsonNode logsData = MAPPER.readTree(logs.body()).get("data");
        assertThat(logsData.size()).isEqualTo(1);
        assertThat(logsData.get(0).get("secId").asText()).isEqualTo("0");
        assertThat(logsData.get(0).get("customerId").asText()).isEqualTo("C1");
    }

    @Nested
    @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
            properties = "features.threelist.enabled=false")
    @Import(ThreeListSliceTest.ClickHouseTestConfig.class)
    class ThreeListDisabledContextTest {

        @DynamicPropertySource
        static void registerDisabledProperties(DynamicPropertyRegistry registry) {
            applyBaseProperties(registry);
            registry.add("features.threelist.enabled", () -> "false");
        }

        @LocalServerPort
        private int disabledPort;

        @Autowired
        private ApplicationContext applicationContext;

        @Autowired
        private JwtTokenProvider jwtTokenProvider;

        @Autowired
        @Qualifier("requestMappingHandlerMapping")
        private RequestMappingHandlerMapping handlerMapping;

        @Test
        void t3b_4_03_disabledContextDoesNotRegisterThreeListBeansRoutesGuardOrWidget() throws Exception {
            assertThat(applicationContext.getBeansOfType(ThreeListModuleConfiguration.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(ThreeListService.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(ThreeListRepository.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(ThreeListDeleteGuard.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(ThreeListDashboardWidget.class)).isEmpty();
            assertThat(applicationContext.getBeanNamesForType(ThreeListController.class)).isEmpty();

            List<String> patterns = handlerMapping.getHandlerMethods().keySet().stream()
                    .flatMap(info -> info.getPatternValues().stream())
                    .toList();
            assertThat(patterns).noneMatch(pattern -> pattern.startsWith("/api/v1/threelist"));

            String disabledToken = jwtTokenProvider.generateAccessToken("alice", "ORG-ROOT", "N", PERMISSIONS);
            HttpRequest request = HttpRequest.newBuilder(
                            URI.create("http://localhost:" + disabledPort + "/api/v1/platform/capabilities"))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + disabledToken)
                    .GET().build();
            HttpResponse<String> response = HttpClient.newHttpClient()
                    .send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            assertThat(response.statusCode()).isEqualTo(200);
            JsonNode modules = MAPPER.readTree(response.body()).get("data").get("modules");
            boolean hasThreeList = false;
            for (JsonNode module : modules) {
                if ("threelist".equals(module.get("moduleId").asText())) {
                    hasThreeList = true;
                }
            }
            assertThat(hasThreeList).isFalse();
        }
    }

    // ------------------------------------------------------------------ helpers

    private static void applyBaseProperties(DynamicPropertyRegistry registry) {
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
        registry.add("jxdatamid.plugin-dir", () -> "./target/threelist-test-empty-plugins");
    }

    private HttpResponse<String> postJson(String path, Object body, String bearer) throws Exception {
        String json = MAPPER.writeValueAsString(body == null ? Map.of() : body);
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + bearer)
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> get(String path, String bearer) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + bearer)
                .GET().build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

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
                long updated = plan.operation() == DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPDATE
                        ? 1L : 0L;
                long deleted = plan.operation() == DataSourceDialectSpi.BatchWritePlan.WriteOperation.DELETE
                        ? 1L : 0L;
                long inserted = plan.operation() == DataSourceDialectSpi.BatchWritePlan.WriteOperation.DELETE
                        ? 0L : plan.rows().size();
                return new DataSourceDialectSpi.BatchWriteResult(updated + deleted + inserted,
                        inserted, updated, deleted, true, null);
            }

            java.util.Optional<DataSourceDialectSpi.BatchWritePlan> latest(String table) {
                List<DataSourceDialectSpi.BatchWritePlan> found = new ArrayList<>();
                for (DataSourceDialectSpi.BatchWritePlan plan : plans) {
                    if (table.equals(plan.targetTable())) {
                        found.add(plan);
                    }
                }
                return found.isEmpty()
                        ? java.util.Optional.empty()
                        : java.util.Optional.of(found.get(found.size() - 1));
            }

            void clear() {
                plans.clear();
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
            for (String ddl : mysqlDdl()) {
                st.execute(ddl);
            }
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize three-list test database", ex);
        }
    }

    private static List<String> migrationStatements() throws Exception {
        String script;
        try (var in = ThreeListSliceTest.class.getResourceAsStream(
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
                "CREATE TABLE export_task (TASK_ID VARCHAR(64) PRIMARY KEY, FUNCTION_NAME VARCHAR(128), "
                        + "FUNCTION_CODE VARCHAR(64), USER_ID VARCHAR(64), USER_NAME VARCHAR(128), "
                        + "FILE_TYPE VARCHAR(16), BUSINESS_PARAMS CLOB, VIEW_PARAMS VARCHAR(2000), "
                        + "PARAM_MD5 CHAR(32), STATUS VARCHAR(20), RETRY_COUNT INT DEFAULT 0, "
                        + "WORKER_NODE VARCHAR(256), REUSLT_FILE VARCHAR(1024), FILE_NAME VARCHAR(512), "
                        + "FILE_BYTE_SIZE BIGINT, FILE_SIZE VARCHAR(64), TOTAL_ROWS BIGINT, "
                        + "EXPORT_DURATION_MS BIGINT, DOWNLOAD_TIME TIMESTAMP, ERROR_CODE VARCHAR(64), "
                        + "ERROR_MESSAGE VARCHAR(2000), CREATED_TIME TIMESTAMP, UPDATE_TIME TIMESTAMP, "
                        + "LOCK_VERSION INT DEFAULT 0, DEL_FLAG TINYINT DEFAULT 0, DELETE_TIME TIMESTAMP)",
                "CREATE TABLE user_download_task (REQUEST_ID VARCHAR(64) PRIMARY KEY, "
                        + "USER_ID VARCHAR(32), FILE_NAME VARCHAR(64), FILE_DATA_SIZE INT, "
                        + "TOTAL_DATA_SIZE BIGINT, CURRENT_PROGRESS DECIMAL(30,4) DEFAULT 0, "
                        + "STATUS VARCHAR(32), CREATE_USER VARCHAR(20), CREATE_DEPT VARCHAR(32), "
                        + "CREATE_TIME TIMESTAMP, UPDATE_USER VARCHAR(20), UPDATE_TIME TIMESTAMP)");
    }

    private static void initializeClickHouseDatabase() {
        try (Connection conn = DriverManager.getConnection(CK_JDBC_URL, "sa", "");
             Statement st = conn.createStatement()) {
            st.execute("CREATE TABLE tag_three_summary (CUSTOMER_ID VARCHAR(64), BATCH DATE, "
                    + "RISK_LEVEL VARCHAR(64), CUSTER_NAME VARCHAR(200), GROUP_COMPANY VARCHAR(200), "
                    + "LEAD_MANAGEMENT VARCHAR(200), RECOVE_BUS_BALANCE DECIMAL(30,4), "
                    + "FINAN_INVES_TOTAL DECIMAL(30,4), AMOUNT_CHANGE DECIMAL(30,4), "
                    + "IS_SUBMIT VARCHAR(8) DEFAULT '0', CREATE_USER VARCHAR(64), CREATE_TIME TIMESTAMP, "
                    + "UPDATE_USER VARCHAR(64), UPDATE_TIME TIMESTAMP, UPDATE_METHOD VARCHAR(32), "
                    + "_sign INT DEFAULT 1)");
            st.execute("CREATE TABLE tag_three_list (CUSTOMER_ID VARCHAR(64), MARKET_ID VARCHAR(64), "
                    + "SEC_ID VARCHAR(64), BATCH DATE, RISK_CLASS VARCHAR(64), CUSTER_NAME VARCHAR(200), "
                    + "GROUP_COMPANY VARCHAR(200), BUS_TYPE VARCHAR(64), BUS_NAME VARCHAR(200), "
                    + "LAST_PERIOD_BANLANCE DECIMAL(30,4), VDATE DATE, MDATE DATE, "
                    + "STOCK_BUS_EXPOSURE DECIMAL(30,4), ISNO_LOW_RISK VARCHAR(8), "
                    + "LAST_PERIOD_BEGIN VARCHAR(64), INCLUDE_BAD_TIME DATE, RESP_PERSON VARCHAR(200), "
                    + "MANAGE_PERSON VARCHAR(200), DEPARTMENT VARCHAR(200), LEAD_PERSON VARCHAR(200), "
                    + "FINISH_TIME DATE, PLACE_PRODUCT VARCHAR(200), NEW_OLD_PRODUCT VARCHAR(64), "
                    + "RECOVE_BUS_BALANCE DECIMAL(30,4), PRO_DEBT_PLAN VARCHAR(500), "
                    + "REMARKS VARCHAR(500), CREATE_USER VARCHAR(64), CREATE_TIME TIMESTAMP, "
                    + "UPDATE_USER VARCHAR(64), UPDATE_TIME TIMESTAMP, UPDATE_METHOD VARCHAR(32), "
                    + "IS_SUBMIT VARCHAR(8) DEFAULT '0', _sign INT DEFAULT 1)");
            st.execute("CREATE TABLE tag_three_batch (BATCH DATE, IS_VALID VARCHAR(8) DEFAULT '1', "
                    + "_sign INT DEFAULT 1)");
            st.execute("CREATE TABLE tag_three_department_lead (DEPT_ID VARCHAR(64), "
                    + "RESP_PERSON VARCHAR(200), MANAGEMENT_PERSON VARCHAR(200), "
                    + "LEAD_PERSON VARCHAR(200), CREATE_TIME TIMESTAMP, REMARK VARCHAR(500), "
                    + "_sign INT DEFAULT 1)");
            st.execute("CREATE TABLE tag_three_risk_log (SEC_ID VARCHAR(64) DEFAULT '0', "
                    + "CUSTOMER_ID VARCHAR(64) DEFAULT '0', OPINION_MSG VARCHAR(500), "
                    + "OPINION_TIME TIMESTAMP, COMMENT_MSG VARCHAR(500), COMMENT_TIME TIMESTAMP, "
                    + "WARN_LEVEL VARCHAR(32), CREATE_TIME TIMESTAMP, UPDATE_TIME TIMESTAMP, "
                    + "RISK_TYPE VARCHAR(8), _sign INT DEFAULT 1)");
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize three-list ClickHouse test database", ex);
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
