package com.jxrisk.app.features.stresstest;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxdatamid.plugin.dialect.clickhouse.ClickHouseCollapseWriter;
import com.jxdatamid.spi.dialect.DataSourceDialectSpi;
import com.jxrisk.app.features.stresstest.guard.StressTestDashboardWidget;
import com.jxrisk.app.platform.auth.JwtTokenProvider;
import com.jxrisk.ext.api.DashboardWidgetExt;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({StressResultSliceTest.ClickHouseTestConfig.class})
class StressResultSliceTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String RANDOM = UUID.randomUUID().toString().replace("-", "");
    private static final String JDBC_URL =
            "jdbc:h2:mem:stresstest_result_" + RANDOM + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final String CK_JDBC_URL =
            "jdbc:h2:mem:stresstest_result_ck_" + RANDOM + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final String API_SECRET = "stresstest-result-test-secret";
    private static final List<String> PERMISSIONS = List.of(
            "stresstest:config:view", "stresstest:config:write");
    private static final String TEST_ID = "TEST_ST_001";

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
        registry.add("jxdatamid.plugin-dir", () -> "./target/stresstest-result-test-empty-plugins");
    }

    @LocalServerPort
    private int port;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private List<DashboardWidgetExt> dashboardWidgets;

    @MockitoBean
    private MasterDataReadContract masterDataReadContract;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3)).build();

    private String token;

    @BeforeEach
    void setUp() throws Exception {
        token = jwtTokenProvider.generateAccessToken("alice", "ORG-ROOT", "N", PERMISSIONS);
        for (String table : List.of("export_task", "user_download_task")) {
            execMySql("DELETE FROM " + table);
        }
        seedResultData();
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
    void t3d_3_01_portfolioAssetAndExplainQueriesUseExplicitProjectionAndPrecision() throws Exception {
        HttpResponse<String> portfoliosResp = get(
                "/api/v1/stresstest/results/" + TEST_ID + "/portfolios");
        assertThat(portfoliosResp.statusCode()).as(portfoliosResp.body()).isEqualTo(200);
        JsonNode portfolioData = MAPPER.readTree(portfoliosResp.body()).get("data");
        assertThat(portfolioData.get("testId").asText()).isEqualTo(TEST_ID);
        assertThat(portfolioData.get("items").size()).isEqualTo(2);
        assertThat(portfolioData.get("summary").get("portfolioCount").asInt()).isEqualTo(2);
        JsonNode first = portfolioData.get("items").get(0);
        assertThat(first.get("portId").asText()).isEqualTo("DEMO_PTL_001");
        assertThat(first.get("portfolioName").asText()).isEqualTo("契约组合-DEMO_PTL_001");
        assertThat(first.get("managerName").asText()).isEqualTo("演示经理");
        assertThat(first.get("netAsset").decimalValue()).isEqualByComparingTo("1000000.000000");
        assertThat(first.get("pInvesterPercent").decimalValue()).isEqualByComparingTo("0.300000");
        assertThat(first.get("iInvesterPercent").decimalValue()).isEqualByComparingTo("0.700000");
        assertThat(first.get("avgRemainDuraionCth").decimalValue()).isEqualByComparingTo("4.000000");
        assertThat(first.get("nvFallAmtLight").decimalValue()).isEqualByComparingTo("-20000.000000");
        assertThat(portfolioData.get("summary").get("worstPortId").asText()).isEqualTo("DEMO_PTL_002");

        HttpResponse<String> assetsResp = get(
                "/api/v1/stresstest/results/" + TEST_ID + "/assets?page=1&pageSize=10");
        assertThat(assetsResp.statusCode()).as(assetsResp.body()).isEqualTo(200);
        JsonNode assetsData = MAPPER.readTree(assetsResp.body()).get("data");
        assertThat(assetsData.get("total").asLong()).isEqualTo(2L);
        assertThat(assetsData.get("items").size()).isEqualTo(2);
        assertThat(assetsData.get("hasMore").asBoolean()).isFalse();
        JsonNode firstAsset = assetsData.get("items").get(0);
        assertThat(firstAsset.get("portId").asText()).isEqualTo("DEMO_PTL_001");
        assertThat(firstAsset.get("secId").asText()).isEqualTo("DEMO_PTL_001_BOND");
        assertThat(firstAsset.get("mdate").asText()).isEqualTo("2029-12-30");
        assertThat(firstAsset.get("ouponSpecies").asText()).isEqualTo("固定利率");
        assertThat(firstAsset.get("mDuration").decimalValue()).isEqualByComparingTo("4.000000");

        HttpResponse<String> filteredAssets = get(
                "/api/v1/stresstest/results/" + TEST_ID
                        + "/assets?portId=DEMO_PTL_002&secId=DEMO_PTL_002_BOND&page=1&pageSize=10");
        assertThat(filteredAssets.statusCode()).as(filteredAssets.body()).isEqualTo(200);
        JsonNode filteredData = MAPPER.readTree(filteredAssets.body()).get("data");
        assertThat(filteredData.get("total").asLong()).isEqualTo(1L);
        assertThat(filteredData.get("items").get(0).get("portId").asText()).isEqualTo("DEMO_PTL_002");

        HttpResponse<String> explainResp = get(
                "/api/v1/stresstest/results/" + TEST_ID
                        + "/explain?portId=DEMO_PTL_001&indId=NET_VALUE_FALL_AMT");
        assertThat(explainResp.statusCode()).as(explainResp.body()).isEqualTo(200);
        JsonNode explainData = MAPPER.readTree(explainResp.body()).get("data");
        assertThat(explainData.get("calcProc").asText()).contains("ΔP=-D_mod×Δy×NAV", "-20000.000000");
        assertThat(explainData.get("items").size()).isGreaterThanOrEqualTo(2);
        assertThat(explainData.get("items").get(0).get("indId").asText()).isEqualTo("NET_VALUE_FALL_AMT");
        assertThat(explainData.get("items").get(0).get("indValue").decimalValue())
                .isEqualByComparingTo("-20000.000000");

        String resultRepoSource = Files.readString(
                Path.of("src/main/java/com/jxrisk/app/features/stresstest/result/StressResultRepository.java"),
                StandardCharsets.UTF_8);
        assertThat(resultRepoSource).doesNotContain("SELECT *").doesNotContain("SELECT  *");
        assertThat(resultRepoSource).contains("clickHouseJdbcTemplate", "CALC_PROC",
                "AVG_REMAIN_DURAION_CTH", "P_INVESTER_PERCENT", "I_INVESTER_PERCENT",
                "OUPON_SPECIES", "VALID_DATE");
        String liquidityRepoSource = Files.readString(
                Path.of("src/main/java/com/jxrisk/app/features/stresstest/result/LiquidityRiskRepository.java"),
                StandardCharsets.UTF_8);
        assertThat(liquidityRepoSource).doesNotContain("SELECT *").doesNotContain("SELECT  *");
        assertThat(liquidityRepoSource).contains("clickHouseJdbcTemplate", "tag_ptl_liquidity_risk");
    }

    @Test
    void t3d_3_02_dailyDateTimeFilterAndLiquidityRiskReturnPageResult() throws Exception {
        HttpResponse<String> dailyFiltered = get(
                "/api/v1/stresstest/results/daily?tagId=TAG_DAILY_1"
                        + "&startTime=2026-12-30&endTime=2026-12-30&page=1&pageSize=10");
        assertThat(dailyFiltered.statusCode()).as(dailyFiltered.body()).isEqualTo(200);
        JsonNode dailyData = MAPPER.readTree(dailyFiltered.body()).get("data");
        assertThat(dailyData.get("total").asLong()).isEqualTo(1L);
        assertThat(dailyData.get("items").size()).isEqualTo(1);
        JsonNode dailyItem = dailyData.get("items").get(0);
        assertThat(dailyItem.get("tagId").asText()).isEqualTo("TAG_DAILY_1");
        assertThat(dailyItem.get("validDate").asText()).contains("2026-12-30");
        assertThat(dailyItem.get("tagValue").asText()).isEqualTo("DEMO_PTL_001");

        HttpResponse<String> dailyAll = get(
                "/api/v1/stresstest/results/daily?tagId=TAG_DAILY_1&page=1&pageSize=10");
        JsonNode dailyAllData = MAPPER.readTree(dailyAll.body()).get("data");
        assertThat(dailyAllData.get("total").asLong()).isEqualTo(2L);

        HttpResponse<String> staticResp = get(
                "/api/v1/stresstest/results/static?tagId=TAG_STATIC_1&page=1&pageSize=10");
        assertThat(staticResp.statusCode()).as(staticResp.body()).isEqualTo(200);
        JsonNode staticData = MAPPER.readTree(staticResp.body()).get("data");
        assertThat(staticData.get("total").asLong()).isEqualTo(1L);
        assertThat(staticData.get("items").get(0).get("tagValue").asText()).isEqualTo("DEMO_PTL_001");

        HttpResponse<String> liquidityResp = get(
                "/api/v1/stresstest/results/liquidity?portId=DEMO_PTL_001"
                        + "&bizDate=2026-12-30&page=1&pageSize=10");
        assertThat(liquidityResp.statusCode()).as(liquidityResp.body()).isEqualTo(200);
        JsonNode liquidityData = MAPPER.readTree(liquidityResp.body()).get("data");
        assertThat(liquidityData.get("total").asLong()).isEqualTo(1L);
        JsonNode liquidityItem = liquidityData.get("items").get(0);
        assertThat(liquidityItem.get("portId").asText()).isEqualTo("DEMO_PTL_001");
        assertThat(liquidityItem.get("validDate").asText()).isEqualTo("2026-12-30");
        assertThat(liquidityItem.get("assetRatio7d").decimalValue()).isEqualByComparingTo("0.900000");
        assertThat(liquidityItem.get("penetrateClass").asText()).isEqualTo("合并");

        HttpResponse<String> liquidityAll = get(
                "/api/v1/stresstest/results/liquidity?portId=DEMO_PTL_001&page=1&pageSize=10");
        assertThat(MAPPER.readTree(liquidityAll.body()).get("data").get("total").asLong()).isEqualTo(2L);
    }

    @Test
    void t3d_3_03_exportWritesStreamFileExportTaskWithFormulaProtectionAndIsVisibleInDownloadCenter()
            throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("fileType", "CSV");
        body.put("exportName", "压测结果导出");
        HttpResponse<String> exported = postJson(
                "/api/v1/stresstest/results/" + TEST_ID + "/exports", body);
        assertThat(exported.statusCode()).as(exported.body()).isEqualTo(200);
        JsonNode exportData = MAPPER.readTree(exported.body()).get("data");
        String taskId = exportData.get("taskId").asText();
        assertThat(taskId).startsWith("stexp-");
        assertThat(exportData.get("state").asText()).isEqualTo("QUEUED");

        assertThat(queryLong("SELECT COUNT(*) FROM export_task WHERE TASK_ID = '" + taskId
                + "' AND USER_ID = 'alice' AND FUNCTION_CODE = 'STRESSTEST_RESULT_EXPORT'"))
                .isEqualTo(1L);
        String resultFile = queryString(
                "SELECT REUSLT_FILE FROM export_task WHERE TASK_ID = '" + taskId + "'");
        assertThat(resultFile).isNotBlank();
        Path path = Path.of(resultFile);
        assertThat(Files.isRegularFile(path)).isTrue();
        String csv = Files.readString(path, StandardCharsets.UTF_8);
        assertThat(csv).contains("recordType", "PORTFOLIO", "ASSET", TEST_ID, "DEMO_PTL_001");
        assertThat(csv).contains("'=SUM(A1:A2)");

        HttpResponse<String> downloads = get("/api/v1/platform/downloads?page=1&pageSize=20");
        assertThat(downloads.statusCode()).as(downloads.body()).isEqualTo(200);
        JsonNode records = MAPPER.readTree(downloads.body()).get("data").get("records");
        boolean found = false;
        for (JsonNode record : records) {
            if (taskId.equals(record.get("taskId").asText())
                    && "EXPORT".equals(record.get("taskType").asText())
                    && resultFile.equals(record.get("resultFile").asText())) {
                found = true;
            }
        }
        assertThat(found).isTrue();

        Map<String, Object> xlsxBody = new LinkedHashMap<>();
        xlsxBody.put("fileType", "XLSX");
        HttpResponse<String> xlsxExport = postJson(
                "/api/v1/stresstest/results/" + TEST_ID + "/exports", xlsxBody);
        assertThat(xlsxExport.statusCode()).as(xlsxExport.body()).isEqualTo(200);
        String xlsxTaskId = MAPPER.readTree(xlsxExport.body()).get("data").get("taskId").asText();
        String xlsxFile = queryString(
                "SELECT REUSLT_FILE FROM export_task WHERE TASK_ID = '" + xlsxTaskId + "'");
        assertThat(Files.isRegularFile(Path.of(xlsxFile))).isTrue();
        assertThat(xlsxFile).endsWith(".xlsx");
    }

    @Test
    void t3d_3_04_dashboardWidgetContributesStressTestSummaryCard() {
        DashboardWidgetExt widget = dashboardWidgets.stream()
                .filter(item -> StressTestDashboardWidget.WIDGET_ID.equals(item.widgetId()))
                .findFirst()
                .orElseThrow();
        assertThat(widget.widgetId()).isEqualTo("stresstest-summary");
        assertThat(widget.order()).isEqualTo(30);
        assertThat(widget.enabled()).isTrue();
        assertThat(widget.title()).isNotBlank();
        assertThat(String.valueOf(widget.dataBinding().get("module"))).isEqualTo("stresstest");
    }

    // ------------------------------------------------------------------ helpers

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

    // ------------------------------------------------------------------ seed data

    private static void seedResultData() throws Exception {
        for (String table : List.of("tag_st_port_ind_value", "tag_st_asset_ind_value",
                "tag_st_port_ind_value_exp", "tag_st_tag_daily_result",
                "tag_st_tag_static_result", "tag_ptl_liquidity_risk")) {
            execCk("DELETE FROM " + table);
        }
        execCk("INSERT INTO tag_st_port_ind_value (TEST_ID, PORT_ID, NET_ASSET, LEVER_RATIO, "
                + "NEXT_OPEN_START_DATE, REDEEM_RATIO_LIGHT, NV_FALL_AMT_LIGHT, NET_VALUE_FALL_LIGHT, "
                + "PRESS_NV_LIGHT, FLOW_COMP_IND_LIGHT, AVG_REMAIN_DURAION_CTH, P_INVESTER_PERCENT, "
                + "I_INVESTER_PERCENT, INPUT_TYPE, CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME, "
                + "REMARK, _sign) VALUES "
                + "('TEST_ST_001', 'DEMO_PTL_001', 1000000.000000, 1.100000, '2026-12-31', "
                + "0.100000, -20000.000000, -0.020000, 980000.000000, 1.000000, 4.000000, "
                + "0.300000, 0.700000, 'STRESSTEST', 'alice', '2026-12-30 10:00:00', 'alice', "
                + "'2026-12-30 10:00:00', '=SUM(A1:A2)', 1)");
        execCk("INSERT INTO tag_st_port_ind_value (TEST_ID, PORT_ID, NET_ASSET, LEVER_RATIO, "
                + "NEXT_OPEN_START_DATE, REDEEM_RATIO_LIGHT, NV_FALL_AMT_LIGHT, NET_VALUE_FALL_LIGHT, "
                + "PRESS_NV_LIGHT, FLOW_COMP_IND_LIGHT, AVG_REMAIN_DURAION_CTH, P_INVESTER_PERCENT, "
                + "I_INVESTER_PERCENT, INPUT_TYPE, CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME, "
                + "REMARK, _sign) VALUES "
                + "('TEST_ST_001', 'DEMO_PTL_002', 500000.000000, 1.000000, '2026-12-31', "
                + "0.100000, -15000.000000, -0.030000, 485000.000000, 0.950000, 5.000000, "
                + "0.400000, 0.600000, 'STRESSTEST', 'alice', '2026-12-30 10:00:00', 'alice', "
                + "'2026-12-30 10:00:00', 'normal remark', 1)");

        execCk("INSERT INTO tag_st_asset_ind_value (TEST_ID, PORT_ID, SEC_ID, CODE, MDATE, "
                + "ST_OBJ_TYPE, LIQ_COEF_TYPE, LIQ_COEF_LIGHT, FULL_MV, M_DURATION, DAY_BETA, "
                + "NV_FALL_AMT_LIGHT, NET_VALUE_FALL_LIGHT, PRESS_NV_LIGHT, ESTIMATE_LOSS_LIGHT, "
                + "OUPON_SPECIES, INPUT_TYPE, CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME, "
                + "REMARK, _sign) VALUES "
                + "('TEST_ST_001', 'DEMO_PTL_001', 'DEMO_PTL_001_BOND', 'BOND', '2029-12-30', "
                + "'BOND', 'BOND', 0.950000, 1000000.000000, 4.000000, 0.000000, "
                + "-20000.000000, -0.020000, 980000.000000, 20000.000000, '固定利率', "
                + "'STRESSTEST', 'alice', '2026-12-30 10:00:00', 'alice', '2026-12-30 10:00:00', "
                + "'asset remark', 1)");
        execCk("INSERT INTO tag_st_asset_ind_value (TEST_ID, PORT_ID, SEC_ID, CODE, MDATE, "
                + "ST_OBJ_TYPE, LIQ_COEF_TYPE, LIQ_COEF_LIGHT, FULL_MV, M_DURATION, DAY_BETA, "
                + "NV_FALL_AMT_LIGHT, NET_VALUE_FALL_LIGHT, PRESS_NV_LIGHT, ESTIMATE_LOSS_LIGHT, "
                + "OUPON_SPECIES, INPUT_TYPE, CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME, "
                + "REMARK, _sign) VALUES "
                + "('TEST_ST_001', 'DEMO_PTL_002', 'DEMO_PTL_002_BOND', 'BOND', '2029-12-30', "
                + "'BOND', 'BOND', 0.950000, 500000.000000, 5.000000, 0.000000, "
                + "-15000.000000, -0.030000, 485000.000000, 15000.000000, '固定利率', "
                + "'STRESSTEST', 'alice', '2026-12-30 10:00:00', 'alice', '2026-12-30 10:00:00', "
                + "'asset remark 2', 1)");

        execCk("INSERT INTO tag_st_port_ind_value_exp (TEST_ID, PORT_ID, CODE, IND_ID, LEVEL, "
                + "IND_VALUE, CALC_PROC, INPUT_TYPE, CREATE_USER, CREATE_TIME, UPDATE_USER, "
                + "UPDATE_TIME, _sign) VALUES "
                + "('TEST_ST_001', 'DEMO_PTL_001', 'RATE', 'NET_VALUE_FALL_AMT', '轻', "
                + "-20000.000000, 'RATE +50bp: Δy=50/10000=0.005000; ΔP=-D_mod×Δy×NAV=-4.000000×0.005000×1000000.000000=-20000.000000', "
                + "'STRESSTEST', 'alice', '2026-12-30 10:00:00', 'alice', '2026-12-30 10:00:00', 1)");
        execCk("INSERT INTO tag_st_port_ind_value_exp (TEST_ID, PORT_ID, CODE, IND_ID, LEVEL, "
                + "IND_VALUE, CALC_PROC, INPUT_TYPE, CREATE_USER, CREATE_TIME, UPDATE_USER, "
                + "UPDATE_TIME, _sign) VALUES "
                + "('TEST_ST_001', 'DEMO_PTL_001', 'RATE', 'NET_VALUE_FALL_AMT', '中', "
                + "-40000.000000, 'RATE +100bp: ΔP=-40000.000000', "
                + "'STRESSTEST', 'alice', '2026-12-30 10:00:00', 'alice', '2026-12-30 10:00:00', 1)");

        execCk("INSERT INTO tag_st_tag_daily_result (TAG_ID, VALID_DATE, TAG_VALUE, TAG_TYPE, "
                + "TAG_ST_TYPE, TAG_USER, IS_UPLOAD, INPUT_TYPE, CREATE_USER, CREATE_TIME, "
                + "UPDATE_USER, UPDATE_TIME, REMARK, _sign) VALUES "
                + "('TAG_DAILY_1', '2026-12-30 10:00:00', 'DEMO_PTL_001', 'PORTFOLIO', 'RATE', "
                + "'alice', 'Y', 'AUTO', 'alice', '2026-12-30 10:00:00', 'alice', "
                + "'2026-12-30 10:00:00', 'daily remark', 1)");
        execCk("INSERT INTO tag_st_tag_daily_result (TAG_ID, VALID_DATE, TAG_VALUE, TAG_TYPE, "
                + "TAG_ST_TYPE, TAG_USER, IS_UPLOAD, INPUT_TYPE, CREATE_USER, CREATE_TIME, "
                + "UPDATE_USER, UPDATE_TIME, REMARK, _sign) VALUES "
                + "('TAG_DAILY_1', '2026-12-29 10:00:00', 'DEMO_PTL_001', 'PORTFOLIO', 'RATE', "
                + "'alice', 'Y', 'AUTO', 'alice', '2026-12-29 10:00:00', 'alice', "
                + "'2026-12-29 10:00:00', 'daily remark 2', 1)");

        execCk("INSERT INTO tag_st_tag_static_result (TAG_ID, TAG_VALUE, TAG_TYPE, TAG_ST_TYPE, "
                + "TAG_USER, IS_UPLOAD, INPUT_TYPE, CREATE_USER, CREATE_TIME, UPDATE_USER, "
                + "UPDATE_TIME, REMARK, _sign) VALUES "
                + "('TAG_STATIC_1', 'DEMO_PTL_001', 'PORTFOLIO', 'RATE', 'alice', 'Y', 'AUTO', "
                + "'alice', '2026-12-30 10:00:00', 'alice', '2026-12-30 10:00:00', 'static remark', 1)");

        execCk("INSERT INTO tag_ptl_liquidity_risk (PORT_ID, VALID_DATE, CASH_MV, CASH_RATIO, "
                + "CASH_TCPBOND_MV, CASH_TCPBOND_RATIO, ASSET_MV_7D, ASSET_RATIO_7D, LEVER_RATIO, "
                + "AVG_REMAIN_MATURITY, AVG_REMAIN_DURAION, NET_RED_PERCENT, NET_RED_10PER, "
                + "NET_RED_HIS_MAX, LIMIT_LIQUIDITY_MV, LIMIT_LIQUIDITY_RATIO, "
                + "LIMIT_LIQUIDITY_MV_NEW, PENETRATE_CLASS, RDPT_PRPN, HST_MAX_RDPT_PRPN, "
                + "CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME, CREATE_DEPT, INPUT_TYPE, "
                + "_sign) VALUES "
                + "('DEMO_PTL_001', '2026-12-30', 100000.000000, 0.200000, 500000.000000, "
                + "0.500000, 900000.000000, 0.900000, 1.100000, 365.000000, 300.000000, "
                + "0.100000, 'N', 0.200000, 50000.000000, 0.100000, 60000.000000, '合并', "
                + "0.100000, 0.200000, 'padmin', '2026-12-30 10:00:00', 'padmin', "
                + "'2026-12-30 10:00:00', 'ROOT', 'DEMO', 1)");
        execCk("INSERT INTO tag_ptl_liquidity_risk (PORT_ID, VALID_DATE, ASSET_MV_7D, "
                + "ASSET_RATIO_7D, PENETRATE_CLASS, CREATE_USER, CREATE_TIME, UPDATE_USER, "
                + "UPDATE_TIME, INPUT_TYPE, _sign) VALUES "
                + "('DEMO_PTL_001', '2026-12-29', 800000.000000, 0.800000, '穿透', 'padmin', "
                + "'2026-12-29 10:00:00', 'padmin', '2026-12-29 10:00:00', 'DEMO', 1)");
    }

    // ------------------------------------------------------------------ test config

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
            st.execute("CREATE TABLE export_task (TASK_ID VARCHAR(64) PRIMARY KEY, "
                    + "FUNCTION_NAME VARCHAR(128), FUNCTION_CODE VARCHAR(64), USER_ID VARCHAR(64), "
                    + "USER_NAME VARCHAR(128), FILE_TYPE VARCHAR(16), BUSINESS_PARAMS CLOB, "
                    + "VIEW_PARAMS VARCHAR(2000), PARAM_MD5 CHAR(32), STATUS VARCHAR(20), "
                    + "RETRY_COUNT INT DEFAULT 0, WORKER_NODE VARCHAR(256), "
                    + "REUSLT_FILE VARCHAR(1024), FILE_NAME VARCHAR(512), FILE_BYTE_SIZE BIGINT, "
                    + "FILE_SIZE VARCHAR(64), TOTAL_ROWS BIGINT, EXPORT_DURATION_MS BIGINT, "
                    + "DOWNLOAD_TIME TIMESTAMP, ERROR_CODE VARCHAR(64), ERROR_MESSAGE VARCHAR(2000), "
                    + "CREATED_TIME TIMESTAMP, UPDATE_TIME TIMESTAMP, LOCK_VERSION INT DEFAULT 0, "
                    + "DEL_FLAG TINYINT DEFAULT 0, DELETE_TIME TIMESTAMP)");
            st.execute("CREATE TABLE user_download_task (REQUEST_ID VARCHAR(64) PRIMARY KEY, "
                    + "USER_ID VARCHAR(32), FILE_NAME VARCHAR(64), FILE_DATA_SIZE INT, "
                    + "TOTAL_DATA_SIZE BIGINT, CURRENT_PROGRESS DECIMAL(30,4) DEFAULT 0, "
                    + "STATUS VARCHAR(32), CREATE_USER VARCHAR(20), CREATE_DEPT VARCHAR(32), "
                    + "CREATE_TIME TIMESTAMP, UPDATE_USER VARCHAR(20), UPDATE_TIME TIMESTAMP)");
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize stress result MySQL test database", ex);
        }
    }

    private static List<String> migrationStatements(String resource) throws Exception {
        String script;
        try (var in = StressResultSliceTest.class.getResourceAsStream(resource)) {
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
            st.execute("CREATE TABLE tag_st_port_ind_value ("
                    + "TEST_ID VARCHAR(64), PORT_ID VARCHAR(64), NET_ASSET DECIMAL(30,4), "
                    + "LEVER_RATIO DECIMAL(30,14), NEXT_OPEN_START_DATE DATE, "
                    + "REDEEM_RATIO_LIGHT DECIMAL(30,4), REDEEM_RATIO_MIDDLE DECIMAL(30,4), "
                    + "REDEEM_RATIO_HEAVY DECIMAL(30,4), NV_FALL_AMT_LIGHT DECIMAL(30,4), "
                    + "NV_FALL_AMT_MIDDLE DECIMAL(30,4), NV_FALL_AMT_HEAVY DECIMAL(30,4), "
                    + "NET_VALUE_FALL_LIGHT DECIMAL(30,14), NET_VALUE_FALL_MIDDLE DECIMAL(30,14), "
                    + "NET_VALUE_FALL_HEAVY DECIMAL(30,14), PRESS_NV_LIGHT DECIMAL(30,4), "
                    + "PRESS_NV_MIDDLE DECIMAL(30,4), PRESS_NV_HEAVY DECIMAL(30,4), "
                    + "FLOW_COMP_IND_LIGHT DECIMAL(30,14), FLOW_COMP_IND_MIDDLE DECIMAL(30,14), "
                    + "FLOW_COMP_IND_HEAVY DECIMAL(30,14), AVG_REMAIN_DURAION_CTH DECIMAL(30,14), "
                    + "P_INVESTER_PERCENT DECIMAL(30,14), I_INVESTER_PERCENT DECIMAL(30,14), "
                    + "INPUT_TYPE VARCHAR(32), CREATE_USER VARCHAR(64), CREATE_TIME TIMESTAMP, "
                    + "UPDATE_USER VARCHAR(64), UPDATE_TIME TIMESTAMP, REMARK VARCHAR(256), "
                    + "_sign INT DEFAULT 1)");
            st.execute("CREATE TABLE tag_st_asset_ind_value ("
                    + "TEST_ID VARCHAR(64), PORT_ID VARCHAR(64), SEC_ID VARCHAR(64), "
                    + "CODE VARCHAR(64), MDATE DATE, ST_OBJ_TYPE VARCHAR(32), "
                    + "LIQ_COEF_TYPE VARCHAR(64), LIQ_COEF_LIGHT DECIMAL(30,4), "
                    + "FULL_MV DECIMAL(30,4), M_DURATION DECIMAL(30,4), DAY_BETA DECIMAL(30,4), "
                    + "NV_FALL_AMT_LIGHT DECIMAL(30,4), NV_FALL_AMT_MIDDLE DECIMAL(30,4), "
                    + "NV_FALL_AMT_HEAVY DECIMAL(30,4), NET_VALUE_FALL_LIGHT DECIMAL(30,14), "
                    + "NET_VALUE_FALL_MIDDLE DECIMAL(30,14), NET_VALUE_FALL_HEAVY DECIMAL(30,14), "
                    + "PRESS_NV_LIGHT DECIMAL(30,4), PRESS_NV_MIDDLE DECIMAL(30,4), "
                    + "PRESS_NV_HEAVY DECIMAL(30,4), ESTIMATE_LOSS_LIGHT DECIMAL(30,4), "
                    + "OUPON_SPECIES VARCHAR(64), INPUT_TYPE VARCHAR(32), CREATE_USER VARCHAR(64), "
                    + "CREATE_TIME TIMESTAMP, UPDATE_USER VARCHAR(64), UPDATE_TIME TIMESTAMP, "
                    + "REMARK VARCHAR(256), _sign INT DEFAULT 1)");
            st.execute("CREATE TABLE tag_st_port_ind_value_exp ("
                    + "TEST_ID VARCHAR(64), PORT_ID VARCHAR(64), CODE VARCHAR(64), "
                    + "IND_ID VARCHAR(64), LEVEL VARCHAR(16), IND_VALUE DECIMAL(30,14), "
                    + "CALC_PROC VARCHAR(2000), INPUT_TYPE VARCHAR(32), CREATE_USER VARCHAR(64), "
                    + "CREATE_TIME TIMESTAMP, UPDATE_USER VARCHAR(64), UPDATE_TIME TIMESTAMP, "
                    + "_sign INT DEFAULT 1)");
            st.execute("CREATE TABLE tag_st_tag_daily_result ("
                    + "TAG_ID VARCHAR(64), VALID_DATE TIMESTAMP, TAG_VALUE VARCHAR(64), "
                    + "TAG_TYPE VARCHAR(32), TAG_ST_TYPE VARCHAR(32), TAG_USER VARCHAR(64), "
                    + "IS_UPLOAD VARCHAR(16), INPUT_TYPE VARCHAR(32), CREATE_USER VARCHAR(64), "
                    + "CREATE_TIME TIMESTAMP, UPDATE_USER VARCHAR(64), UPDATE_TIME TIMESTAMP, "
                    + "REMARK VARCHAR(256), _sign INT DEFAULT 1)");
            st.execute("CREATE TABLE tag_st_tag_static_result ("
                    + "TAG_ID VARCHAR(64), TAG_VALUE VARCHAR(64), TAG_TYPE VARCHAR(32), "
                    + "TAG_ST_TYPE VARCHAR(32), TAG_USER VARCHAR(64), IS_UPLOAD VARCHAR(16), "
                    + "INPUT_TYPE VARCHAR(32), CREATE_USER VARCHAR(64), CREATE_TIME TIMESTAMP, "
                    + "UPDATE_USER VARCHAR(64), UPDATE_TIME TIMESTAMP, REMARK VARCHAR(256), "
                    + "_sign INT DEFAULT 1)");
            st.execute("CREATE TABLE tag_ptl_liquidity_risk ("
                    + "PORT_ID VARCHAR(64), VALID_DATE DATE, CASH_MV DECIMAL(30,4), "
                    + "CASH_RATIO DECIMAL(30,14), TB_MV_1Y DECIMAL(30,4), TB_RATIO_1Y DECIMAL(30,14), "
                    + "CBB_MV_1Y DECIMAL(30,4), CBB_RATIO_1Y DECIMAL(30,14), "
                    + "PFB_MV_1Y DECIMAL(30,4), PFB_RATIO_1Y DECIMAL(30,14), "
                    + "CASH_TCPBOND_MV DECIMAL(30,4), CASH_TCPBOND_RATIO DECIMAL(30,14), "
                    + "CASH_TCPBOND_OTHER_MV_5D DECIMAL(30,4), "
                    + "CASH_TCPBOND_OTHER_RATIO_5D DECIMAL(30,14), REPO_MV_7D DECIMAL(30,4), "
                    + "REPO_RATIO_7D DECIMAL(30,14), DEPOSIT_MV_7D DECIMAL(30,4), "
                    + "DEPOSIT_RATIO_7D DECIMAL(30,14), DEPOSIT_RECEIPT_MV DECIMAL(30,4), "
                    + "DEPOSIT_RECEIPT_RATIO DECIMAL(30,14), ASSET_MV_7D DECIMAL(30,4), "
                    + "ASSET_RATIO_7D DECIMAL(30,14), LEVER_RATIO DECIMAL(30,14), "
                    + "AVG_REMAIN_MATURITY DECIMAL(30,4), AVG_REMAIN_DURAION DECIMAL(30,2), "
                    + "INVESTER_RATIO_TOP10 DECIMAL(30,14), INVESTER_RATIO_TOP1 DECIMAL(30,14), "
                    + "NET_RED_PERCENT DECIMAL(30,14), NET_RED_10PER VARCHAR(64), "
                    + "NET_RED_HIS_MAX DECIMAL(30,4), LIMIT_LIQUIDITY_MV DECIMAL(30,4), "
                    + "LIMIT_LIQUIDITY_RATIO DECIMAL(30,14), LIMIT_LIQUIDITY_MV_NEW DECIMAL(30,4), "
                    + "OOBJJGJ_RATIO DECIMAL(30,14), OFOLC_RATIO DECIMAL(30,14), "
                    + "ZHG_RATIO DECIMAL(30,14), YFKX_RATIO DECIMAL(30,14), "
                    + "PENETRATE_CLASS VARCHAR(64), RDPT_PRPN DECIMAL(30,14), "
                    + "HST_MAX_RDPT_PRPN DECIMAL(30,14), CREATE_USER VARCHAR(64), "
                    + "CREATE_TIME TIMESTAMP, UPDATE_USER VARCHAR(64), UPDATE_TIME TIMESTAMP, "
                    + "CREATE_DEPT VARCHAR(64), INPUT_TYPE VARCHAR(32), _sign INT DEFAULT 1)");
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize stress result ClickHouse test database", ex);
        }
    }
}
