package com.jxrisk.app.features.performance;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxdatamid.plugin.dialect.clickhouse.ClickHouseCollapseWriter;
import com.jxdatamid.spi.dialect.DataSourceDialectSpi;
import com.jxrisk.app.features.performance.guard.PerformanceDashboardWidget;
import com.jxrisk.app.features.performance.guard.PerformanceDeleteGuard;
import com.jxrisk.app.features.performance.report.HtmlSanitizer;
import com.jxrisk.app.platform.auth.JwtTokenProvider;
import com.jxrisk.app.platform.cache.CacheInvalidationService;
import com.jxrisk.ext.api.DashboardWidgetExt;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({PortfolioReportSliceTest.ClickHouseTestConfig.class,
        PortfolioReportSliceTest.EventTestConfig.class})
class PortfolioReportSliceTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String RANDOM = UUID.randomUUID().toString().replace("-", "");
    private static final String JDBC_URL =
            "jdbc:h2:mem:portfolio_report_" + RANDOM
                    + ";MODE=MySQL;NON_KEYWORDS=COMMENT,URL,TYPE,VERSION,KEY,VALUE;DB_CLOSE_DELAY=-1";
    private static final String CK_JDBC_URL =
            "jdbc:h2:mem:portfolio_report_ck_" + RANDOM
                    + ";MODE=MySQL;NON_KEYWORDS=COMMENT,URL,TYPE,VERSION;DB_CLOSE_DELAY=-1";
    private static final String API_SECRET = "portfolio-report-test-secret";
    private static final List<String> PERMISSIONS = List.of(
            "performance:report:view", "performance:report:write");

    private static final List<String> MYSQL_TABLES = List.of(
            "ptl_panel_info", "ptl_report_his_info", "ptl_card_info", "ptl_card_comment_info",
            "ptl_current_card_form_cols", "tm_custom_template", "tm_chart_panel_collect",
            "ptl_kind_conf_info", "export_task", "user_download_task");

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
        registry.add("jxdatamid.plugin-dir", () -> "./target/report-test-empty-plugins");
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

    @Autowired
    private List<DashboardWidgetExt> dashboardWidgets;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3)).build();

    private String token;

    @BeforeEach
    void setUp() throws Exception {
        token = jwtTokenProvider.generateAccessToken("alice", "ORG-ROOT", "N", PERMISSIONS);
        eventRecorder.clear();
        cacheInvalidationService.clearHistory();
        for (String table : MYSQL_TABLES) {
            execMySql("DELETE FROM " + table);
        }
        execCk("DELETE FROM ptl_report_his_compliance_info");
    }

    @Test
    void t3c_3_01_reportHtmlIsSanitizedOnWriteAndOutput() throws Exception {
        String malicious = "<script>alert(1)</script><img src=x onerror=alert(2)><p>正常报告</p>";
        Map<String, Object> panelBody = new LinkedHashMap<>();
        panelBody.put("panelId", "PANEL_XSS");
        panelBody.put("panelName", "XSS 面板");
        panelBody.put("content", malicious);
        panelBody.put("createUser", "hacker");
        HttpResponse<String> createdPanel = postJson("/api/v1/performance/reports/panels", panelBody, token);
        assertThat(createdPanel.statusCode()).as(createdPanel.body()).isEqualTo(200);
        JsonNode panelData = MAPPER.readTree(createdPanel.body()).get("data");
        String panelContent = panelData.get("content").asText();
        assertThat(panelContent).contains("<p>正常报告</p>")
                .doesNotContain("<script")
                .doesNotContain("onerror")
                .doesNotContain("alert(1)");
        assertThat(panelData.get("createUser").asText()).isEqualTo("alice");
        String storedPanel = queryString("SELECT CONTENT FROM ptl_panel_info WHERE PANEL_ID = 'PANEL_XSS'");
        assertThat(storedPanel).contains("<p>正常报告</p>")
                .doesNotContain("<script")
                .doesNotContain("onerror");
        assertThat(queryString("SELECT CREATE_USER FROM ptl_panel_info WHERE PANEL_ID = 'PANEL_XSS'"))
                .isEqualTo("alice");

        Map<String, Object> historyBody = new LinkedHashMap<>();
        historyBody.put("reportId", "HIS_XSS");
        historyBody.put("panelId", "PANEL_XSS");
        historyBody.put("reportName", "XSS 报告");
        historyBody.put("content", malicious
                + "<a href=\"javascript:alert(3)\">点击</a><iframe src=\"https://evil\"></iframe>");
        HttpResponse<String> createdHistory = postJson(
                "/api/v1/performance/reports/histories", historyBody, token);
        assertThat(createdHistory.statusCode()).as(createdHistory.body()).isEqualTo(200);
        String historyContent = MAPPER.readTree(createdHistory.body()).get("data").get("content").asText();
        assertThat(historyContent).contains("<p>正常报告</p>")
                .doesNotContain("<script")
                .doesNotContain("onerror")
                .doesNotContain("javascript:")
                .doesNotContain("<iframe");
        String storedHistory = queryString(
                "SELECT CONTENT FROM ptl_report_his_info WHERE REPORT_ID = 'HIS_XSS' AND PANEL_ID = 'PANEL_XSS'");
        assertThat(storedHistory).contains("<p>正常报告</p>")
                .doesNotContain("<script")
                .doesNotContain("onerror")
                .doesNotContain("javascript:");

        assertThat(HtmlSanitizer.sanitize("<scr<script>ipt>alert(1)</script>")).doesNotContain("<script");
        assertThat(HtmlSanitizer.sanitize("<a href=\"  JaVaScRiPt:alert(1)\">x</a>"))
                .doesNotContain("href=");

        assertThat(eventRecorder.events).isNotEmpty();
        assertThat(eventRecorder.events)
                .anyMatch(event -> DomainEvent.EVENT_REPORT_CHANGED.equals(event.eventType())
                        && event.affectedTables().contains("ptl_panel_info"));
        assertThat(eventRecorder.events)
                .anyMatch(event -> DomainEvent.EVENT_REPORT_CHANGED.equals(event.eventType())
                        && event.affectedTables().contains("ptl_report_his_info"));
        assertThat(cacheInvalidationService.history())
                .anyMatch(record -> DomainEvent.EVENT_REPORT_CHANGED.equals(record.eventType())
                        && "L1".equals(record.level())
                        && record.affectedTables().contains("ptl_panel_info"));
    }

    @Test
    void t3c_3_02_crudPanelsHistoryCardsCommentsCollectionsAndDeleteGuard() throws Exception {
        Map<String, Object> panelBody = new LinkedHashMap<>();
        panelBody.put("panelId", "PANEL_001");
        panelBody.put("panelName", "组合报告面板");
        panelBody.put("panelClassify", "02");
        panelBody.put("content", "<div>DEMO_PTL_001</div>");
        panelBody.put("createUser", "hacker");
        HttpResponse<String> panelResp = postJson("/api/v1/performance/reports/panels", panelBody, token);
        assertThat(panelResp.statusCode()).as(panelResp.body()).isEqualTo(200);
        assertThat(queryString("SELECT CREATE_USER FROM ptl_panel_info WHERE PANEL_ID = 'PANEL_001'"))
                .isEqualTo("alice");

        Map<String, Object> panelUpdate = new LinkedHashMap<>();
        panelUpdate.put("panelName", "组合报告面板V2");
        panelUpdate.put("updateUser", "hacker");
        HttpResponse<String> updatedPanel = putJson(
                "/api/v1/performance/reports/panels/PANEL_001", panelUpdate, token);
        assertThat(updatedPanel.statusCode()).as(updatedPanel.body()).isEqualTo(200);
        assertThat(MAPPER.readTree(updatedPanel.body()).get("data").get("panelName").asText())
                .isEqualTo("组合报告面板V2");
        assertThat(queryString("SELECT UPDATE_USER FROM ptl_panel_info WHERE PANEL_ID = 'PANEL_001'"))
                .isEqualTo("alice");

        HttpResponse<String> panels = get("/api/v1/performance/reports/panels?panelClassify=02", token);
        assertThat(panels.statusCode()).as(panels.body()).isEqualTo(200);
        assertThat(MAPPER.readTree(panels.body()).get("data").size()).isEqualTo(1);

        Map<String, Object> historyBody = new LinkedHashMap<>();
        historyBody.put("reportId", "HIS_001");
        historyBody.put("panelId", "PANEL_001");
        historyBody.put("reportName", "2026年度组合报告");
        historyBody.put("content", "<p>快照内容</p>");
        historyBody.put("remark", "首次快照");
        HttpResponse<String> historyResp = postJson(
                "/api/v1/performance/reports/histories", historyBody, token);
        assertThat(historyResp.statusCode()).as(historyResp.body()).isEqualTo(200);
        assertThat(queryLong("SELECT COUNT(*) FROM ptl_report_his_info WHERE REPORT_ID = 'HIS_001'"))
                .isEqualTo(1L);
        assertThat(queryString("SELECT CREATE_USER FROM ptl_report_his_info WHERE REPORT_ID = 'HIS_001'"))
                .isEqualTo("alice");

        execCk("INSERT INTO ptl_report_his_compliance_info "
                + "(ID, REPORT_NAME, REPORT_TYPE, REPORT_CONTENT, CREATE_USER, CREATE_TIME, _sign) "
                + "VALUES ('HIS_001', '2026年度组合报告', 'REGULAR', '合规内容', 'padmin', "
                + "'2026-12-30 09:00:00', 1)");
        HttpResponse<String> compliance = get(
                "/api/v1/performance/reports/histories/HIS_001/compliance", token);
        assertThat(compliance.statusCode()).as(compliance.body()).isEqualTo(200);
        JsonNode complianceData = MAPPER.readTree(compliance.body()).get("data");
        assertThat(complianceData.size()).isEqualTo(1);
        assertThat(complianceData.get(0).get("reportName").asText()).isEqualTo("2026年度组合报告");
        assertThat(complianceData.get(0).get("reportContent").asText()).isEqualTo("合规内容");

        HttpResponse<String> histories = get(
                "/api/v1/performance/reports/histories?panelId=PANEL_001", token);
        assertThat(histories.statusCode()).as(histories.body()).isEqualTo(200);
        assertThat(MAPPER.readTree(histories.body()).get("data").size()).isEqualTo(1);

        Map<String, Object> cardBody = new LinkedHashMap<>();
        cardBody.put("cardId", "CARD_001");
        cardBody.put("cardName", "收益走势卡片");
        cardBody.put("cardType1", "CHART");
        cardBody.put("width", 1);
        cardBody.put("height", 2);
        HttpResponse<String> cardResp = postJson("/api/v1/performance/reports/cards", cardBody, token);
        assertThat(cardResp.statusCode()).as(cardResp.body()).isEqualTo(200);
        assertThat(queryString("SELECT CREATE_USER FROM ptl_card_info WHERE CARD_ID = 'CARD_001'"))
                .isEqualTo("alice");

        Map<String, Object> commentBody = new LinkedHashMap<>();
        commentBody.put("seqNo", "CMT_001");
        commentBody.put("reportId", "HIS_001");
        commentBody.put("cardProp", "prop-001");
        commentBody.put("comment", "报告结论清晰");
        commentBody.put("createUser", "hacker");
        HttpResponse<String> commentResp = postJson(
                "/api/v1/performance/reports/cards/CARD_001/comments", commentBody, token);
        assertThat(commentResp.statusCode()).as(commentResp.body()).isEqualTo(200);
        assertThat(queryString("SELECT CREATE_USER FROM ptl_card_comment_info WHERE SEQ_NO = 'CMT_001'"))
                .isEqualTo("alice");
        HttpResponse<String> comments = get(
                "/api/v1/performance/reports/cards/CARD_001/comments", token);
        assertThat(comments.statusCode()).as(comments.body()).isEqualTo(200);
        assertThat(MAPPER.readTree(comments.body()).get("data").size()).isEqualTo(1);

        Map<String, Object> collectBody = new LinkedHashMap<>();
        collectBody.put("id", "COL_001");
        collectBody.put("panelId", "PANEL_001");
        collectBody.put("collectOrder", 1);
        collectBody.put("tmCreater", "hacker");
        HttpResponse<String> collectResp = postJson(
                "/api/v1/performance/reports/collections", collectBody, token);
        assertThat(collectResp.statusCode()).as(collectResp.body()).isEqualTo(200);
        assertThat(queryString("SELECT TM_CREATER FROM tm_chart_panel_collect WHERE ID = 'COL_001'"))
                .isEqualTo("alice");
        HttpResponse<String> collections = get(
                "/api/v1/performance/reports/collections?panelId=PANEL_001", token);
        assertThat(collections.statusCode()).as(collections.body()).isEqualTo(200);
        assertThat(MAPPER.readTree(collections.body()).get("data").size()).isEqualTo(1);

        Map<String, Object> templateBody = new LinkedHashMap<>();
        templateBody.put("id", "TPL_001");
        templateBody.put("templateName", "季度报告模板");
        templateBody.put("templateType", "REPORT");
        templateBody.put("templatePurpose", "QUARTERLY");
        templateBody.put("templateStr", "<p>模板</p>");
        HttpResponse<String> templateResp = postJson(
                "/api/v1/performance/reports/templates", templateBody, token);
        assertThat(templateResp.statusCode()).as(templateResp.body()).isEqualTo(200);
        assertThat(queryLong("SELECT COUNT(*) FROM tm_custom_template WHERE ID = 'TPL_001'"))
                .isEqualTo(1L);

        Map<String, Object> formColsBody = new LinkedHashMap<>();
        formColsBody.put("currentCardId", "CARD_001");
        formColsBody.put("formCols", "[\"ret1m\"]");
        formColsBody.put("formColsName", "[\"近1月收益\"]");
        formColsBody.put("type", "card");
        HttpResponse<String> formColsResp = postJson(
                "/api/v1/performance/reports/form-cols", formColsBody, token);
        assertThat(formColsResp.statusCode()).as(formColsResp.body()).isEqualTo(200);
        assertThat(queryLong("SELECT COUNT(*) FROM ptl_current_card_form_cols WHERE CURRENT_CARD_ID = 'CARD_001'"))
                .isEqualTo(1L);

        Map<String, Object> kindBody = new LinkedHashMap<>();
        kindBody.put("prodKindId", "KIND_001");
        kindBody.put("prodKindName", "债券型");
        kindBody.put("indexCode", "CBA00101");
        kindBody.put("confParams", "{\"period\":\"1M\"}");
        HttpResponse<String> kindResp = postJson(
                "/api/v1/performance/reports/kind-configs", kindBody, token);
        assertThat(kindResp.statusCode()).as(kindResp.body()).isEqualTo(200);
        assertThat(queryString("SELECT CREATE_USER FROM ptl_kind_conf_info WHERE PROD_KIND_ID = 'KIND_001'"))
                .isEqualTo("alice");

        // Delete guard detects the portfolio reference in the saved panel content.
        EntityDeleteGuardExt.GuardDecision denied = deleteGuard.beforeDelete(
                new EntityDeleteGuardExt.DeleteContext("PORTFOLIO", "DEMO_PTL_001", "alice", "default"));
        assertThat(denied.allowed()).isFalse();

        HttpResponse<String> deletedCollection = delete(
                "/api/v1/performance/reports/collections/COL_001", token);
        assertThat(deletedCollection.statusCode()).as(deletedCollection.body()).isEqualTo(200);
        assertThat(queryLong("SELECT COUNT(*) FROM tm_chart_panel_collect WHERE ID = 'COL_001'")).isZero();

        HttpResponse<String> deletedPanel = delete(
                "/api/v1/performance/reports/panels/PANEL_001", token);
        assertThat(deletedPanel.statusCode()).as(deletedPanel.body()).isEqualTo(200);
        assertThat(queryLong("SELECT COUNT(*) FROM ptl_panel_info WHERE PANEL_ID = 'PANEL_001'")).isZero();
        EntityDeleteGuardExt.GuardDecision allowedAfterDelete = deleteGuard.beforeDelete(
                new EntityDeleteGuardExt.DeleteContext("PORTFOLIO", "DEMO_PTL_001", "alice", "default"));
        assertThat(allowedAfterDelete.allowed()).isTrue();

        HttpResponse<String> deletedHistory = delete(
                "/api/v1/performance/reports/histories/HIS_001/PANEL_001", token);
        assertThat(deletedHistory.statusCode()).as(deletedHistory.body()).isEqualTo(200);
        assertThat(queryLong("SELECT COUNT(*) FROM ptl_report_his_info WHERE REPORT_ID = 'HIS_001'")).isZero();

        assertThat(eventRecorder.events)
                .anyMatch(event -> DomainEvent.EVENT_REPORT_CHANGED.equals(event.eventType())
                        && "DELETE".equals(String.valueOf(event.payload().get("operation"))));
        assertThat(cacheInvalidationService.history())
                .anyMatch(record -> DomainEvent.EVENT_REPORT_CHANGED.equals(record.eventType())
                        && "L1".equals(record.level()));
    }

    @Test
    void t3c_3_03_exportWritesExportTaskAndIsVisibleInDownloadCenter() throws Exception {
        Map<String, Object> panelBody = new LinkedHashMap<>();
        panelBody.put("panelId", "PANEL_EXP");
        panelBody.put("panelName", "导出面板");
        panelBody.put("content", "<p>导出内容</p>");
        assertThat(postJson("/api/v1/performance/reports/panels", panelBody, token).statusCode())
                .isEqualTo(200);
        Map<String, Object> historyBody = new LinkedHashMap<>();
        historyBody.put("reportId", "HIS_EXP");
        historyBody.put("panelId", "PANEL_EXP");
        historyBody.put("reportName", "导出报告");
        historyBody.put("content", "<p>导出报告正文</p>");
        assertThat(postJson("/api/v1/performance/reports/histories", historyBody, token).statusCode())
                .isEqualTo(200);

        Map<String, Object> exportBody = new LinkedHashMap<>();
        exportBody.put("exportType", "REPORT");
        exportBody.put("fileType", "CSV");
        exportBody.put("exportName", "绩效报告导出");
        HttpResponse<String> exported = postJson(
                "/api/v1/performance/reports/exports", exportBody, token);
        assertThat(exported.statusCode()).as(exported.body()).isEqualTo(200);
        JsonNode exportData = MAPPER.readTree(exported.body()).get("data");
        String taskId = exportData.get("taskId").asText();
        assertThat(taskId).startsWith("rpt-");
        assertThat(exportData.get("state").asText()).isEqualTo("QUEUED");

        assertThat(queryLong("SELECT COUNT(*) FROM export_task WHERE TASK_ID = '" + taskId
                + "' AND USER_ID = 'alice' AND FUNCTION_CODE = 'REPORT_EXPORT'")).isEqualTo(1L);
        assertThat(queryLong("SELECT COUNT(*) FROM export_task WHERE TASK_ID = '" + taskId
                + "' AND REUSLT_FILE IS NOT NULL AND REUSLT_FILE <> ''")).isEqualTo(1L);
        String resultFile = queryString(
                "SELECT REUSLT_FILE FROM export_task WHERE TASK_ID = '" + taskId + "'");
        assertThat(Files.isRegularFile(Path.of(resultFile))).isTrue();
        String csv = Files.readString(Path.of(resultFile), StandardCharsets.UTF_8);
        assertThat(csv).contains("HIS_EXP").contains("导出报告");

        Map<String, Object> xlsxBody = new LinkedHashMap<>();
        xlsxBody.put("exportType", "PANEL");
        xlsxBody.put("fileType", "XLSX");
        xlsxBody.put("exportName", "面板导出");
        HttpResponse<String> xlsxExport = postJson(
                "/api/v1/performance/reports/exports", xlsxBody, token);
        assertThat(xlsxExport.statusCode()).as(xlsxExport.body()).isEqualTo(200);
        String xlsxTaskId = MAPPER.readTree(xlsxExport.body()).get("data").get("taskId").asText();
        String xlsxFile = queryString(
                "SELECT REUSLT_FILE FROM export_task WHERE TASK_ID = '" + xlsxTaskId + "'");
        assertThat(Files.isRegularFile(Path.of(xlsxFile))).isTrue();

        Map<String, Object> detailBody = new LinkedHashMap<>();
        detailBody.put("exportType", "DETAIL");
        detailBody.put("fileType", "CSV");
        detailBody.put("exportName", "组合绩效明细");
        detailBody.put("rows", List.of(Map.of("portId", "DEMO_PTL_001", "return1M", "0.0123")));
        HttpResponse<String> detailExport = postJson(
                "/api/v1/performance/reports/exports", detailBody, token);
        assertThat(detailExport.statusCode()).as(detailExport.body()).isEqualTo(200);
        assertThat(queryLong("SELECT COUNT(*) FROM export_task WHERE USER_ID = 'alice'")).isEqualTo(3L);

        HttpResponse<String> downloads = get(
                "/api/v1/platform/downloads?page=1&pageSize=20", token);
        assertThat(downloads.statusCode()).as(downloads.body()).isEqualTo(200);
        boolean visible = false;
        for (JsonNode record : MAPPER.readTree(downloads.body()).get("data").get("items")) {
            if (taskId.equals(record.get("taskId").asText())) {
                visible = true;
            }
        }
        assertThat(visible).isTrue();

        String serviceSource = Files.readString(
                Path.of("src/main/java/com/jxrisk/app/features/performance/report/ReportService.java"),
                StandardCharsets.UTF_8);
        assertThat(serviceSource).contains("HtmlSanitizer", "StreamExportWriter", "REUSLT_FILE",
                "EVENT_REPORT_CHANGED");
        String historySource = Files.readString(
                Path.of("src/main/java/com/jxrisk/app/features/performance/report/ReportHistoryRepository.java"),
                StandardCharsets.UTF_8);
        assertThat(historySource).contains("ptl_report_his_compliance_info", "clickHouseJdbcTemplate")
                .doesNotContain("SELECT *");
        String panelSource = Files.readString(
                Path.of("src/main/java/com/jxrisk/app/features/performance/report/ReportPanelRepository.java"),
                StandardCharsets.UTF_8);
        assertThat(panelSource).doesNotContain("SELECT *");
        String cardSource = Files.readString(
                Path.of("src/main/java/com/jxrisk/app/features/performance/report/ReportCardRepository.java"),
                StandardCharsets.UTF_8);
        assertThat(cardSource).doesNotContain("SELECT *");
        String templateSource = Files.readString(
                Path.of("src/main/java/com/jxrisk/app/features/performance/report/ReportTemplateRepository.java"),
                StandardCharsets.UTF_8);
        assertThat(templateSource).doesNotContain("SELECT *");
        String controllerSource = Files.readString(
                Path.of("src/main/java/com/jxrisk/app/features/performance/report/ReportController.java"),
                StandardCharsets.UTF_8);
        assertThat(controllerSource).contains("CurrentUserContext.currentUserId()")
                .doesNotContain("body.get(\"createUser\")");
    }

    @Test
    void t3c_3_04_dashboardWidgetContributesPerformanceSummaryCard() {
        DashboardWidgetExt widget = dashboardWidgets.stream()
                .filter(item -> PerformanceDashboardWidget.WIDGET_ID.equals(item.widgetId()))
                .findFirst()
                .orElseThrow();
        assertThat(widget.widgetId()).isEqualTo("performance-summary");
        assertThat(widget.order()).isEqualTo(20);
        assertThat(widget.enabled()).isTrue();
        assertThat(widget.title()).isNotBlank();
        assertThat(String.valueOf(widget.dataBinding().get("module"))).isEqualTo("performance");
    }

    // ------------------------------------------------------------------ http helpers

    private HttpResponse<String> postJson(String path, Object body, String bearer) throws Exception {
        String json = MAPPER.writeValueAsString(body == null ? Map.of() : body);
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(10))
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + bearer)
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
            for (String ddl : migrationStatements()) {
                st.execute(ddl);
            }
            st.execute("CREATE TABLE ptl_panel_info ("
                    + "PANEL_ID VARCHAR(32) PRIMARY KEY, PANEL_NAME VARCHAR(100) NOT NULL, "
                    + "PARENT_PANEL_ID VARCHAR(32), DIS_ORDER BIGINT, CONTENT CLOB, "
                    + "PANEL_TYPE VARCHAR(50) DEFAULT '01', PANEL_CLASSIFY VARCHAR(50), "
                    + "CREATE_USER VARCHAR(32), CREATE_DEPT VARCHAR(50), CREATE_TIME TIMESTAMP, "
                    + "UPDATE_USER VARCHAR(32), UPDATE_TIME TIMESTAMP, PORT_TYPE VARCHAR(2) DEFAULT '2', "
                    + "CONTENT_TYPE VARCHAR(2) DEFAULT '02', IS_DEFAULT INT DEFAULT 0, RELATE_ID VARCHAR(32))");
            st.execute("CREATE TABLE ptl_report_his_info ("
                    + "REPORT_ID VARCHAR(32) NOT NULL, PANEL_ID VARCHAR(32) NOT NULL, "
                    + "REPORT_NAME VARCHAR(256), CONTENT CLOB, CREATE_USER VARCHAR(32), "
                    + "CREATE_TIME TIMESTAMP, UPDATE_USER VARCHAR(32), UPDATE_TIME TIMESTAMP, "
                    + "CREATE_DEPT VARCHAR(32), REMARK VARCHAR(256), PRIMARY KEY (REPORT_ID, PANEL_ID))");
            st.execute("CREATE TABLE ptl_card_info ("
                    + "CARD_ID VARCHAR(32) PRIMARY KEY, CARD_NAME VARCHAR(100) NOT NULL, "
                    + "CARD_TYPE_1 VARCHAR(50), CARD_TYPE_2 VARCHAR(50), URL VARCHAR(200), "
                    + "THUMBNAIL_URL VARCHAR(200), WIDTH BIGINT, HEIGHT BIGINT, CREATE_USER VARCHAR(32), "
                    + "CREATE_TIME TIMESTAMP, UPDATE_USER VARCHAR(32), UPDATE_TIME TIMESTAMP, "
                    + "FILTER_DISPLAY_FIELD BIGINT DEFAULT 0, FILTER_FIELD_TYPE VARCHAR(50), "
                    + "CARD_TIPS CLOB, CREATE_DEPT VARCHAR(32), CAN_SET_DISPLAY_FIELD VARCHAR(50) DEFAULT 'N', "
                    + "CARD_DISPLAY_TYPE VARCHAR(10))");
            st.execute("CREATE TABLE ptl_card_comment_info ("
                    + "SEQ_NO VARCHAR(32) PRIMARY KEY, REPORT_ID VARCHAR(32) NOT NULL, CARD_ID VARCHAR(32), "
                    + "CARD_PROP VARCHAR(256) NOT NULL, COMMENT CLOB, CREATE_USER VARCHAR(32), "
                    + "CREATE_TIME TIMESTAMP, UPDATE_USER VARCHAR(32), UPDATE_TIME TIMESTAMP, "
                    + "CREATE_DEPT VARCHAR(32), REMARK VARCHAR(256))");
            st.execute("CREATE TABLE ptl_current_card_form_cols ("
                    + "CURRENT_CARD_ID VARCHAR(50) PRIMARY KEY, FORM_COLS CLOB, FORM_COLS_NAME CLOB, "
                    + "CREATE_USER VARCHAR(20), CREATE_DEPT VARCHAR(32), CREATE_TIME TIMESTAMP, "
                    + "UPDATE_USER VARCHAR(20), UPDATE_TIME TIMESTAMP, TYPE VARCHAR(50))");
            st.execute("CREATE TABLE tm_custom_template ("
                    + "ID VARCHAR(32) PRIMARY KEY, TEMPLATE_NAME VARCHAR(32), TEMPLATE_TYPE VARCHAR(64) NOT NULL, "
                    + "TEMPLATE_PURPOSE VARCHAR(64) NOT NULL, TEMPLATE_STR CLOB, VERSION BIGINT NOT NULL, "
                    + "TM_CREATER VARCHAR(32) NOT NULL, TM_CREATETIME VARCHAR(20), TM_UPDATER VARCHAR(32), "
                    + "TM_UPDATETIME VARCHAR(20))");
            st.execute("CREATE TABLE tm_chart_panel_collect ("
                    + "ID VARCHAR(32) PRIMARY KEY, PANEL_ID VARCHAR(32) NOT NULL, "
                    + "COLLECT_ORDER INT NOT NULL DEFAULT 0, IS_DEFAULT VARCHAR(1), "
                    + "TM_CREATETIME TIMESTAMP NOT NULL, TM_CREATER VARCHAR(32) NOT NULL, "
                    + "TM_ORGID VARCHAR(16) NOT NULL DEFAULT 'AUTO', TM_UPDATETIME TIMESTAMP, "
                    + "TM_UPDATER VARCHAR(32), TM_EFFECTFLAG VARCHAR(1) NOT NULL, TM_FIELD1 VARCHAR(32), "
                    + "TM_FIELD2 VARCHAR(64), TM_FIELD3 VARCHAR(128))");
            st.execute("CREATE TABLE ptl_kind_conf_info ("
                    + "PROD_KIND_ID VARCHAR(32) PRIMARY KEY, PROD_KIND_NAME VARCHAR(100) NOT NULL, "
                    + "INDEX_CODE VARCHAR(50), CONF_PARAMS CLOB, CREATE_USER VARCHAR(20) NOT NULL, "
                    + "CREATE_DEPT VARCHAR(32), CREATE_TIME TIMESTAMP NOT NULL, UPDATE_USER VARCHAR(20), "
                    + "UPDATE_TIME TIMESTAMP)");
            st.execute("CREATE TABLE export_task (TASK_ID VARCHAR(64) PRIMARY KEY, FUNCTION_NAME VARCHAR(128), "
                    + "FUNCTION_CODE VARCHAR(64), USER_ID VARCHAR(64), USER_NAME VARCHAR(128), "
                    + "FILE_TYPE VARCHAR(16), BUSINESS_PARAMS CLOB, VIEW_PARAMS VARCHAR(2000), "
                    + "PARAM_MD5 CHAR(32), STATUS VARCHAR(20), RETRY_COUNT INT DEFAULT 0, "
                    + "WORKER_NODE VARCHAR(256), REUSLT_FILE VARCHAR(1024), FILE_NAME VARCHAR(512), "
                    + "FILE_BYTE_SIZE BIGINT, FILE_SIZE VARCHAR(64), TOTAL_ROWS BIGINT, "
                    + "EXPORT_DURATION_MS BIGINT, DOWNLOAD_TIME TIMESTAMP, ERROR_CODE VARCHAR(64), "
                    + "ERROR_MESSAGE VARCHAR(2000), CREATED_TIME TIMESTAMP, UPDATE_TIME TIMESTAMP, "
                    + "LOCK_VERSION INT DEFAULT 0, DEL_FLAG TINYINT DEFAULT 0, DELETE_TIME TIMESTAMP)");
            st.execute("CREATE TABLE user_download_task (REQUEST_ID VARCHAR(64) PRIMARY KEY, "
                    + "USER_ID VARCHAR(32), FILE_NAME VARCHAR(64), FILE_DATA_SIZE INT, "
                    + "TOTAL_DATA_SIZE BIGINT, CURRENT_PROGRESS DECIMAL(30,4) DEFAULT 0, "
                    + "STATUS VARCHAR(32), CREATE_USER VARCHAR(20), CREATE_DEPT VARCHAR(32), "
                    + "CREATE_TIME TIMESTAMP, UPDATE_USER VARCHAR(20), UPDATE_TIME TIMESTAMP)");
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize portfolio report MySQL test database", ex);
        }
    }

    private static List<String> migrationStatements() throws Exception {
        String script;
        try (var in = PortfolioReportSliceTest.class.getResourceAsStream(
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
            st.execute("CREATE TABLE ptl_report_his_compliance_info ("
                    + "ID VARCHAR(64), REPORT_NAME VARCHAR(200), REPORT_TYPE VARCHAR(64), "
                    + "REPORT_CONTENT CLOB, CREATE_USER VARCHAR(64), CREATE_TIME TIMESTAMP, "
                    + "_sign INT DEFAULT 1)");
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize portfolio report ClickHouse test database", ex);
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
