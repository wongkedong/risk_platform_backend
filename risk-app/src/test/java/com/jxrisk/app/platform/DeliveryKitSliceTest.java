package com.jxrisk.app.platform;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.jxdatamid.plugin.dialect.clickhouse.ClickHouseCollapseWriter;
import com.jxdatamid.spi.dialect.DataSourceDialectSpi;
import com.jxrisk.app.platform.auth.JwtTokenProvider;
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

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(DeliveryKitSliceTest.ClickHouseTestConfig.class)
class DeliveryKitSliceTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final ObjectMapper CANONICAL_MAPPER = new ObjectMapper()
            .configure(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true);
    private static final String RANDOM = UUID.randomUUID().toString().replace("-", "");
    private static final String JDBC_URL = "jdbc:h2:mem:delivery_kit_" + RANDOM + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final String CK_JDBC_URL = "jdbc:h2:mem:delivery_kit_ck_" + RANDOM + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final List<String> PERMISSIONS = List.of(
            "platform:dq:run", "platform:config-pack:manage");

    private static final String BIZ_DATE = "2026-12-30";
    private static final String PREV_DATE = "2026-12-29";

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
        registry.add("jxdatamid.plugin-dir", () -> "./target/delivery-kit-test-empty-plugins");
    }

    @LocalServerPort
    private int port;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private List<DashboardWidgetExt> dashboardWidgets;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3)).build();

    private String token;

    @BeforeEach
    void setUp() throws Exception {
        token = jwtTokenProvider.generateAccessToken("alice", "ORG-ROOT", "N", PERMISSIONS);
        for (String table : List.of("sys_dq_rule", "sys_dq_run_log", "sys_config_pack_history",
                "sys_datadict_list", "tm_sttc_datadict", "jxu_datadict_list",
                "li_isup_indicator", "tm_custom_template", "dm_semantic_field",
                "dm_semantic_view", "sys_date", "jxu_sys_date")) {
            execMySql("DELETE FROM " + table);
        }
        for (String table : List.of("dwd_ptl_info", "dwd_val_detail")) {
            execCk("DELETE FROM " + table);
        }
        seedMySql();
        seedClickHouse();
    }

    @Test
    void t4a_3_01_dataQualityProbeDetectsMissingValuationAndFeedsRedWidget() throws Exception {
        HttpResponse<String> rules = get("/api/v1/platform/dq/rules");
        assertThat(rules.statusCode()).as(rules.body()).isEqualTo(200);
        JsonNode ruleData = MAPPER.readTree(rules.body()).get("data");
        assertThat(ruleData.size()).isEqualTo(4);
        assertThat(ruleData.toString()).contains("MISSING_VALUATION", "DUPLICATE_PRIMARY_KEY",
                "NULL_RATE_SPIKE", "PLATFORM_DATE_CONSISTENCY");

        HttpResponse<String> run = postJson("/api/v1/platform/dq/run", Map.of("bizDate", BIZ_DATE));
        assertThat(run.statusCode()).as(run.body()).isEqualTo(200);
        JsonNode runJson = MAPPER.readTree(run.body());
        assertThat(runJson.get("code").asText()).isEqualTo("0");
        JsonNode runData = runJson.get("data");
        assertThat(runData.get("status").asText()).isEqualTo("FAILED");
        assertThat(runData.get("bizDate").asText()).isEqualTo(BIZ_DATE);
        assertThat(runData.get("totalRules").asInt()).isEqualTo(4);
        assertThat(runData.get("failedRules").asInt()).isGreaterThanOrEqualTo(1);
        JsonNode missingRule = findRule(runData.get("rules"), "MISSING_VALUATION");
        assertThat(missingRule).isNotNull();
        assertThat(missingRule.get("status").asText()).isEqualTo("FAILED");
        assertThat(missingRule.get("failedCount").asLong()).isEqualTo(1L);
        assertThat(missingRule.get("detail").get("missingPortfolios").toString()).contains("P2");
        assertThat(findRule(runData.get("rules"), "DUPLICATE_PRIMARY_KEY").get("status").asText())
                .isEqualTo("PASSED");
        assertThat(findRule(runData.get("rules"), "PLATFORM_DATE_CONSISTENCY").get("status").asText())
                .isEqualTo("PASSED");

        long persistedFailed = queryMySqlLong(
                "SELECT COUNT(*) FROM sys_dq_run_log WHERE run_id = ? AND rule_code = 'DQ_MISSING_VALUATION' "
                        + "AND status = 'FAILED'", runData.get("runId").asText());
        assertThat(persistedFailed).isEqualTo(1L);

        HttpResponse<String> latest = get("/api/v1/platform/dq/runs/latest");
        assertThat(latest.statusCode()).as(latest.body()).isEqualTo(200);
        JsonNode latestData = MAPPER.readTree(latest.body()).get("data");
        assertThat(latestData.get("runId").asText()).isEqualTo(runData.get("runId").asText());
        assertThat(latestData.get("status").asText()).isEqualTo("FAILED");
        assertThat(findRule(latestData.get("rules"), "MISSING_VALUATION").get("detail")
                .get("missingPortfolios").toString()).contains("P2");

        DashboardWidgetExt widget = dashboardWidgets.stream()
                .filter(w -> "dq-health".equals(w.widgetId()))
                .findFirst().orElse(null);
        assertThat(widget).as("dq-health dashboard widget must be registered").isNotNull();
        assertThat(widget.order()).isEqualTo(5);
        assertThat(widget.dataBinding().get("endpoint")).isEqualTo("/api/v1/platform/dq/runs/latest");
        assertThat(widget.dataBinding().get("alertColor")).isEqualTo("red");
    }

    @Test
    void t4a_3_02_configPackExportDryRunApplyRollbackRestoresDatabase() throws Exception {
        HttpResponse<String> exported = postJson("/api/v1/platform/config-packs/export",
                Map.of("packName", "standard-suite"));
        assertThat(exported.statusCode()).as(exported.body()).isEqualTo(200);
        JsonNode exportJson = MAPPER.readTree(exported.body());
        assertThat(exportJson.get("code").asText()).isEqualTo("0");
        JsonNode pack = exportJson.get("data").deepCopy();
        assertThat(pack.get("schemaVersion").asText()).isEqualTo("1.0");
        assertThat(pack.get("checksum").asText()).hasSize(64);
        JsonNode payload = pack.get("payload");
        assertThat(payload.get("dictionaries").size()).isGreaterThanOrEqualTo(2);
        assertThat(payload.get("monitoringRules").size()).isEqualTo(1);
        assertThat(payload.get("reportTemplates").size()).isEqualTo(1);
        assertThat(payload.get("semanticViews").size()).isEqualTo(1);

        ObjectNode modifiedPack = (ObjectNode) pack;
        ObjectNode modifiedPayload = (ObjectNode) modifiedPack.get("payload");
        ArrayNode rules = (ArrayNode) modifiedPayload.get("monitoringRules");
        ObjectNode existingRule = (ObjectNode) rules.get(0);
        assertThat(existingRule.get("IND_ID").asText()).isEqualTo("IND_R001");
        existingRule.put("IND_NAME", "单一客户集中度-导入版");
        ObjectNode addedRule = existingRule.deepCopy();
        addedRule.put("IND_ID", "IND_R002");
        addedRule.put("IND_NAME", "新增风险指标");
        rules.add(addedRule);
        modifiedPack.put("checksum", checksumOf(modifiedPayload));

        HttpResponse<String> dryRun = postJson("/api/v1/platform/config-packs/import/dry-run", modifiedPack);
        assertThat(dryRun.statusCode()).as(dryRun.body()).isEqualTo(200);
        JsonNode diffData = MAPPER.readTree(dryRun.body()).get("data");
        assertThat(diffData.get("summary").get("modified").asInt()).isEqualTo(1);
        assertThat(diffData.get("summary").get("added").asInt()).isEqualTo(1);
        assertThat(diffData.get("modified").toString()).contains("IND_R001");
        assertThat(diffData.get("added").toString()).contains("IND_R002");
        assertThat(diffData.get("diff").get("monitoringRule").get("modified").size()).isEqualTo(1);
        assertThat(diffData.get("diff").get("monitoringRule").get("added").size()).isEqualTo(1);

        assertThat(queryMySqlString(
                "SELECT IND_NAME FROM li_isup_indicator WHERE IND_ID = 'IND_R001'"))
                .isEqualTo("单一客户集中度");

        HttpResponse<String> applied = postJson("/api/v1/platform/config-packs/import/apply", modifiedPack);
        assertThat(applied.statusCode()).as(applied.body()).isEqualTo(200);
        JsonNode applyData = MAPPER.readTree(applied.body()).get("data");
        long historyId = applyData.get("historyId").asLong();
        assertThat(historyId).isGreaterThan(0);
        assertThat(applyData.get("packHistoryId").asLong()).isEqualTo(historyId);
        assertThat(queryMySqlString(
                "SELECT IND_NAME FROM li_isup_indicator WHERE IND_ID = 'IND_R001'"))
                .isEqualTo("单一客户集中度-导入版");
        assertThat(queryMySqlLong(
                "SELECT COUNT(*) FROM li_isup_indicator WHERE IND_ID = 'IND_R002'")).isEqualTo(1L);

        HttpResponse<String> rolledBack = postJson(
                "/api/v1/platform/config-packs/" + historyId + "/rollback", Map.of());
        assertThat(rolledBack.statusCode()).as(rolledBack.body()).isEqualTo(200);
        JsonNode rollbackData = MAPPER.readTree(rolledBack.body()).get("data");
        assertThat(rollbackData.get("rolledBack").asBoolean()).isTrue();
        assertThat(queryMySqlString(
                "SELECT IND_NAME FROM li_isup_indicator WHERE IND_ID = 'IND_R001'"))
                .isEqualTo("单一客户集中度");
        assertThat(queryMySqlLong(
                "SELECT COUNT(*) FROM li_isup_indicator WHERE IND_ID = 'IND_R002'")).isEqualTo(0L);
        assertThat(queryMySqlLong(
                "SELECT COUNT(*) FROM sys_config_pack_history WHERE id = ? AND rolled_back = 1", historyId))
                .isEqualTo(1L);

        ObjectNode tampered = (ObjectNode) modifiedPack.deepCopy();
        tampered.put("checksum", "0".repeat(64));
        HttpResponse<String> rejected = postJson("/api/v1/platform/config-packs/import/dry-run", tampered);
        assertThat(rejected.statusCode()).as(rejected.body()).isEqualTo(400);
        assertThat(MAPPER.readTree(rejected.body()).get("code").asText()).isEqualTo("10001");
    }

    @Test
    void t4a_3_03_customerExtensionTemplateIsIndependentFromRiskApp() throws Exception {
        java.nio.file.Path root = resolveRepoRoot();
        java.nio.file.Path template = root.resolve("tools").resolve("ext-customer-template");
        String pom = java.nio.file.Files.readString(template.resolve("pom.xml"), StandardCharsets.UTF_8);
        assertThat(pom).contains("risk-ext-api");
        assertThat(pom).doesNotContain("risk-app");
        String imports = java.nio.file.Files.readString(template.resolve(
                "src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports"),
                StandardCharsets.UTF_8);
        assertThat(imports.trim()).isEqualTo("com.cust.ext.CustomerExtAutoConfiguration");
        assertThat(java.nio.file.Files.exists(template.resolve("src/main/java/com/cust/ext/CustomerZgriskPushListener.java")))
                .isTrue();
        assertThat(java.nio.file.Files.exists(template.resolve("src/main/java/com/cust/ext/CustomerSsoAuthProvider.java")))
                .isTrue();
        String listenerSource = java.nio.file.Files.readString(
                template.resolve("src/main/java/com/cust/ext/CustomerZgriskPushListener.java"), StandardCharsets.UTF_8);
        String ssoSource = java.nio.file.Files.readString(
                template.resolve("src/main/java/com/cust/ext/CustomerSsoAuthProvider.java"), StandardCharsets.UTF_8);
        assertThat(listenerSource).contains("implements ExternalRiskPushExt");
        assertThat(ssoSource).contains("implements AuthProviderExt");
        assertThat(listenerSource + ssoSource).doesNotContain("com.jxrisk.app");
    }

    // ------------------------------------------------------------------ seed

    private void seedMySql() throws Exception {
        execMySql("INSERT INTO sys_date (CUR_DATE, SYSTEM_CODE, CREATE_USER, CREATE_DEPT, CREATE_TIME, "
                        + "UPDATE_USER, UPDATE_TIME) VALUES (?, 'ALL', 'alice', NULL, CURRENT_TIMESTAMP, "
                        + "'alice', CURRENT_TIMESTAMP)",
                java.sql.Timestamp.valueOf(java.time.LocalDate.parse(BIZ_DATE).atStartOfDay()));
        execMySql("INSERT INTO jxu_sys_date (APP_CODE, APP_DATE, CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME) "
                        + "VALUES ('ALL', ?, 'alice', CURRENT_TIMESTAMP, 'alice', CURRENT_TIMESTAMP)",
                java.sql.Timestamp.valueOf(java.time.LocalDate.parse(BIZ_DATE).atStartOfDay()));

        execMySql("INSERT INTO sys_datadict_list (DICT_CODE, ITEM_CODE, ITEM_VALUE, ORDER_NO, DEFAULT_VALUE, "
                        + "CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME) "
                        + "VALUES ('RISK_LEVEL', 'A', '低风险', 1, 'A', 'alice', CURRENT_TIMESTAMP, 'alice', CURRENT_TIMESTAMP), "
                        + "('RISK_LEVEL', 'B', '高风险', 2, NULL, 'alice', CURRENT_TIMESTAMP, 'alice', CURRENT_TIMESTAMP)");
        execMySql("INSERT INTO jxu_datadict_list (DICT_ID, DICT_CODE, ITEM_CODE, ITEM_VALUE, ORDER_NO, DEFAULT_VALUE, "
                        + "CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME) "
                        + "VALUES ('1', 'JXU_FLAG', 'Y', '是', 1, 'Y', 'alice', CURRENT_TIMESTAMP, 'alice', CURRENT_TIMESTAMP)");
        execMySql("INSERT INTO tm_sttc_datadict (CLSNO, ITEMCODE, ORDERNO, CNNAME, DEFAULTVALUE, TM_FLAG, EFFECTFLAG) "
                        + "VALUES ('UPMS_SEX', 'M', 1, '男', 'M', 'E', 'E')");

        execMySql("INSERT INTO li_isup_indicator (IND_ID, IND_NAME, IND_TYPE, EXPR, SUP_TYPE, IS_ENABLED, "
                        + "WARN_COND, CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME) "
                        + "VALUES ('IND_R001', '单一客户集中度', 'RATIO', 'SUM(A)/SUM(B)', 'INTERNAL', '是', "
                        + "'0.10', 'alice', CURRENT_TIMESTAMP, 'alice', CURRENT_TIMESTAMP)");
        execMySql("INSERT INTO tm_custom_template (ID, TEMPLATE_NAME, TEMPLATE_TYPE, TEMPLATE_PURPOSE, "
                        + "TEMPLATE_STR, VERSION, TM_CREATER, TM_CREATETIME, TM_UPDATER, TM_UPDATETIME) "
                        + "VALUES ('TPL1', '月报模板', 'MONTHLY', 'REPORT', '<div>report</div>', 1, "
                        + "'alice', '2026-12-30 10:00:00', 'alice', '2026-12-30 10:00:00')");
        execMySql("INSERT INTO dm_semantic_view (view_code, view_name, description, datasource, table_name, "
                        + "default_sort, required_permission, export_enabled, status, version_no, base_filter, "
                        + "created_by, updated_by) "
                        + "VALUES ('v_test_kpi', '测试指标视图', '配置包测试视图', 'mysql', 'semantic_employee', "
                        + "'ID ASC', NULL, 1, 'ACTIVE', 1, NULL, 'alice', 'alice')");
        execMySql("INSERT INTO dm_semantic_field (view_code, field_code, physical_column, display_name, "
                        + "field_type, aggregate_expr, dict_code, filterable, scale_no, column_width, sort_no, "
                        + "created_by, updated_by) "
                        + "VALUES ('v_test_kpi', 'ID', 'ID', '编号', 'STRING', NULL, NULL, 1, 0, 120, 10, 'alice', 'alice'), "
                        + "('v_test_kpi', 'SALARY', 'SALARY', '薪资', 'DECIMAL', NULL, NULL, 1, 2, 120, 20, 'alice', 'alice')");
    }

    private void seedClickHouse() throws Exception {
        execCk("INSERT INTO dwd_ptl_info (PORT_ID, PORT_NAME, START_DATE, END_DATE, _sign) "
                + "VALUES ('P1', '组合一', DATE '2020-01-01', NULL, 1), "
                + "('P2', '组合二', DATE '2020-01-01', NULL, 1)");
        execCk("INSERT INTO dwd_val_detail (SEC_ID, PORT_ID, VALID_DATE, FULL_MV, _sign) "
                + "VALUES ('S0', 'P1', DATE '" + PREV_DATE + "', 100.00, 1), "
                + "('S1', 'P1', DATE '" + BIZ_DATE + "', 10.00, 1), "
                + "('S2', 'P1', DATE '" + BIZ_DATE + "', 20.00, 1)");
    }

    // ------------------------------------------------------------------ helpers

    private static JsonNode findRule(JsonNode rules, String ruleType) {
        if (rules == null || !rules.isArray()) {
            return null;
        }
        for (JsonNode rule : rules) {
            if (rule.path("ruleType").asText().equals(ruleType)) {
                return rule;
            }
        }
        return null;
    }

    private static String checksumOf(JsonNode payload) throws Exception {
        Object raw = MAPPER.convertValue(payload, Object.class);
        String canonical = CANONICAL_MAPPER.writeValueAsString(raw);
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] hash = digest.digest(canonical.getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder();
        for (byte value : hash) {
            hex.append(String.format("%02x", value));
        }
        return hex.toString();
    }

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + token)
                .GET().build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> postJson(String path, Object body) throws Exception {
        String json = MAPPER.writeValueAsString(body == null ? Map.of() : body);
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + token)
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private static java.nio.file.Path resolveRepoRoot() {
        java.nio.file.Path current = java.nio.file.Path.of(System.getProperty("user.dir")).toAbsolutePath();
        java.nio.file.Path candidate = current;
        for (int i = 0; i < 4; i++) {
            if (java.nio.file.Files.exists(candidate.resolve("datamid-spi").resolve("pom.xml"))) {
                return candidate;
            }
            candidate = candidate.getParent();
            if (candidate == null) {
                break;
            }
        }
        return current;
    }

    private static void initializeMySqlDatabase() {
        try (Connection conn = DriverManager.getConnection(JDBC_URL, "sa", "");
             Statement st = conn.createStatement()) {
            for (String ddl : mysqlDdl()) {
                st.execute(ddl);
            }
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize delivery kit MySQL test database", ex);
        }
    }

    private static void initializeClickHouseDatabase() {
        try (Connection conn = DriverManager.getConnection(CK_JDBC_URL, "sa", "");
             Statement st = conn.createStatement()) {
            st.execute("CREATE TABLE dwd_ptl_info (PORT_ID VARCHAR(64), PORT_NAME VARCHAR(200), "
                    + "START_DATE DATE, END_DATE DATE, _sign INT DEFAULT 1)");
            st.execute("CREATE TABLE dwd_val_detail (SEC_ID VARCHAR(64), PORT_ID VARCHAR(64), "
                    + "VALID_DATE DATE, FULL_MV DECIMAL(30,4), _sign INT DEFAULT 1)");
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize delivery kit ClickHouse test database", ex);
        }
    }

    private static List<String> mysqlDdl() {
        return List.of(
                "CREATE TABLE sys_dq_rule (id BIGINT AUTO_INCREMENT PRIMARY KEY, rule_code VARCHAR(64) NOT NULL, "
                        + "rule_name VARCHAR(128), rule_type VARCHAR(64) NOT NULL, target_table VARCHAR(128), "
                        + "target_column VARCHAR(128), threshold DECIMAL(18,6), params_json CLOB, "
                        + "severity VARCHAR(16), enabled TINYINT DEFAULT 1, created_by VARCHAR(64), "
                        + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, updated_by VARCHAR(64), "
                        + "updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, deleted TINYINT DEFAULT 0)",
                "CREATE TABLE sys_dq_run_log (id BIGINT AUTO_INCREMENT PRIMARY KEY, run_id VARCHAR(64) NOT NULL, "
                        + "rule_id BIGINT, rule_code VARCHAR(64) NOT NULL, rule_name VARCHAR(128), "
                        + "rule_type VARCHAR(64), biz_date DATE NOT NULL, status VARCHAR(16) NOT NULL, "
                        + "checked_count BIGINT DEFAULT 0, failed_count BIGINT DEFAULT 0, detail_json CLOB, "
                        + "duration_ms BIGINT DEFAULT 0, trigger_type VARCHAR(16), run_by VARCHAR(64), "
                        + "started_at TIMESTAMP, finished_at TIMESTAMP, created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)",
                "CREATE TABLE sys_config_pack_history (id BIGINT AUTO_INCREMENT PRIMARY KEY, "
                        + "pack_name VARCHAR(128), schema_version VARCHAR(32), checksum VARCHAR(64), "
                        + "operation VARCHAR(16) NOT NULL, status VARCHAR(16), summary_json CLOB, "
                        + "pack_json CLOB, snapshot_json CLOB, operated_by VARCHAR(64), "
                        + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, rolled_back TINYINT DEFAULT 0, "
                        + "rolled_back_at TIMESTAMP, rollback_of_history_id BIGINT)",
                "CREATE TABLE sys_datadict_list (DICT_CODE VARCHAR(50) NOT NULL, ITEM_CODE VARCHAR(50) NOT NULL, "
                        + "ITEM_VALUE VARCHAR(200) NOT NULL, ORDER_NO INT NOT NULL, DEFAULT_VALUE VARCHAR(50), "
                        + "CREATE_USER VARCHAR(20) NOT NULL, CREATE_DEPT VARCHAR(32), CREATE_TIME TIMESTAMP NOT NULL, "
                        + "UPDATE_USER VARCHAR(20) NOT NULL, UPDATE_TIME TIMESTAMP NOT NULL, "
                        + "PRIMARY KEY (DICT_CODE, ITEM_CODE))",
                "CREATE TABLE tm_sttc_datadict (CLSNO VARCHAR(64) NOT NULL, ITEMCODE VARCHAR(64) NOT NULL, "
                        + "ORDERNO INT, CNNAME VARCHAR(256), DEFAULTVALUE VARCHAR(64), TM_FLAG VARCHAR(2), "
                        + "EFFECTFLAG VARCHAR(2), PRIMARY KEY (CLSNO, ITEMCODE))",
                "CREATE TABLE jxu_datadict_list (DICT_ID VARCHAR(50) PRIMARY KEY, DICT_CODE VARCHAR(50) NOT NULL, "
                        + "ITEM_CODE VARCHAR(50) NOT NULL, ITEM_VALUE VARCHAR(200) NOT NULL, ORDER_NO INT NOT NULL, "
                        + "DEFAULT_VALUE VARCHAR(100), CREATE_USER VARCHAR(50) NOT NULL, CREATE_TIME TIMESTAMP NOT NULL, "
                        + "UPDATE_USER VARCHAR(50) NOT NULL, UPDATE_TIME TIMESTAMP NOT NULL)",
                "CREATE TABLE li_isup_indicator (IND_ID VARCHAR(32) PRIMARY KEY, IND_NAME VARCHAR(200), "
                        + "IND_TYPE VARCHAR(50), EXPR CLOB, SUP_TYPE VARCHAR(50), IS_ENABLED VARCHAR(50), "
                        + "WARN_COND CLOB, CREATE_USER VARCHAR(20), CREATE_TIME TIMESTAMP, "
                        + "UPDATE_USER VARCHAR(20), UPDATE_TIME TIMESTAMP)",
                "CREATE TABLE tm_custom_template (ID VARCHAR(32) PRIMARY KEY, TEMPLATE_NAME VARCHAR(64), "
                        + "TEMPLATE_TYPE VARCHAR(64) NOT NULL, TEMPLATE_PURPOSE VARCHAR(64) NOT NULL, "
                        + "TEMPLATE_STR CLOB, VERSION BIGINT NOT NULL, TM_CREATER VARCHAR(32) NOT NULL, "
                        + "TM_CREATETIME VARCHAR(20), TM_UPDATER VARCHAR(32), TM_UPDATETIME VARCHAR(20))",
                "CREATE TABLE dm_semantic_view (id BIGINT AUTO_INCREMENT PRIMARY KEY, "
                        + "view_code VARCHAR(64) NOT NULL, view_name VARCHAR(128) NOT NULL, "
                        + "description VARCHAR(500), datasource VARCHAR(16) NOT NULL, table_name VARCHAR(128) NOT NULL, "
                        + "default_sort VARCHAR(255), required_permission VARCHAR(128), "
                        + "export_enabled TINYINT NOT NULL DEFAULT 1, status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE', "
                        + "version_no INT NOT NULL DEFAULT 1, base_filter VARCHAR(500), "
                        + "created_by VARCHAR(64) NOT NULL DEFAULT 'system', "
                        + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, "
                        + "updated_by VARCHAR(64) NOT NULL DEFAULT 'system', "
                        + "updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, "
                        + "deleted TINYINT NOT NULL DEFAULT 0)",
                "CREATE TABLE dm_semantic_field (id BIGINT AUTO_INCREMENT PRIMARY KEY, "
                        + "view_code VARCHAR(64) NOT NULL, field_code VARCHAR(64) NOT NULL, "
                        + "physical_column VARCHAR(128) NOT NULL, display_name VARCHAR(128) NOT NULL, "
                        + "field_type VARCHAR(16) NOT NULL, aggregate_expr VARCHAR(255), dict_code VARCHAR(128), "
                        + "filterable TINYINT NOT NULL DEFAULT 1, scale_no INT NOT NULL DEFAULT 2, "
                        + "column_width INT NOT NULL DEFAULT 120, sort_no INT NOT NULL DEFAULT 0, "
                        + "created_by VARCHAR(64) NOT NULL DEFAULT 'system', "
                        + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, "
                        + "updated_by VARCHAR(64) NOT NULL DEFAULT 'system', "
                        + "updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP)",
                "CREATE TABLE sys_date (CUR_DATE TIMESTAMP NOT NULL, SYSTEM_CODE VARCHAR(50) NOT NULL, "
                        + "CREATE_USER VARCHAR(20) NOT NULL, CREATE_DEPT VARCHAR(32), "
                        + "CREATE_TIME TIMESTAMP NOT NULL, UPDATE_USER VARCHAR(20) NOT NULL, "
                        + "UPDATE_TIME TIMESTAMP NOT NULL, PRIMARY KEY (CUR_DATE, SYSTEM_CODE))",
                "CREATE TABLE jxu_sys_date (APP_CODE VARCHAR(32) PRIMARY KEY, APP_DATE TIMESTAMP, "
                        + "CREATE_USER VARCHAR(20), CREATE_TIME TIMESTAMP, UPDATE_USER VARCHAR(20), "
                        + "UPDATE_TIME TIMESTAMP)");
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

    private static long queryMySqlLong(String sql, Object... params) throws Exception {
        try (Connection conn = DriverManager.getConnection(JDBC_URL, "sa", "");
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                assertThat(rs.next()).isTrue();
                return rs.getLong(1);
            }
        }
    }

    private static String queryMySqlString(String sql, Object... params) throws Exception {
        try (Connection conn = DriverManager.getConnection(JDBC_URL, "sa", "");
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                assertThat(rs.next()).isTrue();
                return rs.getString(1);
            }
        }
    }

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
}
