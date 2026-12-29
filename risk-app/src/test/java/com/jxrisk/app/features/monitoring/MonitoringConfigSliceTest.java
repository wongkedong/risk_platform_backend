package com.jxrisk.app.features.monitoring;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxdatamid.plugin.dialect.clickhouse.ClickHouseCollapseWriter;
import com.jxdatamid.spi.dialect.DataSourceDialectSpi;
import com.jxrisk.app.features.monitoring.config.IndicatorService;
import com.jxrisk.app.features.monitoring.config.SpecificAssetService;
import com.jxrisk.app.platform.auth.JwtTokenProvider;
import com.jxrisk.app.platform.cache.CacheInvalidationService;
import com.jxrisk.ext.api.DomainEvent;
import com.jxrisk.ext.api.masterdata.MasterDataAssetCommand;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Duration;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(MonitoringConfigSliceTest.ClickHouseTestConfig.class)
class MonitoringConfigSliceTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String RANDOM = UUID.randomUUID().toString().replace("-", "");
    private static final String JDBC_URL = "jdbc:h2:mem:monitoring_" + RANDOM + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final String CK_JDBC_URL = "jdbc:h2:mem:monitoring_ck_" + RANDOM + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final List<String> PERMISSIONS = List.of(
            "md:portfolio:view", "md:portfolio:write", "md:asset:view", "md:asset:write");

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
        registry.add("jxdatamid.plugin-dir", () -> "./target/monitoring-test-empty-plugins");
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
    private PlatformTransactionManager platformTransactionManager;

    @Autowired
    private MasterDataAssetCommand masterDataAssetCommand;

    @Autowired
    private SpecificAssetService specificAssetService;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3)).build();

    private String token;

    @BeforeEach
    void setUp() throws Exception {
        token = jwtTokenProvider.generateAccessToken("alice", "ORG-ROOT", "N", PERMISSIONS);
        cacheInvalidationService.clearHistory();
        collapseWriter.clear();
        for (String table : List.of(
                "li_isup_indicator", "li_isup_indicator_para", "li_isup_indicator_para_dtl",
                "li_isup_fix_recode", "li_portfolio_indicator", "li_portfolio_package",
                "li_portfolio_package_dtl", "li_ptl_param_pool_config", "li_rule_info",
                "li_rule_indicator", "li_rule_pool_config", "li_individ_condition",
                "li_individ_condition_custom", "li_individ_condition_line",
                "li_individ_special_stage", "li_individ_asset_del", "li_individ_unite",
                "li_specific_asset_type", "jx_acl_cache_invalidation_log")) {
            execMySql("DELETE FROM " + table);
        }
        for (String table : List.of("dwd_ptl_info", "dwd_ast_info", "tag_five_classify")) {
            execCk("DELETE FROM " + table);
        }
    }

    @Test
    void t3b_1_01_createIndicatorParamAndPortfolioBindingUsesMySqlAndInvalidatesL1() throws Exception {
        Map<String, Object> indicator = new LinkedHashMap<>();
        indicator.put("indId", "IND_RATIO");
        indicator.put("indName", "流动性比例");
        indicator.put("indType", "LIQUIDITY");
        indicator.put("expr", "LIQUID_ASSET / TOTAL_ASSET");
        indicator.put("supType", "SUPERVISION");
        indicator.put("isEnabled", "是");
        HttpResponse<String> created = postJson("/api/v1/monitoring/config/indicators", indicator);
        assertThat(created.statusCode()).as(created.body()).isEqualTo(200);
        JsonNode createdData = MAPPER.readTree(created.body()).get("data");
        assertThat(createdData.get("indId").asText()).isEqualTo("IND_RATIO");
        assertThat(createdData.get("indName").asText()).isEqualTo("流动性比例");
        assertThat(queryMySqlString("SELECT IND_NAME FROM li_isup_indicator WHERE IND_ID = ?", "IND_RATIO"))
                .isEqualTo("流动性比例");
        assertThat(queryMySqlInt("SELECT COUNT(*) FROM li_isup_indicator WHERE IND_ID = 'IND_RATIO' "
                + "AND CREATE_USER = 'alice' AND CREATE_TIME IS NOT NULL AND UPDATE_TIME IS NOT NULL"))
                .isEqualTo(1);
        assertThat(cacheInvalidationService.getHistory())
                .anyMatch(r -> DomainEvent.EVENT_MONITORING_RULE_CHANGED.equals(r.eventType())
                        && "L1".equals(r.level()) && r.bizDates().contains(LocalDate.now().toString()));

        cacheInvalidationService.clearHistory();
        Map<String, Object> param = new LinkedHashMap<>();
        param.put("paraCode", "PARA_RATIO");
        param.put("paraName", "流动性比例参数");
        param.put("isForbid", "否");
        param.put("modelCode", "M1");
        param.put("paramDataType", "DECIMAL");
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("paraGranularity", "日终");
        detail.put("paraDisplayType", "SQL");
        detail.put("content", "SELECT 1 FROM dual");
        param.put("details", List.of(detail));
        Map<String, Object> fix = new LinkedHashMap<>();
        fix.put("content", "0.5");
        fix.put("validDate", "2026-12-29 00:00:00");
        param.put("fixRecords", List.of(fix));
        HttpResponse<String> savedParam = putJson("/api/v1/monitoring/config/indicators/params", param);
        assertThat(savedParam.statusCode()).as(savedParam.body()).isEqualTo(200);
        JsonNode paramData = MAPPER.readTree(savedParam.body()).get("data");
        assertThat(paramData.get("paraCode").asText()).isEqualTo("PARA_RATIO");
        assertThat(paramData.get("details").get(0).get("content").asText()).contains("SELECT 1");
        assertThat(paramData.get("fixRecords").get(0).get("content").asText()).isEqualTo("0.5");

        assertThat(queryMySqlString("SELECT CONTENT FROM li_isup_indicator_para_dtl "
                + "WHERE PARA_CODE = 'PARA_RATIO' AND PARA_GRANULARITY = '日终'"))
                .isEqualTo("SELECT 1 FROM dual");
        assertThat(queryMySqlInt("SELECT COUNT(*) FROM li_isup_fix_recode WHERE PARA_CODE = 'PARA_RATIO'"))
                .isEqualTo(1);
        assertThat(cacheInvalidationService.getHistory())
                .anyMatch(r -> DomainEvent.EVENT_MONITORING_RULE_CHANGED.equals(r.eventType())
                        && "L1".equals(r.level()));

        HttpResponse<String> fixRecords = get("/api/v1/monitoring/config/indicators/params/PARA_RATIO/fix-records");
        assertThat(fixRecords.statusCode()).isEqualTo(200);
        assertThat(MAPPER.readTree(fixRecords.body()).get("data").size()).isEqualTo(1);

        cacheInvalidationService.clearHistory();
        Map<String, Object> binding = new LinkedHashMap<>();
        binding.put("portfolioId", "PTL_M1");
        binding.put("indId", "IND_RATIO");
        binding.put("portfolioLevel", "单组合");
        binding.put("startDate", "2026-12-29");
        binding.put("endDate", "2027-12-29");
        HttpResponse<String> bound = postJson("/api/v1/monitoring/config/portfolio-indicators", binding);
        assertThat(bound.statusCode()).as(bound.body()).isEqualTo(200);
        assertThat(MAPPER.readTree(bound.body()).get("data").get("portfolioId").asText()).isEqualTo("PTL_M1");
        assertThat(queryMySqlString("SELECT PORTFOLIO_LEVEL FROM li_portfolio_indicator "
                + "WHERE PORTFOLIO_ID = 'PTL_M1' AND IND_ID = 'IND_RATIO'")).isEqualTo("单组合");
        assertThat(cacheInvalidationService.getHistory())
                .anyMatch(r -> DomainEvent.EVENT_MONITORING_RULE_CHANGED.equals(r.eventType())
                        && "L1".equals(r.level()));

        Map<String, Object> pkg = new LinkedHashMap<>();
        pkg.put("ptlBagId", "BAG_M1");
        pkg.put("ptlBagName", "流动性组合包");
        pkg.put("portfolioIds", List.of("PTL_M1"));
        HttpResponse<String> createdPkg = postJson("/api/v1/monitoring/config/packages", pkg);
        assertThat(createdPkg.statusCode()).as(createdPkg.body()).isEqualTo(200);
        assertThat(queryMySqlInt("SELECT COUNT(*) FROM li_portfolio_package_dtl WHERE PTL_BAG_ID = 'BAG_M1'"))
                .isEqualTo(1);

        Map<String, Object> autoRelate = new LinkedHashMap<>();
        autoRelate.put("indId", "IND_RATIO");
        autoRelate.put("ruleId", "RULE_M1");
        execMySql("INSERT INTO li_rule_info (RULE_ID, RULE_NAME, CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME) "
                + "VALUES ('RULE_M1', '自动关联规则', 'alice', CURRENT_TIMESTAMP, 'alice', CURRENT_TIMESTAMP)");
        execCk("INSERT INTO dwd_ptl_info (PORT_ID, PORT_NAME, START_DATE, END_DATE, CREATE_USER, CREATE_TIME, "
                        + "UPDATE_USER, UPDATE_TIME, INIT_NET_ASSET, CONBENCHMARK_DOWN, CASH_MANAGEMENT, "
                        + "WAREHOUSE_CONSTRUCTION, SINGLE_INVESTMENT, BRAND_TYPE, PRODUCT_TYPE, PRODUCT_DETAIL_TYPE, "
                        + "PRODUCT_FORM, EVALUATE_PROVIDING_FREQUENCY) "
                        + "VALUES ('PTL_AUTO', '自动关联组合', '2026-01-01', '2029-12-31', 'alice', CURRENT_TIMESTAMP, "
                        + "'alice', CURRENT_TIMESTAMP, 0, 0, 'N', 'N', 'N', '', '', '', '', '')");
        HttpResponse<String> related = postJson("/api/v1/monitoring/config/auto-relate/execute", autoRelate);
        assertThat(related.statusCode()).as(related.body()).isEqualTo(200);
        assertThat(MAPPER.readTree(related.body()).get("data").get("boundCount").asInt()).isEqualTo(1);
        assertThat(queryMySqlInt("SELECT COUNT(*) FROM li_portfolio_indicator "
                + "WHERE PORTFOLIO_ID = 'PTL_AUTO' AND IND_ID = 'IND_RATIO'")).isEqualTo(1);
    }

    @Test
    void t3b_1_02_specificAssetSyncsClickHouseAfterCommitAndSkipsOnRollback() throws Exception {
        Map<String, Object> create = new LinkedHashMap<>();
        create.put("specificId", "SPA_1");
        create.put("branch", 1);
        create.put("type1", "A");
        create.put("finprodId", "SEC_1");
        create.put("isFlowLimited", "N");
        create.put("isEarlyWithdrawals", "N");
        HttpResponse<String> created = postJson("/api/v1/monitoring/config/specific-assets", create);
        assertThat(created.statusCode()).as(created.body()).isEqualTo(200);
        assertThat(queryMySqlString("SELECT TYPE_1 FROM li_specific_asset_type WHERE SPECIFIC_ID = 'SPA_1'"))
                .isEqualTo("A");
        DataSourceDialectSpi.BatchWritePlan firstPlan =
                collapseWriter.latest("li_specific_asset_type").orElseThrow();
        assertThat(firstPlan.operation()).isEqualTo(DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPSERT);
        assertThat(firstPlan.keyColumns()).containsExactly("SPECIFIC_ID");
        Map<String, Object> firstRow = firstPlan.rows().get(0);
        assertThat(firstRow.get("SPECIFIC_ID")).isEqualTo("SPA_1");
        assertThat(firstRow.get("TYPE_1")).isEqualTo("A");
        assertThat(firstPlan.columns()).hasSize(18);

        Map<String, Object> update = new LinkedHashMap<>();
        update.put("type1", "B");
        update.put("type2", "B2");
        HttpResponse<String> updated = putJson("/api/v1/monitoring/config/specific-assets/SPA_1", update);
        assertThat(updated.statusCode()).as(updated.body()).isEqualTo(200);
        assertThat(queryMySqlString("SELECT TYPE_1 FROM li_specific_asset_type WHERE SPECIFIC_ID = 'SPA_1'"))
                .isEqualTo("B");
        DataSourceDialectSpi.BatchWritePlan secondPlan =
                collapseWriter.latest("li_specific_asset_type").orElseThrow();
        assertThat(secondPlan.rows().get(0).get("TYPE_1")).isEqualTo("B");
        assertThat(secondPlan.rows().get(0).get("TYPE_2")).isEqualTo("B2");

        collapseWriter.clear();
        TransactionTemplate transactionTemplate = new TransactionTemplate(platformTransactionManager);
        transactionTemplate.execute(status -> {
            specificAssetService.create(new SpecificAssetService.SpecificAssetRequest(
                    "SPA_ROLLBACK", 2, "ROLLBACK", null, null, null, null,
                    null, null, null, null, "N", "N"), "alice");
            status.setRollbackOnly();
            return null;
        });
        assertThat(queryMySqlInt("SELECT COUNT(*) FROM li_specific_asset_type WHERE SPECIFIC_ID = 'SPA_ROLLBACK'"))
                .isZero();
        assertThat(collapseWriter.latest("li_specific_asset_type")).isEmpty();
    }

    @Test
    void t3b_1_03_deleteGuardBlocksReferencedPortfolioWith409And61001() throws Exception {
        execCk("INSERT INTO dwd_ptl_info (PORT_ID, PORT_NAME, START_DATE, END_DATE, CREATE_USER, CREATE_TIME, "
                + "UPDATE_USER, UPDATE_TIME, INIT_NET_ASSET, CONBENCHMARK_DOWN, CASH_MANAGEMENT, "
                + "WAREHOUSE_CONSTRUCTION, SINGLE_INVESTMENT, BRAND_TYPE, PRODUCT_TYPE, PRODUCT_DETAIL_TYPE, "
                + "PRODUCT_FORM, EVALUATE_PROVIDING_FREQUENCY) "
                + "VALUES ('PTL_GUARD', '受保护组合', '2026-01-01', '2029-12-31', 'alice', CURRENT_TIMESTAMP, "
                + "'alice', CURRENT_TIMESTAMP, 0, 0, 'N', 'N', 'N', '', '', '', '', '')");

        Map<String, Object> indicator = new LinkedHashMap<>();
        indicator.put("indId", "IND_GUARD");
        indicator.put("indName", "守卫测试指标");
        indicator.put("indType", "LIMIT");
        indicator.put("expr", "A / B");
        indicator.put("supType", "INTERNAL");
        assertThat(postJson("/api/v1/monitoring/config/indicators", indicator).statusCode()).isEqualTo(200);
        Map<String, Object> binding = new LinkedHashMap<>();
        binding.put("portfolioId", "PTL_GUARD");
        binding.put("indId", "IND_GUARD");
        binding.put("portfolioLevel", "单组合");
        assertThat(postJson("/api/v1/monitoring/config/portfolio-indicators", binding).statusCode()).isEqualTo(200);

        HttpResponse<String> deleted = delete("/api/v1/md/portfolios/PTL_GUARD?bizDate=2026-12-29");
        assertThat(deleted.statusCode()).as(deleted.body()).isEqualTo(409);
        assertThat(MAPPER.readTree(deleted.body()).get("code").asText()).isEqualTo("61001");
        assertThat(executeCkCount("SELECT COUNT(*) FROM dwd_ptl_info WHERE PORT_ID = 'PTL_GUARD'"))
                .isEqualTo(1);

        execCk("INSERT INTO dwd_ast_info (SEC_ID, SEC_NAME, START_DATE, END_DATE, CREATE_USER, CREATE_TIME, "
                + "UPDATE_USER, UPDATE_TIME, COL_RATE, REPO_INITIAL_DATE, REPO_DUE_DATE) "
                + "VALUES ('SEC_GUARD', '受保护标的', '2026-01-01', '2029-12-31', 'alice', CURRENT_TIMESTAMP, "
                + "'alice', CURRENT_TIMESTAMP, 0, '1970-01-01', '1970-01-01')");
        Map<String, Object> excluded = new LinkedHashMap<>();
        excluded.put("prtBagId", "PTL_GUARD");
        excluded.put("indId", "IND_GUARD");
        excluded.put("startDate", "2026-12-29");
        excluded.put("endDate", "2026-12-29");
        excluded.put("finprodId", "SEC_GUARD");
        HttpResponse<String> excludedCreated =
                postJson("/api/v1/monitoring/config/individ/excluded-assets", excluded);
        assertThat(excludedCreated.statusCode()).as(excludedCreated.body()).isEqualTo(200);

        HttpResponse<String> deletedAsset = delete("/api/v1/md/assets/SEC_GUARD?bizDate=2026-12-29");
        assertThat(deletedAsset.statusCode()).as(deletedAsset.body()).isEqualTo(409);
        assertThat(MAPPER.readTree(deletedAsset.body()).get("code").asText()).isEqualTo("61001");
        assertThat(executeCkCount("SELECT COUNT(*) FROM dwd_ast_info WHERE SEC_ID = 'SEC_GUARD'"))
                .isEqualTo(1);
    }

    @Test
    void t3b_1_04_otherIndividuationAndMasterDataCommandWriteBackWork() throws Exception {
        Map<String, Object> condition = new LinkedHashMap<>();
        condition.put("conditionId", "CND_1");
        condition.put("prtBagId", "BAG_I1");
        condition.put("indId", "IND_I1");
        condition.put("conditionItem", "ITEM_1");
        condition.put("controlType", "GT");
        condition.put("valueStr", new BigDecimal("10.5"));
        condition.put("valueEnd", new BigDecimal("20"));
        Map<String, Object> custom = new LinkedHashMap<>();
        custom.put("conditionItem", "ITEM_1");
        custom.put("conditionName", "自定义条件");
        custom.put("conditionUnit", "%");
        custom.put("conditionType", "NUMBER");
        custom.put("content", "content");
        condition.put("custom", custom);
        Map<String, Object> line = new LinkedHashMap<>();
        line.put("conditionItem", "ITEM_1");
        line.put("controlType", "GT");
        line.put("valueStr", new BigDecimal("1"));
        line.put("warnCond", "W");
        line.put("approveCond", "A");
        line.put("foulCond", "F");
        condition.put("lines", List.of(line));
        HttpResponse<String> cond = postJson("/api/v1/monitoring/config/individ/conditions", condition);
        assertThat(cond.statusCode()).as(cond.body()).isEqualTo(200);
        assertThat(queryMySqlInt("SELECT COUNT(*) FROM li_individ_condition WHERE CONDITION_ID = 'CND_1'"))
                .isEqualTo(1);
        assertThat(queryMySqlInt("SELECT COUNT(*) FROM li_individ_condition_custom WHERE CONDITION_ITEM = 'ITEM_1'"))
                .isEqualTo(1);
        assertThat(queryMySqlInt("SELECT COUNT(*) FROM li_individ_condition_line WHERE PRT_BAG_ID = 'BAG_I1'"))
                .isEqualTo(1);

        Map<String, Object> stage = new LinkedHashMap<>();
        stage.put("uniteId", "STG_1");
        stage.put("prtBagId", "BAG_I1");
        stage.put("indId", "IND_I1");
        stage.put("startDate", "2026-12-29");
        stage.put("endDate", "2027-01-29");
        stage.put("uniteType", "特殊阶段");
        HttpResponse<String> stageResp = postJson("/api/v1/monitoring/config/individ/special-stages", stage);
        assertThat(stageResp.statusCode()).as(stageResp.body()).isEqualTo(200);
        assertThat(queryMySqlString("SELECT UNITE_TYPE FROM li_individ_special_stage WHERE UNITE_ID = 'STG_1'"))
                .isEqualTo("特殊阶段");

        Map<String, Object> unite = new LinkedHashMap<>();
        unite.put("uniteId", "UNT_1");
        unite.put("prtBagId", "BAG_I1");
        unite.put("indId", "IND_I1");
        unite.put("remark", "联合设置");
        HttpResponse<String> uniteResp = postJson("/api/v1/monitoring/config/individ/unites", unite);
        assertThat(uniteResp.statusCode()).as(uniteResp.body()).isEqualTo(200);

        execCk("INSERT INTO dwd_ast_info (SEC_ID, SEC_NAME, START_DATE, END_DATE, CREATE_USER, CREATE_TIME, "
                + "UPDATE_USER, UPDATE_TIME, COL_RATE, REPO_INITIAL_DATE, REPO_DUE_DATE) "
                + "VALUES ('SEC_CD', '五级回写标的', '2026-01-01', '2029-12-31', 'alice', CURRENT_TIMESTAMP, "
                + "'alice', CURRENT_TIMESTAMP, 0, '1970-01-01', '1970-01-01')");
        collapseWriter.clear();
        cacheInvalidationService.clearHistory();
        masterDataAssetCommand.updateFiveLevelAttributes(
                new MasterDataAssetCommand.FiveLevelAttributes(
                        "SEC_CD", LocalDate.of(2026, 12, 29), "3", "R3", "alice"));
        DataSourceDialectSpi.BatchWritePlan astPlan = collapseWriter.latest("dwd_ast_info").orElseThrow();
        assertThat(astPlan.operation()).isEqualTo(DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPDATE);
        assertThat(astPlan.columns()).contains("G06_TYPE5", "ASET_RISK_LVL_CODE");
        Map<String, Object> astRow = astPlan.rows().get(0);
        assertThat(astRow.get("G06_TYPE5")).isEqualTo("3");
        assertThat(astRow.get("ASET_RISK_LVL_CODE")).isEqualTo("R3");
        assertThat(cacheInvalidationService.getHistory())
                .anyMatch(r -> "MASTERDATA_ASSET_CHANGED".equals(r.eventType()) && "L1".equals(r.level()));
    }

    // ------------------------------------------------------------------ helpers

    private HttpResponse<String> postJson(String path, Object body) throws Exception {
        return sendJson("POST", path, body);
    }

    private void postJsonUnchecked(String path, Object body) {
        try {
            sendJson("POST", path, body);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private HttpResponse<String> putJson(String path, Object body) throws Exception {
        return sendJson("PUT", path, body);
    }

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + token)
                .GET().build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> delete(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + token)
                .DELETE().build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> sendJson(String method, String path, Object body) throws Exception {
        String json = MAPPER.writeValueAsString(body == null ? Map.of() : body);
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + token)
                .method(method, HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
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
            throw new IllegalStateException("Failed to initialize monitoring test database", ex);
        }
    }

    private static List<String> migrationStatements() throws Exception {
        String script;
        try (var in = MonitoringConfigSliceTest.class.getResourceAsStream(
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
                "CREATE TABLE li_isup_indicator (IND_ID VARCHAR(32) PRIMARY KEY, IND_NAME VARCHAR(200), "
                        + "IND_TYPE VARCHAR(50), EXPR CLOB, SUP_TYPE VARCHAR(50), TIME_POINT VARCHAR(50), "
                        + "SUP_FREQUENCY VARCHAR(50), SUP_DIRECTION VARCHAR(50), WARN_COND CLOB, "
                        + "APPROVE_COND CLOB, FOUL_COND CLOB, IS_ADJUST VARCHAR(50), ADJUST INT, "
                        + "IS_ENABLED VARCHAR(50), MEMO CLOB, CREATE_USER VARCHAR(20), CREATE_DEPT VARCHAR(32), "
                        + "CREATE_TIME TIMESTAMP, UPDATE_USER VARCHAR(20), UPDATE_TIME TIMESTAMP, "
                        + "IS_EXCP_WHEN_DIV_ZERO VARCHAR(50), COMPARE_DAYS INT, IS_DISPLAY_ORIGINAL VARCHAR(50), "
                        + "STATUS VARCHAR(50), li_ind_label VARCHAR(256), INDEX_STYLE_CLASSIFY VARCHAR(50), "
                        + "ADJUSTCALENDAR VARCHAR(10), PENETRATION_RULE VARCHAR(20), RISK_CATE VARCHAR(200), "
                        + "METRIC_PROP VARCHAR(200), METRIC_FREQ VARCHAR(200), LEAD_MANAGE VARCHAR(200), "
                        + "RESPONSIBLE_DEPART VARCHAR(200), REGULATORY_REQUIRE VARCHAR(200), "
                        + "DECIMAL_METHOD VARCHAR(50), IND_NUMBER VARCHAR(50))",
                "CREATE TABLE li_isup_indicator_para (PARA_CODE VARCHAR(32) PRIMARY KEY, "
                        + "PARA_NAME VARCHAR(200), IS_FORBID VARCHAR(50), FORBID_ENUM CLOB, "
                        + "CREATE_USER VARCHAR(20), CREATE_DEPT VARCHAR(32), CREATE_TIME TIMESTAMP, "
                        + "UPDATE_USER VARCHAR(20), UPDATE_TIME TIMESTAMP, MODEL_CODE VARCHAR(32), "
                        + "MODEL_VALUE VARCHAR(32), IS_UP_REDIS VARCHAR(50), PARAM_DATA_TYPE VARCHAR(50))",
                "CREATE TABLE li_isup_indicator_para_dtl (PARA_CODE VARCHAR(32), "
                        + "PARA_GRANULARITY VARCHAR(50), PARA_DISPLAY_TYPE VARCHAR(50), CONTENT CLOB, "
                        + "REDIS_FIELD CLOB, IS_FRESH_CAN_TRD VARCHAR(50), CREATE_USER VARCHAR(20), "
                        + "CREATE_DEPT VARCHAR(32), CREATE_TIME TIMESTAMP, UPDATE_USER VARCHAR(20), "
                        + "UPDATE_TIME TIMESTAMP, PRIMARY KEY (PARA_CODE, PARA_GRANULARITY))",
                "CREATE TABLE li_isup_fix_recode (PARA_CODE VARCHAR(32), CONTENT CLOB, "
                        + "VALID_DATE TIMESTAMP, NOTIFY_DATE TIMESTAMP, CREATE_USER VARCHAR(20), "
                        + "CREATE_DEPT VARCHAR(32), CREATE_TIME TIMESTAMP, UPDATE_USER VARCHAR(20), "
                        + "UPDATE_TIME TIMESTAMP, PRIMARY KEY (PARA_CODE, VALID_DATE))",
                "CREATE TABLE li_portfolio_indicator (PORTFOLIO_ID VARCHAR(32), IND_ID VARCHAR(32), "
                        + "PORTFOLIO_LEVEL VARCHAR(50), START_DATE TIMESTAMP, END_DATE TIMESTAMP, "
                        + "CREATE_USER VARCHAR(20), CREATE_DEPT VARCHAR(32), CREATE_TIME TIMESTAMP, "
                        + "UPDATE_USER VARCHAR(20), UPDATE_TIME TIMESTAMP, CAPITAL_SOURCE VARCHAR(20), "
                        + "INPUT_TYPE VARCHAR(10), PRIMARY KEY (PORTFOLIO_ID, IND_ID))",
                "CREATE TABLE li_portfolio_package (PTL_BAG_ID VARCHAR(32) PRIMARY KEY, "
                        + "PTL_BAG_NAME VARCHAR(200), CREATE_USER VARCHAR(20), CREATE_DEPT VARCHAR(32), "
                        + "CREATE_TIME TIMESTAMP, UPDATE_USER VARCHAR(20), UPDATE_TIME TIMESTAMP)",
                "CREATE TABLE li_portfolio_package_dtl (PTL_BAG_ID VARCHAR(32), PORTFOLIO_ID VARCHAR(32), "
                        + "CREATE_USER VARCHAR(20), CREATE_DEPT VARCHAR(32), CREATE_TIME TIMESTAMP, "
                        + "UPDATE_USER VARCHAR(20), UPDATE_TIME TIMESTAMP, INPUT_TYPE VARCHAR(10), "
                        + "PRIMARY KEY (PTL_BAG_ID, PORTFOLIO_ID))",
                "CREATE TABLE li_ptl_param_pool_config (PTL_BAG_ID VARCHAR(32), LINK_SIGN VARCHAR(50), "
                        + "CLASSIFY_DIMENSION VARCHAR(50), CLASSIFY_DIMENSION_VAL VARCHAR(200), "
                        + "PARAM_NUM INT, CREATE_USER VARCHAR(20), CREATE_DEPT VARCHAR(32), "
                        + "CREATE_TIME TIMESTAMP, UPDATE_USER VARCHAR(20), UPDATE_TIME TIMESTAMP, "
                        + "PRIMARY KEY (PTL_BAG_ID, CLASSIFY_DIMENSION))",
                "CREATE TABLE li_rule_info (RULE_ID VARCHAR(32) PRIMARY KEY, RULE_NAME VARCHAR(200), "
                        + "CREATE_USER VARCHAR(20), CREATE_DEPT VARCHAR(32), CREATE_TIME TIMESTAMP, "
                        + "UPDATE_USER VARCHAR(20), UPDATE_TIME TIMESTAMP)",
                "CREATE TABLE li_rule_indicator (RULE_ID VARCHAR(32), IND_ID VARCHAR(32), "
                        + "CREATE_USER VARCHAR(20), CREATE_DEPT VARCHAR(32), CREATE_TIME TIMESTAMP, "
                        + "UPDATE_USER VARCHAR(20), UPDATE_TIME TIMESTAMP, PRIMARY KEY (RULE_ID, IND_ID))",
                "CREATE TABLE li_rule_pool_config (RULE_ID VARCHAR(32), CLASSIFY_DIMENSION VARCHAR(50), "
                        + "CLASSIFY_DIMENSION_VAL VARCHAR(200), LINK_SIGN VARCHAR(50), PARAM_NUM INT, "
                        + "CREATE_USER VARCHAR(20), CREATE_DEPT VARCHAR(32), CREATE_TIME TIMESTAMP, "
                        + "UPDATE_USER VARCHAR(20), UPDATE_TIME TIMESTAMP, "
                        + "PRIMARY KEY (RULE_ID, CLASSIFY_DIMENSION))",
                "CREATE TABLE li_individ_condition (CONDITION_ID VARCHAR(32) PRIMARY KEY, "
                        + "PRT_BAG_ID VARCHAR(32), IND_ID VARCHAR(32), CONDITION_ITEM VARCHAR(50), "
                        + "CONTROL_TYPE VARCHAR(50), VALUE_STR DECIMAL(30,4), VALUE_END DECIMAL(30,4), "
                        + "CREATE_USER VARCHAR(20), CREATE_DEPT VARCHAR(32), CREATE_TIME TIMESTAMP, "
                        + "UPDATE_USER VARCHAR(20), UPDATE_TIME TIMESTAMP)",
                "CREATE TABLE li_individ_condition_custom (CONDITION_ITEM VARCHAR(50) PRIMARY KEY, "
                        + "CONDITION_NAME VARCHAR(200), CONDITION_UNIT VARCHAR(50), "
                        + "CONDITION_TYPE VARCHAR(50), CONTENT CLOB, CREATE_USER VARCHAR(20), "
                        + "CREATE_DEPT VARCHAR(32), CREATE_TIME TIMESTAMP, UPDATE_USER VARCHAR(20), "
                        + "UPDATE_TIME TIMESTAMP)",
                "CREATE TABLE li_individ_condition_line (CONDITION_ID VARCHAR(32) PRIMARY KEY, "
                        + "PRT_BAG_ID VARCHAR(32), IND_ID VARCHAR(32), CONDITION_ITEM VARCHAR(50), "
                        + "CONTROL_TYPE VARCHAR(50), VALUE_STR DECIMAL(30,14), VALUE_END DECIMAL(30,14), "
                        + "WARN_COND CLOB, APPROVE_COND CLOB, FOUL_COND CLOB, IS_BAG_CALC VARCHAR(50), "
                        + "CREATE_USER VARCHAR(20), CREATE_DEPT VARCHAR(32), CREATE_TIME TIMESTAMP, "
                        + "UPDATE_USER VARCHAR(20), UPDATE_TIME TIMESTAMP)",
                "CREATE TABLE li_individ_special_stage (UNITE_ID VARCHAR(32) PRIMARY KEY, "
                        + "PRT_BAG_ID VARCHAR(32), IND_ID VARCHAR(32), START_DATE TIMESTAMP, "
                        + "END_DATE TIMESTAMP, UNITE_TYPE VARCHAR(50), FINPROD_ID VARCHAR(50), "
                        + "WARN_COND CLOB, APPROVE_COND CLOB, FOUL_COND CLOB, CREATE_USER VARCHAR(20), "
                        + "CREATE_DEPT VARCHAR(32), CREATE_TIME TIMESTAMP, UPDATE_USER VARCHAR(20), "
                        + "UPDATE_TIME TIMESTAMP)",
                "CREATE TABLE li_individ_asset_del (DEL_ID VARCHAR(32) PRIMARY KEY, "
                        + "PRT_BAG_ID VARCHAR(32), IND_ID VARCHAR(32), START_DATE TIMESTAMP, "
                        + "END_DATE TIMESTAMP, FINPROD_ID VARCHAR(50), CREATE_USER VARCHAR(20), "
                        + "CREATE_DEPT VARCHAR(32), CREATE_TIME TIMESTAMP, UPDATE_USER VARCHAR(20), "
                        + "UPDATE_TIME TIMESTAMP)",
                "CREATE TABLE li_individ_unite (UNITE_ID VARCHAR(32), PRT_BAG_ID VARCHAR(32), "
                        + "IND_ID VARCHAR(32), REMARK CLOB, CREATE_USER VARCHAR(20), CREATE_DEPT VARCHAR(32), "
                        + "CREATE_TIME TIMESTAMP, UPDATE_USER VARCHAR(20), UPDATE_TIME TIMESTAMP, "
                        + "PRIMARY KEY (UNITE_ID, PRT_BAG_ID, IND_ID))",
                "CREATE TABLE li_specific_asset_type (SPECIFIC_ID VARCHAR(32) PRIMARY KEY, "
                        + "BRANCH INT, TYPE_1 VARCHAR(32), TYPE_2 VARCHAR(32), TYPE_3 VARCHAR(32), "
                        + "TYPE_4 VARCHAR(32), FINPROD_ID VARCHAR(50), IS_BADASSET VARCHAR(32), "
                        + "IS_UNLISTEDEQUITY VARCHAR(32), IS_REGULATION VARCHAR(32), CREATE_USER VARCHAR(20), "
                        + "CREATE_DEPT VARCHAR(32), CREATE_TIME TIMESTAMP, UPDATE_USER VARCHAR(20), "
                        + "UPDATE_TIME TIMESTAMP, IS_CREDIT_ASSET VARCHAR(32), IS_FLOW_LIMITED VARCHAR(50), "
                        + "IS_EARLY_WITHDRAWALS VARCHAR(1))");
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
            st.execute("CREATE TABLE dwd_ast_info (SEC_ID VARCHAR(64), SEC_NAME VARCHAR(200), "
                    + "SEC_ABBR VARCHAR(200), SEC_TYPE VARCHAR(64), SEC_TYPE2 VARCHAR(64), "
                    + "SEC_TYPE3 VARCHAR(64), CCY VARCHAR(16), CUSTOMER_NAME VARCHAR(200), "
                    + "TRADE_MARKET VARCHAR(64), RISK_RATING VARCHAR(64), START_DATE DATE, "
                    + "END_DATE DATE, VDATE DATE, MDATE DATE, MARKET_ID VARCHAR(64), "
                    + "EXTERNAL_ID VARCHAR(64), DATASOURCE_TYPE VARCHAR(32), OPEN_TYPE VARCHAR(32), "
                    + "BOARD VARCHAR(64), OUPON_SPECIES VARCHAR(64), STOCT_INVEST_NATURE VARCHAR(64), "
                    + "CHENG_TOU_ELVEL VARCHAR(64), CHENG_TOU_FALG VARCHAR(64), "
                    + "COL_RATE DECIMAL(30,14), REPO_INITIAL_DATE DATE, REPO_DUE_DATE DATE, "
                    + "IS_MODIFY VARCHAR(8), CREATE_USER VARCHAR(50), CREATE_TIME TIMESTAMP, "
                    + "UPDATE_USER VARCHAR(50), UPDATE_TIME TIMESTAMP, _sign INT DEFAULT 1)");
            st.execute("CREATE TABLE tag_five_classify (SEC_ID VARCHAR(64), FUND_SORCE VARCHAR(64), "
                    + "ACCT_TYPE VARCHAR(64), ASSET_MAN_DEPT VARCHAR(64), _sign INT DEFAULT 1)");
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize monitoring ClickHouse test database", ex);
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
        return queryInt(JDBC_URL, sql, params);
    }

    private static int executeCkCount(String sql, Object... params) throws Exception {
        return queryInt(CK_JDBC_URL, sql, params);
    }

    private static int queryInt(String url, String sql, Object... params) throws Exception {
        try (Connection conn = DriverManager.getConnection(url, "sa", "");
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

    private static void bind(PreparedStatement ps, Object... params) throws Exception {
        for (int i = 0; i < params.length; i++) {
            ps.setObject(i + 1, params[i]);
        }
    }
}
