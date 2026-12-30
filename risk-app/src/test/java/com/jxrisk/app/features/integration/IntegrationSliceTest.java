package com.jxrisk.app.features.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxdatamid.plugin.dialect.clickhouse.ClickHouseCollapseWriter;
import com.jxdatamid.spi.dialect.DataSourceDialectSpi;
import com.jxrisk.app.features.integration.export.UnifiedExportController;
import com.jxrisk.app.features.integration.export.UnifiedExportService;
import com.jxrisk.app.features.integration.portimport.PortfolioImportService;
import com.jxrisk.app.platform.auth.JwtTokenProvider;
import com.jxrisk.app.platform.cache.CacheInvalidationService;
import com.jxrisk.app.platform.export.StreamExportWriter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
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

import java.io.ByteArrayOutputStream;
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
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(IntegrationSliceTest.ClickHouseTestConfig.class)
class IntegrationSliceTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String RANDOM = UUID.randomUUID().toString().replace("-", "");
    private static final String JDBC_URL = "jdbc:h2:mem:integration_" + RANDOM + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final String CK_JDBC_URL = "jdbc:h2:mem:integration_ck_" + RANDOM + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final List<String> PERMISSIONS = List.of(
            "integration:import", "integration:export", "md:portfolio:write", "md:portfolio:view");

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
    private UnifiedExportService unifiedExportService;

    @Autowired
    private ClickHouseTestConfig.CapturingCollapseWriter collapseWriter;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3)).build();

    private String token;

    @BeforeEach
    void setUp() throws Exception {
        token = jwtTokenProvider.generateAccessToken("alice", "ORG-ROOT", "N", PERMISSIONS);
        cacheInvalidationService.clearHistory();
        collapseWriter.clear();
        for (String table : List.of("export_task", "user_download_task", "jx_acl_task",
                "jx_acl_idempotency", "cjc_view", "jx_acl_cache_invalidation_log")) {
            execMySql("DELETE FROM " + table);
        }
    }

    @Test
    void t3a_4_01_validPortfolioExcelImportsThroughMasterdataCommandAndPublishesEvent() throws Exception {
        HttpResponse<byte[]> anonymousTemplate = httpGetBytes("/api/v1/integration/portfolios/import-template", null);
        assertThat(anonymousTemplate.statusCode()).isEqualTo(401);

        HttpResponse<byte[]> template = httpGetBytes("/api/v1/integration/portfolios/import-template", token);
        assertThat(template.statusCode()).isEqualTo(200);
        assertThat(template.headers().firstValue("Content-Type").orElse(""))
                .contains("spreadsheetml.sheet");
        assertThat(template.body()).isNotEmpty();
        assertThat(template.body()[0]).isEqualTo((byte) 'P');
        assertThat(template.body()[1]).isEqualTo((byte) 'K');

        byte[] excel = workbookBytes(PortfolioImportService.TEMPLATE_HEADERS, List.of(List.of(
                "PTL_IMP_1", "导入组合", "专户", "固收", "CNY", "PR2", "alice",
                "2026-12-29", "2029-12-29", "机构A,机构B", "上海,北京", "1000000.50")));
        HttpResponse<String> response = upload("/api/v1/integration/portfolios/import",
                "portfolios.xlsx", excel, token);
        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode body = MAPPER.readTree(response.body());
        assertThat(body.get("code").asText()).isEqualTo("0");
        JsonNode data = body.get("data");
        assertThat(data.get("success").asBoolean()).isTrue();
        assertThat(data.get("totalRows").asInt()).isEqualTo(1);
        assertThat(data.get("successRows").asInt()).isEqualTo(1);
        assertThat(data.get("importedPortIds").get(0).asText()).isEqualTo("PTL_IMP_1");

        DataSourceDialectSpi.BatchWritePlan plan = collapseWriter.latest("dwd_ptl_info").orElseThrow();
        Map<String, Object> row = plan.rows().get(0);
        assertThat(row.get("PORT_ID")).isEqualTo("PTL_IMP_1");
        assertThat(row.get("PORT_NAME")).isEqualTo("导入组合");
        assertThat(row.get("AGENCY")).isInstanceOf(String[].class);
        assertThat((String[]) row.get("AGENCY")).containsExactly("机构A", "机构B");
        assertThat((String[]) row.get("SALEAREA")).containsExactly("上海", "北京");
        assertThat((BigDecimal) row.get("INIT_NET_ASSET")).isEqualByComparingTo("1000000.50");
        assertThat(row.get("START_DATE").toString()).isEqualTo("2026-12-29");
        assertThat(row.get("CREATE_USER")).isEqualTo("alice");

        assertThat(cacheInvalidationService.getHistory())
                .anyMatch(r -> "MASTERDATA_IMPORT_COMPLETED".equals(r.eventType())
                        && "L1".equals(r.level())
                        && r.bizDates().contains("2026-12-29"));
        assertThat(queryMySqlInt("SELECT COUNT(*) FROM jx_acl_cache_invalidation_log "
                + "WHERE event_type = 'MASTERDATA_IMPORT_COMPLETED'")).isGreaterThanOrEqualTo(1);
    }

    @Test
    void t3a_4_02_invalidExcelReturns65001WithRowDetailsAndNoWrites() throws Exception {
        byte[] invalidExcel = workbookBytes(PortfolioImportService.TEMPLATE_HEADERS, List.of(
                List.of("PTL_BAD_1", "非法日期组合", "专户", "固收", "CNY", "PR2", "alice",
                        "2026-13-99", "2029-12-29", "", "", "100"),
                List.of("PTL_BAD_2", "", "专户", "固收", "CNY", "PR2", "alice",
                        "2026-12-29", "2029-12-29", "", "", "100")));
        HttpResponse<String> response = upload("/api/v1/integration/portfolios/import",
                "bad.xlsx", invalidExcel, token);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(400);
        JsonNode body = MAPPER.readTree(response.body());
        assertThat(body.get("code").asText()).isEqualTo("65001");
        JsonNode data = body.get("data");
        assertThat(data.get("success").asBoolean()).isFalse();
        assertThat(data.get("successRows").asInt()).isZero();
        JsonNode errors = data.get("errors");
        boolean dateError = false;
        boolean nameError = false;
        for (JsonNode error : errors) {
            if (error.get("rowNo").asInt() == 2 && "START_DATE".equals(error.get("field").asText())
                    && error.get("reason").asText().contains("日期")) {
                dateError = true;
            }
            if (error.get("rowNo").asInt() == 3 && "PORT_NAME".equals(error.get("field").asText())) {
                nameError = true;
            }
        }
        assertThat(dateError).as("invalid date error on row 2 START_DATE").isTrue();
        assertThat(nameError).as("missing required PORT_NAME on row 3").isTrue();
        assertThat(body.get("details").size()).isGreaterThanOrEqualTo(2);
        assertThat(collapseWriter.latest("dwd_ptl_info")).isEmpty();

        List<String> missingHeaderColumns = PortfolioImportService.TEMPLATE_HEADERS.stream()
                .filter(header -> !"产品名称".equals(header))
                .toList();
        byte[] missingHeaderExcel = workbookBytes(missingHeaderColumns, List.of(List.of(
                "PTL_BAD_3", "专户", "固收", "CNY", "PR2", "alice",
                "2026-12-29", "2029-12-29", "", "", "100")));
        HttpResponse<String> missingHeaderResponse = upload("/api/v1/integration/portfolios/import",
                "missing-header.xlsx", missingHeaderExcel, token);
        assertThat(missingHeaderResponse.statusCode()).isEqualTo(400);
        JsonNode missingBody = MAPPER.readTree(missingHeaderResponse.body());
        assertThat(missingBody.get("code").asText()).isEqualTo("65001");
        boolean headerError = false;
        for (JsonNode error : missingBody.get("data").get("errors")) {
            if (error.get("rowNo").asInt() == 1 && "PORT_NAME".equals(error.get("field").asText())) {
                headerError = true;
            }
        }
        assertThat(headerError).as("missing required header PORT_NAME at row 1").isTrue();
        assertThat(collapseWriter.latest("dwd_ptl_info")).isEmpty();
    }

    @Test
    void t3a_4_03_pyExportAndItbExportWriteTasksAndAreQueryableInDownloadCenter(@TempDir Path tempDir)
            throws Exception {
        execMySql("INSERT INTO cjc_view (SEQ_NO, VIEW_NAME, VIEW_PARAMS) "
                + "VALUES ('V1', 'PY_EXPORT_TEST', '{\"appType\":\"JAVA\"}')");
        execMySql("INSERT INTO cjc_view (SEQ_NO, VIEW_NAME, VIEW_PARAMS) "
                + "VALUES ('V2', 'ITB_DOWNLOAD_RANK_API', '{\"appType\":\"JAVA\"}')");

        Map<String, Object> pyBody = new LinkedHashMap<>();
        pyBody.put("resource", "PY_EXPORT_TEST");
        pyBody.put("paramMaps", Map.of("port_id", "PTL_1", "is_async_export", true));
        pyBody.put("param", Map.of());
        pyBody.put("fileType", "CSV");
        pyBody.put("exportName", "产品总览导出");
        pyBody.put("columns", List.of(Map.of("key", "port_name", "title", "组合名称")));
        HttpResponse<String> pyResponse = postJson("/api/v1/integration/exports/py", pyBody, token);
        assertThat(pyResponse.statusCode()).isEqualTo(200);
        JsonNode pyData = MAPPER.readTree(pyResponse.body()).get("data");
        assertThat(pyData.get("state").asText()).isEqualTo("QUEUED");
        String pyTaskId = pyData.get("taskId").asText();
        assertThat(pyTaskId).startsWith("exp-");

        String expectedResult = "exports/" + pyTaskId + ".csv";
        Map<String, Object> taskRow = queryMySqlRow(
                "SELECT REUSLT_FILE, FILE_NAME, USER_ID, FILE_TYPE FROM export_task WHERE TASK_ID = ?",
                pyTaskId);
        assertThat(taskRow.get("REUSLT_FILE")).isEqualTo(expectedResult);
        assertThat(taskRow.get("FILE_NAME")).isEqualTo("产品总览导出.csv");
        assertThat(taskRow.get("USER_ID")).isEqualTo("alice");
        assertThat(taskRow.get("FILE_TYPE")).isEqualTo("CSV");
        assertThat(queryMySqlString("SELECT USER_ID FROM user_download_task WHERE REQUEST_ID = ?",
                pyTaskId)).isEqualTo("alice");
        assertThat(queryMySqlString("SELECT FILE_NAME FROM user_download_task WHERE REQUEST_ID = ?",
                pyTaskId)).isEqualTo("产品总览导出.csv");

        HttpResponse<String> downloads = get("/api/v1/platform/downloads?page=1&pageSize=20", token);
        assertThat(downloads.statusCode()).isEqualTo(200);
        JsonNode records = MAPPER.readTree(downloads.body()).get("data").get("items");
        boolean foundInCenter = false;
        for (JsonNode record : records) {
            if (pyTaskId.equals(record.get("taskId").asText())
                    && "EXPORT".equals(record.get("taskType").asText())
                    && expectedResult.equals(record.get("resultFile").asText())) {
                foundInCenter = true;
            }
        }
        assertThat(foundInCenter).as("export task visible in download center with REUSLT_FILE").isTrue();

        Map<String, Object> itbBody = new LinkedHashMap<>();
        itbBody.put("exportType", "RANK");
        itbBody.put("paramMaps", Map.of("base_date", "2026-12-29"));
        itbBody.put("fileType", "XLSX");
        itbBody.put("exportName", "同业排名导出");
        HttpResponse<String> itbResponse = postJson("/api/v1/integration/exports/itb", itbBody, token);
        assertThat(itbResponse.statusCode()).isEqualTo(200);
        JsonNode itbData = MAPPER.readTree(itbResponse.body()).get("data");
        assertThat(itbData.get("state").asText()).isEqualTo("QUEUED");
        String itbTaskId = itbData.get("taskId").asText();
        assertThat(queryMySqlString("SELECT REUSLT_FILE FROM export_task WHERE TASK_ID = ?", itbTaskId))
                .isEqualTo("exports/" + itbTaskId + ".xlsx");
        String payloadJson = queryMySqlString("SELECT payload_json FROM jx_acl_task WHERE task_id = ?", itbTaskId);
        assertThat(payloadJson).contains("curUser").contains("alice").contains("CUR_USER_ID");

        Path csvFile = tempDir.resolve("result.csv");
        unifiedExportService.writeExportFile(csvFile, "CSV",
                List.of("名称"), List.of(List.of("=SUM(A1:A2)"), List.of("+123"), List.of("正常值")));
        String csv = Files.readString(csvFile, StandardCharsets.UTF_8);
        assertThat(csv).contains("'=SUM(A1:A2)").contains("'+123").contains("正常值");

        execMySql("UPDATE export_task SET REUSLT_FILE = ? WHERE TASK_ID = ?",
                csvFile.toAbsolutePath().toString(), pyTaskId);
        HttpResponse<byte[]> ownDownload = httpGetBytes(
                "/api/v1/integration/exports/" + pyTaskId + "/download", token);
        assertThat(ownDownload.statusCode()).isEqualTo(200);
        assertThat(new String(ownDownload.body(), StandardCharsets.UTF_8)).contains("'=SUM(A1:A2)");
        String bobToken = jwtTokenProvider.generateAccessToken("bob", "ORG-OTHER", "N", PERMISSIONS);
        HttpResponse<byte[]> otherDownload = httpGetBytes(
                "/api/v1/integration/exports/" + pyTaskId + "/download", bobToken);
        assertThat(otherDownload.statusCode()).isEqualTo(403);
        assertThat(MAPPER.readTree(otherDownload.body()).get("code").asText()).isEqualTo("70003");
    }

    @Nested
    @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
            properties = "features.integration.enabled=false")
    @Import(IntegrationSliceTest.ClickHouseTestConfig.class)
    class IntegrationDisabledContextTest {

        @DynamicPropertySource
        static void registerDisabledProperties(DynamicPropertyRegistry registry) {
            applyBaseProperties(registry);
            registry.add("features.integration.enabled", () -> "false");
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
        void t3a_4_04_disabledContextDoesNotRegisterIntegrationBeansOrRoutes() throws Exception {
            assertThat(applicationContext.getBeansOfType(IntegrationModuleConfiguration.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(PortfolioImportService.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(UnifiedExportService.class)).isEmpty();
            assertThat(applicationContext.getBeanNamesForType(UnifiedExportController.class)).isEmpty();

            List<String> patterns = handlerMapping.getHandlerMethods().keySet().stream()
                    .flatMap(info -> info.getPatternValues().stream())
                    .toList();
            assertThat(patterns).noneMatch(pattern -> pattern.startsWith("/api/v1/integration"));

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
            boolean hasIntegration = false;
            boolean hasMasterdata = false;
            for (JsonNode module : modules) {
                if ("integration".equals(module.get("moduleId").asText())) {
                    hasIntegration = true;
                }
                if ("masterdata".equals(module.get("moduleId").asText())) {
                    hasMasterdata = true;
                }
            }
            assertThat(hasIntegration).isFalse();
            assertThat(hasMasterdata).isTrue();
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
        registry.add("jxdatamid.plugin-dir", () -> "./target/integration-test-empty-plugins");
    }

    private static byte[] workbookBytes(List<String> headers, List<List<?>> rows) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        StreamExportWriter.writeXlsx(out, "Sheet1", headers, rows);
        return out.toByteArray();
    }

    private HttpResponse<String> upload(String path, String filename, byte[] content, String bearer)
            throws Exception {
        String boundary = "----JxRiskBoundary" + UUID.randomUUID().toString().replace("-", "");
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        body.write(("--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"file\"; filename=\"" + filename + "\"\r\n"
                + "Content-Type: application/vnd.openxmlformats-officedocument.spreadsheetml.sheet\r\n\r\n")
                .getBytes(StandardCharsets.UTF_8));
        body.write(content);
        body.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .header("Authorization", "Bearer " + bearer)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()))
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> postJson(String path, Object body, String bearer) throws Exception {
        String json = MAPPER.writeValueAsString(body == null ? Map.of() : body);
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + bearer)
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> get(String path, String bearer) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + bearer)
                .GET().build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<byte[]> httpGetBytes(String path, String bearer) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .timeout(Duration.ofSeconds(10))
                .GET();
        if (bearer != null) {
            builder.header("Authorization", "Bearer " + bearer);
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofByteArray());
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
                DataSourceDialectSpi.BatchWritePlan found = null;
                for (DataSourceDialectSpi.BatchWritePlan plan : plans) {
                    if (table.equals(plan.targetTable())) {
                        found = plan;
                    }
                }
                return java.util.Optional.ofNullable(found);
            }

            void clear() {
                plans.clear();
            }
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
            throw new IllegalStateException("Failed to initialize integration test database", ex);
        }
    }

    private static List<String> migrationStatements() throws Exception {
        String script;
        try (var in = IntegrationSliceTest.class.getResourceAsStream(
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
                "CREATE TABLE cjc_view (SEQ_NO VARCHAR(32) PRIMARY KEY, LABEL_TYPE VARCHAR(50), "
                        + "VIEW_NAME VARCHAR(200) NOT NULL, VIEW_PARAMS CLOB, "
                        + "CREATE_USER VARCHAR(20), CREATE_DEPT VARCHAR(32), CREATE_TIME TIMESTAMP, "
                        + "UPDATE_USER VARCHAR(20), UPDATE_TIME TIMESTAMP, API_DESC VARCHAR(200), "
                        + "API_ADDRESS CLOB, CLASS_ID VARCHAR(50))",
                "CREATE TABLE tm_sys_parameter (PARACODE VARCHAR(64) PRIMARY KEY, DATATYPE VARCHAR(10), "
                        + "PARANAME VARCHAR(256), PARAVALUE VARCHAR(4000), SYSID VARCHAR(64), "
                        + "PARACLSNO VARCHAR(64), REMARK VARCHAR(1200), EFFECTFLAG VARCHAR(2))",
                "CREATE TABLE jxd_interfacelog (seq_no BIGINT AUTO_INCREMENT PRIMARY KEY, curstatus INT, "
                        + "endtime TIMESTAMP NOT NULL, errormsg CLOB, exeuser VARCHAR(200), "
                        + "sourceid VARCHAR(200), starttime TIMESTAMP, read_num BIGINT, "
                        + "classify VARCHAR(10), req_msg CLOB)",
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
            st.execute("CREATE TABLE dwd_ptl_info (PORT_ID VARCHAR(64), PORT_NAME VARCHAR(200), "
                    + "PORT_RE VARCHAR(64), CCY VARCHAR(16), INVEST_TYPE VARCHAR(64), "
                    + "PORT_TYPE VARCHAR(64), MANAGERS VARCHAR(200), RISK_LEVEL VARCHAR(32), "
                    + "VDATE DATE, MDATE DATE, START_DATE DATE, END_DATE DATE, "
                    + "AGENCY VARCHAR(500), SALEAREA VARCHAR(500), ASSIST_MANAGERS VARCHAR(500), "
                    + "INIT_NET_ASSET DECIMAL(30,4), CON_BENCHMARK VARCHAR(200), "
                    + "CON_BENCHMARK_UP VARCHAR(200), CON_BENCHMARK_DOWN VARCHAR(200), "
                    + "CONBENCHMARK_DOWN DECIMAL(30,4), PORT_SERIES VARCHAR(64), "
                    + "PARENT_PORT_ID VARCHAR(64), CALEDAR_TYPE VARCHAR(64), "
                    + "SPV_IN_RATEGY VARCHAR(200), BRAND_TYPE VARCHAR(64), PRODUCT_TYPE VARCHAR(64), "
                    + "PRODUCT_DETAIL_TYPE VARCHAR(64), PRODUCT_FORM VARCHAR(64), "
                    + "EVALUATE_PROVIDING_FREQUENCY VARCHAR(64), CASH_MANAGEMENT VARCHAR(64), "
                    + "WAREHOUSE_CONSTRUCTION VARCHAR(64), SINGLE_INVESTMENT VARCHAR(64), "
                    + "CREATE_USER VARCHAR(50), CREATE_TIME TIMESTAMP, UPDATE_USER VARCHAR(50), "
                    + "UPDATE_TIME TIMESTAMP, _sign INT DEFAULT 1)");
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize integration ClickHouse test database", ex);
        }
    }

    private static void execMySql(String sql, Object... params) throws Exception {
        try (Connection conn = DriverManager.getConnection(JDBC_URL, "sa", "");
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
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                assertThat(rs.next()).isTrue();
                return rs.getInt(1);
            }
        }
    }

    private static String queryMySqlString(String sql, Object... params) throws Exception {
        try (Connection conn = DriverManager.getConnection(JDBC_URL, "sa", "");
             PreparedStatement ps = conn.prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                assertThat(rs.next()).isTrue();
                return rs.getString(1);
            }
        }
    }

    private static Map<String, Object> queryMySqlRow(String sql, Object... params) throws Exception {
        try (Connection conn = DriverManager.getConnection(JDBC_URL, "sa", "");
             PreparedStatement ps = conn.prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                assertThat(rs.next()).isTrue();
                Map<String, Object> row = new LinkedHashMap<>();
                for (int i = 1; i <= rs.getMetaData().getColumnCount(); i++) {
                    row.put(rs.getMetaData().getColumnLabel(i), rs.getObject(i));
                }
                return row;
            }
        }
    }

    private static void bind(PreparedStatement ps, Object... params) throws Exception {
        for (int i = 0; i < params.length; i++) {
            ps.setObject(i + 1, params[i]);
        }
    }
}
