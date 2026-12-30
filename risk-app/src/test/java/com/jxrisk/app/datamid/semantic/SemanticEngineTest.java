package com.jxrisk.app.datamid.semantic;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxdatamid.plugin.dialect.clickhouse.ClickHouseCollapseWriter;
import com.jxdatamid.spi.dialect.DataSourceDialectSpi;
import com.jxdatamid.spi.infra.ResultCacheSpi;
import com.jxrisk.app.platform.auth.JwtTokenProvider;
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
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(SemanticEngineTest.SemanticTestConfig.class)
class SemanticEngineTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String RANDOM = UUID.randomUUID().toString().replace("-", "");
    private static final String JDBC_URL = "jdbc:h2:mem:semantic_" + RANDOM + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final String CK_JDBC_URL = "jdbc:h2:mem:semantic_ck_" + RANDOM + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final List<String> PERMISSIONS = List.of(
            "datamid:semantic:write", "semantic:test:view");
    private static final List<String> NO_VIEW_PERMISSION = List.of("datamid:semantic:write");

    static {
        initializeDatabase();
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
        registry.add("jxdatamid.plugin-dir", () -> "./target/semantic-test-empty-plugins");
    }

    @LocalServerPort
    private int port;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private ResultCacheSpi resultCache;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3)).build();

    private String token;
    private String noViewPermissionToken;

    @BeforeEach
    void setUp() throws Exception {
        token = jwtTokenProvider.generateAccessToken("alice", "ORG-ROOT", "N", PERMISSIONS);
        noViewPermissionToken = jwtTokenProvider.generateAccessToken(
                "bob", "ORG-ROOT", "N", NO_VIEW_PERMISSION);
        resultCache.evictByNamespace("default");
        for (String table : List.of("dm_semantic_field", "dm_semantic_view",
                "export_task", "user_download_task", "semantic_employee", "sys_datadict_list")) {
            execMySql("DELETE FROM " + table);
        }
        execMySql("INSERT INTO sys_datadict_list (DICT_CODE, ITEM_CODE, ITEM_VALUE, ORDER_NO, DEFAULT_VALUE) VALUES "
                + "('EMP_STATUS', 'ACTIVE', '在职', 1, '1'), "
                + "('EMP_STATUS', 'LEAVE', '离职', 2, NULL)");
        execMySql("INSERT INTO semantic_employee (ID, NAME, DEPT, STATUS, SALARY, HIRE_DATE) VALUES "
                + "('E1', 'Alice', '研发', 'ACTIVE', 12000.5, DATE '2024-01-15'), "
                + "('E2', 'Bob', '研发', 'LEAVE', 9000.0, DATE '2023-05-01'), "
                + "('E3', 'Carol', '产品', 'ACTIVE', 15000.25, DATE '2025-03-10'), "
                + "('E4', 'Dave', '财务', 'ACTIVE', 8000.0, DATE '2022-11-20')");
    }

    @Test
    void t4a_2_01_registerQueryFilterDictTranslateFormatAndExport() throws Exception {
        HttpResponse<String> created = postJson("/api/v1/datamid/semantic/views",
                employeeView("v_employee_semantic", "semantic:test:view"), token);
        assertThat(created.statusCode()).as(created.body()).isEqualTo(200);
        JsonNode createdData = MAPPER.readTree(created.body()).get("data");
        assertThat(createdData.get("viewCode").asText()).isEqualTo("v_employee_semantic");
        assertThat(createdData.get("fields").size()).isEqualTo(6);

        Map<String, Object> query = new LinkedHashMap<>();
        query.put("filters", List.of(
                Map.of("field", "DEPT", "operator", "IN", "value", List.of("研发", "产品")),
                Map.of("field", "STATUS", "operator", "=", "value", "ACTIVE")));
        query.put("sorts", List.of(Map.of("field", "SALARY", "direction", "DESC")));
        query.put("pageNo", 1);
        query.put("pageSize", 1);
        HttpResponse<String> queried = postJson(
                "/api/v1/datamid/semantic/views/v_employee_semantic/query", query, token);
        assertThat(queried.statusCode()).as(queried.body()).isEqualTo(200);
        JsonNode data = MAPPER.readTree(queried.body()).get("data");
        assertThat(data.get("total").asLong()).isEqualTo(2L);
        assertThat(data.get("pageNo").asInt()).isEqualTo(1);
        assertThat(data.get("pageSize").asInt()).isEqualTo(1);
        assertThat(data.get("hasMore").asBoolean()).isTrue();
        assertThat(data.get("items").size()).isEqualTo(1);
        JsonNode first = data.get("items").get(0);
        assertThat(first.get("ID").asText()).isEqualTo("E3");
        assertThat(first.get("NAME").asText()).isEqualTo("Carol");
        assertThat(first.get("STATUS").asText()).isEqualTo("ACTIVE");
        assertThat(first.get("STATUSLabel").asText()).isEqualTo("在职");
        assertThat(first.get("SALARY").decimalValue()).isEqualByComparingTo("15000.25");
        assertThat(first.get("HIRE_DATE").asText()).isEqualTo("2025-03-10");
        assertThat(data.get("columns").size()).isEqualTo(6);
        assertThat(data.get("columns").get(3).get("label").asText()).isEqualTo("状态");
        assertThat(data.get("columns").get(3).get("dictCode").asText()).isEqualTo("sys:EMP_STATUS");

        Map<String, Object> exportBody = new LinkedHashMap<>();
        exportBody.put("filters", List.of(
                Map.of("field", "DEPT", "operator", "=", "value", "研发")));
        exportBody.put("fileType", "CSV");
        exportBody.put("exportName", "员工视图导出");
        HttpResponse<String> exported = postJson(
                "/api/v1/datamid/semantic/views/v_employee_semantic/export", exportBody, token);
        assertThat(exported.statusCode()).as(exported.body()).isEqualTo(200);
        JsonNode receipt = MAPPER.readTree(exported.body()).get("data");
        String taskId = receipt.get("taskId").asText();
        assertThat(taskId).startsWith("semx-");
        assertThat(receipt.get("state").asText()).isEqualTo("QUEUED");
        assertThat(queryMySqlInt("SELECT COUNT(*) FROM export_task WHERE TASK_ID = ? "
                + "AND FUNCTION_CODE = 'SEMANTIC_VIEW_EXPORT'", taskId)).isEqualTo(1);
        String resultFile = queryMySqlString(
                "SELECT REUSLT_FILE FROM export_task WHERE TASK_ID = ?", taskId);
        assertThat(resultFile).isNotBlank();
        Path file = Path.of(resultFile);
        assertThat(Files.isRegularFile(file)).isTrue();
        String content = Files.readString(file, StandardCharsets.UTF_8);
        assertThat(content).contains("姓名", "部门", "在职", "离职", "研发", "Alice", "Bob");
        assertThat(content).doesNotContain("Carol");
    }

    @Test
    void t4a_2_02_illegalColumnInFiltersOrSortsRejectedWith10001() throws Exception {
        HttpResponse<String> created = postJson("/api/v1/datamid/semantic/views",
                employeeView("v_employee_guard", "semantic:test:view"), token);
        assertThat(created.statusCode()).as(created.body()).isEqualTo(200);

        Map<String, Object> badFilter = new LinkedHashMap<>();
        badFilter.put("filters", List.of(
                Map.of("field", "1=1; DROP TABLE", "operator", "=", "value", "x")));
        HttpResponse<String> filterResp = postJson(
                "/api/v1/datamid/semantic/views/v_employee_guard/query", badFilter, token);
        assertThat(filterResp.statusCode()).isEqualTo(400);
        assertThat(MAPPER.readTree(filterResp.body()).get("code").asText()).isEqualTo("10001");

        Map<String, Object> badSort = new LinkedHashMap<>();
        badSort.put("sorts", List.of(
                Map.of("field", "SALARY", "direction", "DESC; DROP TABLE")));
        HttpResponse<String> sortResp = postJson(
                "/api/v1/datamid/semantic/views/v_employee_guard/query", badSort, token);
        assertThat(sortResp.statusCode()).isEqualTo(400);
        assertThat(MAPPER.readTree(sortResp.body()).get("code").asText()).isEqualTo("10001");

        Map<String, Object> badSortColumn = new LinkedHashMap<>();
        badSortColumn.put("sorts", List.of(
                Map.of("field", "1=1; DROP TABLE", "direction", "ASC")));
        HttpResponse<String> sortColumnResp = postJson(
                "/api/v1/datamid/semantic/views/v_employee_guard/query", badSortColumn, token);
        assertThat(sortColumnResp.statusCode()).isEqualTo(400);
        assertThat(MAPPER.readTree(sortColumnResp.body()).get("code").asText()).isEqualTo("10001");

        Map<String, Object> badMapFilter = new LinkedHashMap<>();
        badMapFilter.put("filters", Map.of("1=1; DROP TABLE", "x"));
        HttpResponse<String> mapFilterResp = postJson(
                "/api/v1/datamid/semantic/views/v_employee_guard/query", badMapFilter, token);
        assertThat(mapFilterResp.statusCode()).isEqualTo(400);
        assertThat(MAPPER.readTree(mapFilterResp.body()).get("code").asText()).isEqualTo("10001");
        assertThat(queryMySqlInt("SELECT COUNT(*) FROM semantic_employee")).isEqualTo(4);
    }

    @Test
    void t4a_2_03_protectedViewWithoutPermissionReturns403() throws Exception {
        HttpResponse<String> created = postJson("/api/v1/datamid/semantic/views",
                employeeView("v_employee_protected", "report:secret:view"), token);
        assertThat(created.statusCode()).as(created.body()).isEqualTo(200);

        HttpResponse<String> denied = postJson(
                "/api/v1/datamid/semantic/views/v_employee_protected/query",
                Map.of("pageNo", 1, "pageSize", 10), noViewPermissionToken);
        assertThat(denied.statusCode()).as(denied.body()).isEqualTo(403);
        assertThat(MAPPER.readTree(denied.body()).get("code").asText()).isEqualTo("70003");

        HttpResponse<String> allowed = postJson(
                "/api/v1/datamid/semantic/views/v_employee_protected/query",
                Map.of("pageNo", 1, "pageSize", 10),
                jwtTokenProvider.generateAccessToken("carol", "ORG-ROOT", "N",
                        List.of("report:secret:view")));
        assertThat(allowed.statusCode()).as(allowed.body()).isEqualTo(200);
        assertThat(MAPPER.readTree(allowed.body()).get("data").get("total").asLong()).isEqualTo(4L);
    }

    private static Map<String, Object> employeeView(String viewCode, String requiredPermission) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("viewCode", viewCode);
        view.put("viewName", "员工语义视图");
        view.put("description", "测试用声明式语义视图");
        view.put("datasource", "mysql");
        view.put("tableName", "semantic_employee");
        view.put("defaultSort", "HIRE_DATE DESC, ID ASC");
        view.put("requiredPermission", requiredPermission);
        view.put("exportEnabled", true);
        view.put("status", "ACTIVE");
        view.put("fields", List.of(
                Map.of("fieldCode", "ID", "physicalColumn", "ID", "displayName", "编号",
                        "fieldType", "STRING", "filterable", true, "scaleNo", 0, "columnWidth", 80, "sortNo", 1),
                Map.of("fieldCode", "NAME", "physicalColumn", "NAME", "displayName", "姓名",
                        "fieldType", "STRING", "filterable", true, "columnWidth", 100, "sortNo", 2),
                Map.of("fieldCode", "DEPT", "physicalColumn", "DEPT", "displayName", "部门",
                        "fieldType", "STRING", "filterable", true, "columnWidth", 100, "sortNo", 3),
                Map.of("fieldCode", "STATUS", "physicalColumn", "STATUS", "displayName", "状态",
                        "fieldType", "ENUM", "dictCode", "sys:EMP_STATUS", "filterable", true,
                        "columnWidth", 100, "sortNo", 4),
                Map.of("fieldCode", "SALARY", "physicalColumn", "SALARY", "displayName", "薪资",
                        "fieldType", "DECIMAL", "scale", 2, "filterable", true, "columnWidth", 120, "sortNo", 5),
                Map.of("fieldCode", "HIRE_DATE", "physicalColumn", "HIRE_DATE", "displayName", "入职日期",
                        "fieldType", "DATE", "filterable", true, "columnWidth", 120, "sortNo", 6)));
        return view;
    }

    private HttpResponse<String> postJson(String path, Object body, String bearerToken) throws Exception {
        String json = MAPPER.writeValueAsString(body == null ? Map.of() : body);
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + bearerToken)
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private static void initializeDatabase() {
        try (Connection conn = DriverManager.getConnection(JDBC_URL, "sa", "");
             Statement st = conn.createStatement()) {
            st.execute("CREATE TABLE dm_semantic_view ("
                    + "id BIGINT AUTO_INCREMENT PRIMARY KEY, view_code VARCHAR(64) NOT NULL, "
                    + "view_name VARCHAR(128) NOT NULL, description VARCHAR(500), datasource VARCHAR(16) NOT NULL, "
                    + "table_name VARCHAR(128) NOT NULL, default_sort VARCHAR(255), "
                    + "required_permission VARCHAR(128), export_enabled TINYINT NOT NULL DEFAULT 1, "
                    + "status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE', version_no INT NOT NULL DEFAULT 1, "
                    + "base_filter VARCHAR(500), created_by VARCHAR(64) NOT NULL DEFAULT 'system', "
                    + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, "
                    + "updated_by VARCHAR(64) NOT NULL DEFAULT 'system', "
                    + "updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, "
                    + "deleted TINYINT NOT NULL DEFAULT 0)");
            st.execute("CREATE TABLE dm_semantic_field ("
                    + "id BIGINT AUTO_INCREMENT PRIMARY KEY, view_code VARCHAR(64) NOT NULL, "
                    + "field_code VARCHAR(64) NOT NULL, physical_column VARCHAR(128) NOT NULL, "
                    + "display_name VARCHAR(128) NOT NULL, field_type VARCHAR(16) NOT NULL, "
                    + "aggregate_expr VARCHAR(255), dict_code VARCHAR(128), "
                    + "filterable TINYINT NOT NULL DEFAULT 1, scale_no INT NOT NULL DEFAULT 2, "
                    + "column_width INT NOT NULL DEFAULT 120, sort_no INT NOT NULL DEFAULT 0, "
                    + "created_by VARCHAR(64) NOT NULL DEFAULT 'system', "
                    + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, "
                    + "updated_by VARCHAR(64) NOT NULL DEFAULT 'system', "
                    + "updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP)");
            st.execute("CREATE TABLE sys_datadict_list ("
                    + "DICT_CODE VARCHAR(64) NOT NULL, ITEM_CODE VARCHAR(64) NOT NULL, "
                    + "ITEM_VALUE VARCHAR(200) NOT NULL, ORDER_NO INT NOT NULL, DEFAULT_VALUE VARCHAR(64))");
            st.execute("CREATE TABLE semantic_employee ("
                    + "ID VARCHAR(32) PRIMARY KEY, NAME VARCHAR(64), DEPT VARCHAR(64), "
                    + "STATUS VARCHAR(32), SALARY DECIMAL(18,4), HIRE_DATE DATE)");
            st.execute("CREATE TABLE export_task ("
                    + "TASK_ID VARCHAR(64) PRIMARY KEY, FUNCTION_NAME VARCHAR(128), FUNCTION_CODE VARCHAR(64), "
                    + "USER_ID VARCHAR(64), USER_NAME VARCHAR(128), FILE_TYPE VARCHAR(16), "
                    + "BUSINESS_PARAMS CLOB, VIEW_PARAMS CLOB, PARAM_MD5 VARCHAR(32), STATUS VARCHAR(20), "
                    + "RETRY_COUNT INT DEFAULT 0, REUSLT_FILE VARCHAR(1024), FILE_NAME VARCHAR(512), "
                    + "TOTAL_ROWS BIGINT, CREATED_TIME TIMESTAMP, UPDATE_TIME TIMESTAMP, "
                    + "LOCK_VERSION INT DEFAULT 0, DEL_FLAG TINYINT DEFAULT 0)");
            st.execute("CREATE TABLE user_download_task ("
                    + "REQUEST_ID VARCHAR(64) PRIMARY KEY, USER_ID VARCHAR(64), FILE_NAME VARCHAR(512), "
                    + "FILE_DATA_SIZE INT, TOTAL_DATA_SIZE BIGINT, CURRENT_PROGRESS DECIMAL(30,4), "
                    + "STATUS VARCHAR(32), CREATE_USER VARCHAR(64), CREATE_DEPT VARCHAR(64), "
                    + "CREATE_TIME TIMESTAMP, UPDATE_USER VARCHAR(64), UPDATE_TIME TIMESTAMP)");
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize semantic engine test database", ex);
        }
    }

    private static void execMySql(String sql, Object... params) throws Exception {
        try (Connection conn = DriverManager.getConnection(JDBC_URL, "sa", "");
             java.sql.PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            ps.executeUpdate();
        }
    }

    private static int queryMySqlInt(String sql, Object... params) throws Exception {
        try (Connection conn = DriverManager.getConnection(JDBC_URL, "sa", "");
             java.sql.PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            try (java.sql.ResultSet rs = ps.executeQuery()) {
                assertThat(rs.next()).isTrue();
                return rs.getInt(1);
            }
        }
    }

    private static String queryMySqlString(String sql, Object... params) throws Exception {
        try (Connection conn = DriverManager.getConnection(JDBC_URL, "sa", "");
             java.sql.PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            try (java.sql.ResultSet rs = ps.executeQuery()) {
                assertThat(rs.next()).isTrue();
                return rs.getString(1);
            }
        }
    }

    @TestConfiguration
    static class SemanticTestConfig {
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
