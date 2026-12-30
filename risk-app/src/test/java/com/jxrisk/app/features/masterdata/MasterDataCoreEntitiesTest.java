package com.jxrisk.app.features.masterdata;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxdatamid.plugin.dialect.clickhouse.ClickHouseCollapseWriter;
import com.jxdatamid.spi.dialect.DataSourceDialectSpi;
import com.jxdatamid.spi.infra.CacheEnvelope;
import com.jxrisk.app.features.masterdata.config.BenchmarkService;
import com.jxrisk.app.features.masterdata.market.ForeignDerivativeRepository;
import com.jxrisk.app.platform.auth.JwtTokenProvider;
import com.jxrisk.app.platform.cache.CacheInvalidationService;
import com.jxrisk.app.platform.cache.CacheKeyBuilder;
import com.jxrisk.app.platform.cache.CaffeineResultCache;
import com.jxrisk.ext.api.EntityDeleteGuardExt;
import com.jxrisk.ext.api.masterdata.AssetSummary;
import com.jxrisk.ext.api.masterdata.BenchmarkSummary;
import com.jxrisk.ext.api.masterdata.ClassNodeView;
import com.jxrisk.ext.api.masterdata.LabelView;
import com.jxrisk.ext.api.masterdata.MasterDataReadContract;
import com.jxrisk.ext.api.masterdata.PortfolioSummary;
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
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "features.monitoring.enabled=false",
                "features.fivelevel.enabled=false",
                "features.threelist.enabled=false",
                "features.performance.enabled=false",
                "features.stresstest.enabled=false"
        })
@Import(MasterDataCoreEntitiesTest.ClickHouseTestConfig.class)
class MasterDataCoreEntitiesTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String RANDOM = UUID.randomUUID().toString().replace("-", "");
    private static final String JDBC_URL = "jdbc:h2:mem:md_core_" + RANDOM + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final String CK_JDBC_URL = "jdbc:h2:mem:md_core_ck_" + RANDOM + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final String BIZ_DATE = "2026-12-29";
    private static final List<String> PERMISSIONS = List.of(
            "md:portfolio:view", "md:portfolio:write",
            "md:asset:view", "md:asset:write",
            "md:benchmark:view", "md:benchmark:write",
            "md:class:view", "md:label:view",
            "md:curve:view", "md:derivative:view",
            "md:leadperson:view", "md:leadperson:write");

    private static final List<String> PTL_NON_NULL = List.of(
            "PORT_ID", "START_DATE", "CREATE_USER", "CREATE_TIME", "UPDATE_USER", "UPDATE_TIME",
            "AGENCY", "SALEAREA", "ASSIST_MANAGERS", "INIT_NET_ASSET", "CASH_MANAGEMENT",
            "WAREHOUSE_CONSTRUCTION", "SINGLE_INVESTMENT", "BRAND_TYPE", "PRODUCT_TYPE",
            "PRODUCT_DETAIL_TYPE", "PRODUCT_FORM", "CONBENCHMARK_DOWN",
            "EVALUATE_PROVIDING_FREQUENCY");

    private static final List<String> AST_NON_NULL = List.of(
            "SEC_ID", "START_DATE", "END_DATE", "CREATE_USER", "CREATE_TIME", "UPDATE_USER",
            "UPDATE_TIME", "COL_RATE", "REPO_INITIAL_DATE", "REPO_DUE_DATE");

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
        registry.add("jxdatamid.plugin-dir", () -> "./target/md-core-empty-plugins");
    }

    @LocalServerPort
    private int port;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private CaffeineResultCache resultCache;

    @Autowired
    private CacheInvalidationService cacheInvalidationService;

    @Autowired
    private MasterDataReadContract masterDataReadContract;

    @Autowired
    private BenchmarkService benchmarkService;

    @Autowired
    private ForeignDerivativeRepository foreignDerivativeRepository;

    @Autowired
    private ClickHouseTestConfig.CapturingCollapseWriter collapseWriter;

    @MockitoBean
    private EntityDeleteGuardExt deleteGuardExt;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3)).build();

    private String token;

    @BeforeEach
    void setUp() throws Exception {
        token = jwtTokenProvider.generateAccessToken("alice", "ORG-ROOT", "N", PERMISSIONS);
        resultCache.evictByNamespace("default");
        cacheInvalidationService.clearHistory();
        collapseWriter.clear();
        for (String table : List.of("jx_acl_cache_invalidation_log", "cjc_class_info", "cjc_label_info",
                "benchmark_scheme", "benchmark_effective_date", "benchmark_config",
                "invest_pool_list_log", "tm_card_grp", "tm_card")) {
            execMySql("DELETE FROM " + table);
        }
        for (String table : List.of("dwd_ptl_info", "dwd_ast_info", "dwd_ast_open_plan",
                "dwd_ast_risk_free_rate", "tag_foreign_derivative")) {
            execCk("DELETE FROM " + table);
        }
    }

    @Test
    void t3a_3_01_portfolioAndAssetCollapsePlansBindArraysAndFillNonNullDefaults() throws Exception {
        Map<String, Object> portfolio = new LinkedHashMap<>();
        portfolio.put("portId", "PTL_T1");
        portfolio.put("portName", "测试组合");
        portfolio.put("startDate", BIZ_DATE);
        portfolio.put("agency", List.of("AGENCY_A", "AGENCY_B"));
        portfolio.put("saleArea", List.of("SH"));
        portfolio.put("assistManagers", List.of("alice", "bob"));
        portfolio.put("initNetAsset", new BigDecimal("1000.50"));
        HttpResponse<String> createdPortfolio = postJson("/api/v1/md/portfolios", portfolio);
        assertThat(createdPortfolio.statusCode()).isEqualTo(200);
        JsonNode portfolioData = MAPPER.readTree(createdPortfolio.body()).get("data");
        assertThat(portfolioData.get("portId").asText()).isEqualTo("PTL_T1");
        assertThat(portfolioData.get("agency").size()).isEqualTo(2);

        DataSourceDialectSpi.BatchWritePlan ptlPlan =
                collapseWriter.latest("dwd_ptl_info").orElseThrow();
        assertThat(ptlPlan.operation()).isEqualTo(DataSourceDialectSpi.BatchWritePlan.WriteOperation.INSERT);
        assertThat(ptlPlan.keyColumns()).containsExactly("PORT_ID", "START_DATE");
        Map<String, Object> ptlRow = ptlPlan.rows().get(0);
        assertThat(ptlRow.get("AGENCY")).isInstanceOf(String[].class);
        assertThat((String[]) ptlRow.get("AGENCY")).containsExactly("AGENCY_A", "AGENCY_B");
        assertThat(ptlRow.get("SALEAREA")).isInstanceOf(String[].class);
        assertThat(ptlRow.get("ASSIST_MANAGERS")).isInstanceOf(String[].class);
        for (String column : PTL_NON_NULL) {
            assertThat(ptlRow.get(column)).as("non-null dwd_ptl_info column " + column).isNotNull();
        }
        assertThat(ptlRow).containsKeys("CON_BENCHMARK_DOWN", "CONBENCHMARK_DOWN",
                "CALEDAR_TYPE", "SPV_IN_RATEGY");
        assertThat((BigDecimal) ptlRow.get("INIT_NET_ASSET")).isEqualByComparingTo("1000.50");
        assertThat((BigDecimal) ptlRow.get("CONBENCHMARK_DOWN")).isEqualByComparingTo("0");
        assertThat(ptlPlan.columns()).contains("CALEDAR_TYPE", "SPV_IN_RATEGY",
                "CON_BENCHMARK_DOWN", "CONBENCHMARK_DOWN");

        Map<String, Object> asset = new LinkedHashMap<>();
        asset.put("secId", "SEC_T1");
        asset.put("secName", "测试标的");
        asset.put("startDate", BIZ_DATE);
        asset.put("ouponSpecies", "FIXED");
        asset.put("stoctInvestNature", "NATURE");
        asset.put("chengTouElvel", "LEVEL1");
        asset.put("chengTouFalg", "Y");
        HttpResponse<String> createdAsset = postJson("/api/v1/md/assets", asset);
        assertThat(createdAsset.statusCode()).isEqualTo(200);
        JsonNode assetData = MAPPER.readTree(createdAsset.body()).get("data");
        assertThat(assetData.get("secId").asText()).isEqualTo("SEC_T1");
        assertThat(assetData.get("ouponSpecies").asText()).isEqualTo("FIXED");

        DataSourceDialectSpi.BatchWritePlan astPlan =
                collapseWriter.latest("dwd_ast_info").orElseThrow();
        assertThat(astPlan.operation()).isEqualTo(DataSourceDialectSpi.BatchWritePlan.WriteOperation.INSERT);
        assertThat(astPlan.keyColumns()).containsExactly("START_DATE", "SEC_ID");
        Map<String, Object> astRow = astPlan.rows().get(0);
        for (String column : AST_NON_NULL) {
            assertThat(astRow.get(column)).as("non-null dwd_ast_info column " + column).isNotNull();
        }
        assertThat((BigDecimal) astRow.get("COL_RATE")).isEqualByComparingTo("0");
        assertThat(astRow.get("REPO_INITIAL_DATE").toString()).isEqualTo("1970-01-01");
        assertThat(astRow.get("REPO_DUE_DATE").toString()).isEqualTo("1970-01-01");
        assertThat(astPlan.columns()).contains("OUPON_SPECIES", "STOCT_INVEST_NATURE",
                "CHENG_TOU_ELVEL", "CHENG_TOU_FALG", "COL_RATE", "REPO_INITIAL_DATE", "REPO_DUE_DATE");
    }

    @Test
    void t3a_3_02_benchmarkSchemeAndCardGroupPersistAndInvalidateL1() throws Exception {
        String schemeKey = warmCache("benchmark", "BS_T1", BIZ_DATE, "benchmark_scheme");
        Map<String, Object> scheme = new LinkedHashMap<>();
        scheme.put("seqno", "BS_T1");
        scheme.put("schemeName", "基准方案一");
        scheme.put("classCode", "CLASS_EQ");
        scheme.put("effectiveDate", BIZ_DATE);
        scheme.put("effectFlag", true);
        HttpResponse<String> createdScheme = postJson("/api/v1/md/benchmarks/schemes", scheme);
        assertThat(createdScheme.statusCode()).isEqualTo(200);
        JsonNode schemeData = MAPPER.readTree(createdScheme.body()).get("data");
        assertThat(schemeData.get("seqno").asText()).isEqualTo("BS_T1");

        assertThat(queryMySqlString("SELECT scheme_name FROM benchmark_scheme WHERE seqno = 'BS_T1'"))
                .isEqualTo("基准方案一");
        assertThat(queryMySqlInt("SELECT effect_flag FROM benchmark_scheme WHERE seqno = 'BS_T1'"))
                .isEqualTo(1);
        assertThat(resultCache.get(schemeKey)).isEmpty();
        assertThat(cacheInvalidationService.getHistory())
                .anyMatch(r -> "MASTERDATA_BENCHMARK_CHANGED".equals(r.eventType())
                        && "L1".equals(r.level())
                        && r.bizDates().contains(BIZ_DATE)
                        && r.evictedCount() >= 1L);

        cacheInvalidationService.clearHistory();
        String today = LocalDate.now().toString();
        String cardKey = warmCache("card", "GRD_001", today, "tm_card_grp");
        com.jxrisk.app.features.masterdata.config.CardConfigRepository.CardGroupRow cardGroup =
                benchmarkService.createCardGroup(
                new BenchmarkService.CardGroupRequest("GRD_001", "分组一", "ROOT", "根分组", "A", "PORT"),
                "alice");
        assertThat(cardGroup.grdId()).isEqualTo("GRD_001");
        assertThat(queryMySqlString("SELECT grp_name FROM tm_card_grp WHERE grd_id = 'GRD_001'"))
                .isEqualTo("分组一");
        assertThat(resultCache.get(cardKey)).isEmpty();
        assertThat(cacheInvalidationService.getHistory())
                .anyMatch(r -> "MASTERDATA_BENCHMARK_CHANGED".equals(r.eventType())
                        && "L1".equals(r.level())
                        && r.evictedCount() >= 1L);
    }

    @Test
    void t3a_3_03_masterDataReadContractReturnsImmutableDtoViews() throws Exception {
        execCk("INSERT INTO dwd_ptl_info (PORT_ID, PORT_NAME, PORT_TYPE, MANAGERS, RISK_LEVEL, "
                + "START_DATE, END_DATE, AGENCY, SALEAREA, ASSIST_MANAGERS, _sign) "
                + "VALUES ('PTL_C1', '契约组合', '专户', 'alice', 'R2', DATE '2026-01-01', "
                + "DATE '2099-12-31', 'A1,A2', 'SH', 'bob', 1)");
        execCk("INSERT INTO dwd_ast_info (SEC_ID, SEC_NAME, SEC_ABBR, SEC_TYPE, SEC_TYPE2, SEC_TYPE3, "
                + "CCY, CUSTOMER_NAME, TRADE_MARKET, RISK_RATING, START_DATE, END_DATE, MDATE, _sign) "
                + "VALUES ('SEC_C1', '契约标的', 'C1', 'BOND', 'GOV', 'CN', 'CNY', '发行人甲', "
                + "'SSE', 'AAA', DATE '2026-01-01', DATE '2099-12-31', DATE '2036-12-29', 1)");
        execMySql("INSERT INTO cjc_class_info (CODE, FATHERNODE, GROUPLEVEL, ORDER_NO, TYPE_NAME, "
                + "TYPE_CODE, ACTIVE_FLAG) VALUES ('CLASS_C1', NULL, 0, 1, '权益类', 1, 1)");
        execMySql("INSERT INTO cjc_label_info (LABEL_ID, LABEL_NAME, LABEL_DESC, LABEL_TYPE, "
                + "LABEL_SOURCE_TABLE, LABEL_DYNAMIC, SORT_ORDER, DATE_DIM) "
                + "VALUES ('LBL_C1', '净资产', '组合净资产', 'PORT', 'dwd_ptl_info', '1', 1, 'DAY')");
        execMySql("INSERT INTO benchmark_scheme (seqno, scheme_name, class_code, effective_date, "
                + "effect_flag) VALUES ('SCH_C1', '契约方案', 'CLASS_C1', DATE '2026-12-29', 1)");

        LocalDate bizDate = LocalDate.of(2026, 12, 29);
        List<PortfolioSummary> portfolios =
                masterDataReadContract.findPortfoliosByIds(List.of("PTL_C1"), bizDate);
        assertThat(portfolios).hasSize(1);
        PortfolioSummary portfolio = portfolios.get(0);
        assertThat(portfolio.getClass().getPackageName()).isEqualTo("com.jxrisk.ext.api.masterdata");
        assertThat(portfolio.portId()).isEqualTo("PTL_C1");
        assertThat(portfolio.portName()).isEqualTo("契约组合");
        assertThat(portfolio.managerName()).isEqualTo("alice");
        assertThat(portfolio.agency()).containsExactly("A1", "A2");
        assertThat(portfolio.saleArea()).containsExactly("SH");
        assertThat(portfolio.assistManagers()).containsExactly("bob");
        assertThat(portfolio.bizDate()).isEqualTo(bizDate);
        assertThatThrownBy(() -> portfolio.agency().add("X"))
                .isInstanceOf(UnsupportedOperationException.class);

        List<AssetSummary> assets = masterDataReadContract.findAssetsByIds(List.of("SEC_C1"), bizDate);
        assertThat(assets).hasSize(1);
        AssetSummary asset = assets.get(0);
        assertThat(asset.getClass().getPackageName()).isEqualTo("com.jxrisk.ext.api.masterdata");
        assertThat(asset.secId()).isEqualTo("SEC_C1");
        assertThat(asset.currency()).isEqualTo("CNY");
        assertThat(asset.issuerName()).isEqualTo("发行人甲");
        assertThat(asset.maturityDate()).isEqualTo(LocalDate.of(2036, 12, 29));

        List<ClassNodeView> tree = masterDataReadContract.getClassTree("CLASS_C1");
        assertThat(tree).hasSize(1);
        assertThat(tree.get(0).code()).isEqualTo("CLASS_C1");
        assertThat(tree.get(0).name()).isEqualTo("权益类");
        assertThat(tree.get(0).children()).isEmpty();

        List<LabelView> labels = masterDataReadContract.findLabelsByIds(List.of("LBL_C1"));
        assertThat(labels).hasSize(1);
        LabelView label = labels.get(0);
        assertThat(label.getClass().getPackageName()).isEqualTo("com.jxrisk.ext.api.masterdata");
        assertThat(label.labelId()).isEqualTo("LBL_C1");
        assertThat(label.dynamic()).isTrue();
        assertThat(label.sortOrder()).isEqualTo(1);

        List<BenchmarkSummary> benchmarks = masterDataReadContract.findBenchmarksByCodes(List.of("SCH_C1"));
        assertThat(benchmarks).hasSize(1);
        BenchmarkSummary benchmark = benchmarks.get(0);
        assertThat(benchmark.getClass().getPackageName()).isEqualTo("com.jxrisk.ext.api.masterdata");
        assertThat(benchmark.schemeId()).isEqualTo("SCH_C1");
        assertThat(benchmark.schemeName()).isEqualTo("契约方案");
        assertThat(benchmark.effectiveDate()).isEqualTo(bizDate);
        assertThat(benchmark.effective()).isTrue();
    }

    @Test
    void t3a_3_04_riskFreeRateUsesSecNqAndForeignDerivativeUsesInt32Id() throws Exception {
        benchmarkService.saveRiskFreeRate(new BenchmarkRepositoryFixture().riskFreeRate(), "alice");
        DataSourceDialectSpi.BatchWritePlan riskFreePlan =
                collapseWriter.latest("dwd_ast_risk_free_rate").orElseThrow();
        assertThat(riskFreePlan.keyColumns()).containsExactly("SEC_NQ");
        assertThat(riskFreePlan.columns()).contains("SEC_NQ").doesNotContain("SEC_NO");
        Map<String, Object> riskFreeRow = riskFreePlan.rows().get(0);
        assertThat(riskFreeRow).containsKey("SEC_NQ").doesNotContainKey("SEC_NO");
        assertThat(riskFreeRow.get("SEC_NQ")).isEqualTo("NQ_001");
        for (String column : List.of("SEC_NQ", "CREATE_USER", "CREATE_TIME", "UPDATE_USER", "UPDATE_TIME")) {
            assertThat(riskFreeRow.get(column)).as("non-null dwd_ast_risk_free_rate column " + column)
                    .isNotNull();
        }

        execCk("INSERT INTO dwd_ast_risk_free_rate (SEC_NQ, PORT_ID, INT_RATE_ID, IS_CURRENCY, INPUT_TYPE, "
                + "CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME, _sign) "
                + "VALUES ('NQ_001', 'PTL_1', 'IR_001', 'CNY', 'API', 'alice', CURRENT_TIMESTAMP, "
                + "'alice', CURRENT_TIMESTAMP, 1)");
        assertThat(benchmarkService.getRiskFreeRate("NQ_001").secNq()).isEqualTo("NQ_001");

        ForeignDerivativeRepository.ForeignDerivativeRow derivative =
                new ForeignDerivativeRepository.ForeignDerivativeRow(
                        77, "ACCT", "T001", "账户一", "SWAP", "对手方", "TK001", "NEAR",
                        LocalDate.of(2026, 12, 29), LocalDate.of(2026, 12, 31), "USD",
                        new BigDecimal("100.25"), "CNY", new BigDecimal("720.50"),
                        new BigDecimal("7.1850"), null, null, new BigDecimal("0.0100"),
                        new BigDecimal("0"), null, null, null, null, null, null,
                        null, null, null, null);
        ForeignDerivativeRepository.ForeignDerivativeRow saved =
                foreignDerivativeRepository.upsert(derivative, "alice");
        assertThat(saved.id()).isEqualTo(77);
        DataSourceDialectSpi.BatchWritePlan derivativePlan =
                collapseWriter.latest("tag_foreign_derivative").orElseThrow();
        assertThat(derivativePlan.keyColumns()).containsExactly("ID");
        Map<String, Object> derivativeRow = derivativePlan.rows().get(0);
        assertThat(derivativeRow.get("ID")).isInstanceOf(Integer.class);
        assertThat(derivativeRow.get("ID")).isEqualTo(77);
        assertThat((BigDecimal) derivativeRow.get("BUY_AMOUNT")).isEqualByComparingTo("100.25");

        execCk("INSERT INTO tag_foreign_derivative (ID, ACCT_NAME, BUY_AMOUNT, _sign) "
                + "VALUES (77, '账户一', 100.25, 1)");
        ForeignDerivativeRepository.ForeignDerivativeRow loaded = foreignDerivativeRepository.findById(77);
        assertThat(loaded).isNotNull();
        assertThat(loaded.id()).isEqualTo(77);
        assertThat(loaded.buyAmount()).isEqualByComparingTo("100.25");
    }

    @Test
    void t3a_3_deleteGuardBlocksPortfolioAndAssetWith409And61001() throws Exception {
        execCk("INSERT INTO dwd_ptl_info (PORT_ID, PORT_NAME, START_DATE, END_DATE, _sign) "
                + "VALUES ('PTL_D1', '受保护组合', DATE '2026-01-01', DATE '2099-12-31', 1)");
        execCk("INSERT INTO dwd_ast_info (SEC_ID, SEC_NAME, START_DATE, END_DATE, _sign) "
                + "VALUES ('SEC_D1', '受保护标的', DATE '2026-01-01', DATE '2099-12-31', 1)");
        when(deleteGuardExt.beforeDelete(any())).thenReturn(
                EntityDeleteGuardExt.GuardDecision.deny("被下游监控引用"));

        HttpResponse<String> portfolioDelete = delete("/api/v1/md/portfolios/PTL_D1");
        assertThat(portfolioDelete.statusCode()).isEqualTo(409);
        assertThat(MAPPER.readTree(portfolioDelete.body()).get("code").asText()).isEqualTo("61001");

        HttpResponse<String> assetDelete = delete("/api/v1/md/assets/SEC_D1");
        assertThat(assetDelete.statusCode()).isEqualTo(409);
        assertThat(MAPPER.readTree(assetDelete.body()).get("code").asText()).isEqualTo("61001");
        verify(deleteGuardExt, atLeast(2)).beforeDelete(any());
    }

    // ------------------------------------------------------------------ fixture helpers

    private static final class BenchmarkRepositoryFixture {
        BenchmarkRepositoryFixture() {
        }

        com.jxrisk.app.features.masterdata.config.BenchmarkRepository.RiskFreeRateRow riskFreeRate() {
            return new com.jxrisk.app.features.masterdata.config.BenchmarkRepository.RiskFreeRateRow(
                    "NQ_001", "PTL_1", "IR_001", "CNY", "API", null, null, null, null);
        }
    }

    private String warmCache(String cacheName, String primaryKey, String bizDate, String... tags) {
        String key = CacheKeyBuilder.build("default", "masterdata", cacheName, "detail",
                bizDate, primaryKey, Map.of());
        CacheEnvelope envelope = new CacheEnvelope(
                key, "default", "v1", "default", "masterdata", cacheName, "detail", bizDate, primaryKey,
                List.of(bizDate), List.of(tags), List.of(tags),
                CacheKeyBuilder.paramDigest(Map.of()), Instant.now(), 120, "1", 0L, "payload");
        resultCache.put(envelope);
        assertThat(resultCache.get(key)).isPresent();
        return key;
    }

    private HttpResponse<String> postJson(String path, Object body) throws Exception {
        return sendJson("POST", path, body);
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

    private HttpResponse<String> delete(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + token)
                .DELETE().build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private String baseUrl() {
        return "http://localhost:" + port;
    }

    // ------------------------------------------------------------------ test databases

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
                if (plan == null) {
                    return DataSourceDialectSpi.BatchWriteResult.failure("plan is null");
                }
                String violation = validate(plan);
                if (violation != null) {
                    return DataSourceDialectSpi.BatchWriteResult.failure(violation);
                }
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

            private static String validate(DataSourceDialectSpi.BatchWritePlan plan) {
                List<String> required = switch (plan.targetTable()) {
                    case "dwd_ptl_info" -> PTL_NON_NULL;
                    case "dwd_ast_info" -> AST_NON_NULL;
                    case "dwd_ptl_group_fund" -> List.of(
                            "GROUP_ID", "SEC_ID", "CREATE_USER", "CREATE_TIME", "UPDATE_USER",
                            "UPDATE_TIME", "INPUT_TYPE", "SYNC_DATE", "FIRST_ACCESS_DATE",
                            "IS_REGULATORY_REPORTING", "REGULATORY_REPORTING_DATE",
                            "IS_DURATION_EVALUATE", "DURATION_EVALUATE_DATE", "FIRST_ACCESS_DEPT",
                            "CATEGORY_LIST", "VALID_DATE");
                    default -> List.of();
                };
                for (Map<String, Object> row : plan.rows()) {
                    for (String column : required) {
                        if (row.get(column) == null) {
                            return plan.targetTable() + " non-null column " + column + " is null";
                        }
                    }
                    if ("dwd_ptl_info".equals(plan.targetTable())) {
                        for (String arrayColumn : List.of("AGENCY", "SALEAREA", "ASSIST_MANAGERS")) {
                            if (!(row.get(arrayColumn) instanceof String[])) {
                                return "dwd_ptl_info " + arrayColumn + " must bind String[]";
                            }
                        }
                    }
                }
                return null;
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
            for (String ddl : mysqlDdl()) {
                st.execute(ddl);
            }
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize core masterdata MySQL test database", ex);
        }
    }

    private static void initializeClickHouseDatabase() {
        try (Connection conn = DriverManager.getConnection(CK_JDBC_URL, "sa", "");
             Statement st = conn.createStatement()) {
            for (String ddl : clickHouseDdl()) {
                st.execute(ddl);
            }
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize core masterdata ClickHouse test database", ex);
        }
    }

    private static List<String> mysqlDdl() {
        return List.of(
                "CREATE TABLE cjc_class_info (CODE VARCHAR(32) PRIMARY KEY, FATHERNODE VARCHAR(32), "
                        + "GROUPLEVEL TINYINT, class_code SMALLINT, ORDER_NO INT, TYPE_NAME VARCHAR(50), "
                        + "CREATE_USER VARCHAR(20), CREATE_DEPT VARCHAR(32), CREATE_TIME TIMESTAMP, "
                        + "UPDATE_USER VARCHAR(20), UPDATE_TIME TIMESTAMP, TYPE_CODE INT DEFAULT 1, "
                        + "ACTIVE_FLAG DECIMAL(1,0) DEFAULT 1, SORT_ORDER SMALLINT DEFAULT 0, "
                        + "LABEL_DYNAMIC VARCHAR(2) DEFAULT '0')",
                "CREATE TABLE cjc_label_info (LABEL_ID VARCHAR(32) PRIMARY KEY, LABEL_NAME VARCHAR(200), "
                        + "LABEL_DESC VARCHAR(200), LABEL_TYPE VARCHAR(50), LABEL_SOURCE_TABLE VARCHAR(50), "
                        + "LABEL_DYNAMIC VARCHAR(2) DEFAULT '0', DATE_DIM VARCHAR(20), "
                        + "SORT_ORDER SMALLINT DEFAULT 0, LABEL_GROUP_NO VARCHAR(200))",
                "CREATE TABLE benchmark_scheme (seqno VARCHAR(64) PRIMARY KEY, scheme_name VARCHAR(200), "
                        + "class_code VARCHAR(64), effective_date DATE, effect_flag TINYINT DEFAULT 1, "
                        + "CREATE_USER VARCHAR(50), CREATE_DEPT VARCHAR(50), CREATE_TIME TIMESTAMP, "
                        + "UPDATE_USER VARCHAR(50), UPDATE_TIME TIMESTAMP)",
                "CREATE TABLE benchmark_effective_date (seqno VARCHAR(64) PRIMARY KEY, "
                        + "scheme_seqno VARCHAR(64), effective_date DATE, is_initial TINYINT DEFAULT 0, "
                        + "CREATE_USER VARCHAR(50), CREATE_DEPT VARCHAR(50), CREATE_TIME TIMESTAMP, "
                        + "UPDATE_USER VARCHAR(50), UPDATE_TIME TIMESTAMP)",
                "CREATE TABLE benchmark_config (seqno VARCHAR(64) PRIMARY KEY, "
                        + "effective_date_seqno VARCHAR(64), class_code VARCHAR(64), "
                        + "parent_class_code VARCHAR(64), weight DECIMAL(30,8), benchmark_type VARCHAR(16), "
                        + "benchmark_id VARCHAR(64), benchmark_value DECIMAL(30,8), "
                        + "term_point DECIMAL(30,8), bp DECIMAL(30,8), is_edited TINYINT DEFAULT 0, "
                        + "CREATE_USER VARCHAR(50), CREATE_DEPT VARCHAR(50), CREATE_TIME TIMESTAMP, "
                        + "UPDATE_USER VARCHAR(50), UPDATE_TIME TIMESTAMP)",
                "CREATE TABLE invest_pool_list_log (GROUP_ID VARCHAR(64), SEC_ID VARCHAR(64), "
                        + "SEC_NAME VARCHAR(200), OP_DATE TIMESTAMP, OPERATE_PS VARCHAR(200), "
                        + "INPUT_TYPE VARCHAR(32), CREATE_USER VARCHAR(50), CREATE_TIME TIMESTAMP, "
                        + "UPDATE_USER VARCHAR(50), UPDATE_TIME TIMESTAMP)",
                "CREATE TABLE tm_card_grp (grd_id VARCHAR(64) PRIMARY KEY, grp_name VARCHAR(200), "
                        + "fjjd_id VARCHAR(64), fjjd_name VARCHAR(200), effc_flg VARCHAR(8), "
                        + "create_user VARCHAR(50), update_user VARCHAR(50), "
                        + "create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP, "
                        + "update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP, grd_type VARCHAR(32))",
                "CREATE TABLE tm_card (id BIGINT AUTO_INCREMENT PRIMARY KEY, card_id VARCHAR(64), "
                        + "parent_id VARCHAR(64), card_eng_name VARCHAR(200), card_cn_name VARCHAR(200), "
                        + "class_name VARCHAR(200), card_desc VARCHAR(500), card_param VARCHAR(500), "
                        + "card_type VARCHAR(32), card_data CLOB, card_height INT, card_width INT, "
                        + "card_count INT, card_api VARCHAR(200), card_from VARCHAR(32), "
                        + "column1 VARCHAR(200), column2 VARCHAR(200), column3 VARCHAR(200), "
                        + "column4 VARCHAR(200), column5 VARCHAR(200), create_user VARCHAR(50), "
                        + "update_user VARCHAR(50), update_time TIMESTAMP)",
                "CREATE TABLE jx_acl_cache_invalidation_log (id BIGINT NOT NULL AUTO_INCREMENT, "
                        + "event_id VARCHAR(128), event_type VARCHAR(64), namespace VARCHAR(128), "
                        + "invalidation_level VARCHAR(16), affected_tables CLOB, affected_dates CLOB, "
                        + "model_refs CLOB, tags CLOB, evicted_count BIGINT NOT NULL DEFAULT 0, "
                        + "forced_epoch BIGINT, reason VARCHAR(512), "
                        + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, PRIMARY KEY (id))");
    }

    private static List<String> clickHouseDdl() {
        return List.of(
                "CREATE TABLE dwd_ptl_info (PORT_ID VARCHAR(64), PORT_NAME VARCHAR(200), "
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
                        + "UPDATE_TIME TIMESTAMP, _sign INT DEFAULT 1)",
                "CREATE TABLE dwd_ast_info (SEC_ID VARCHAR(64), SEC_NAME VARCHAR(200), "
                        + "SEC_ABBR VARCHAR(200), SEC_TYPE VARCHAR(64), SEC_TYPE2 VARCHAR(64), "
                        + "SEC_TYPE3 VARCHAR(64), CCY VARCHAR(16), CUSTOMER_NAME VARCHAR(200), "
                        + "TRADE_MARKET VARCHAR(64), RISK_RATING VARCHAR(64), START_DATE DATE, "
                        + "END_DATE DATE, VDATE DATE, MDATE DATE, MARKET_ID VARCHAR(64), "
                        + "EXTERNAL_ID VARCHAR(64), DATASOURCE_TYPE VARCHAR(32), OPEN_TYPE VARCHAR(32), "
                        + "BOARD VARCHAR(64), OUPON_SPECIES VARCHAR(64), STOCT_INVEST_NATURE VARCHAR(64), "
                        + "CHENG_TOU_ELVEL VARCHAR(64), CHENG_TOU_FALG VARCHAR(64), "
                        + "COL_RATE DECIMAL(30,14), REPO_INITIAL_DATE DATE, REPO_DUE_DATE DATE, "
                        + "IS_MODIFY VARCHAR(8), CREATE_USER VARCHAR(50), CREATE_TIME TIMESTAMP, "
                        + "UPDATE_USER VARCHAR(50), UPDATE_TIME TIMESTAMP, _sign INT DEFAULT 1)",
                "CREATE TABLE dwd_ast_open_plan (SEQ_NO VARCHAR(64), SEC_ID VARCHAR(64), "
                        + "OPEN_TYPE VARCHAR(32), RAISE_START_DATE DATE, RAISE_END_DATE DATE, VDATE DATE, "
                        + "TROP_FUND_NEXT_OPEN_DATE DATE, INPUT_TYPE VARCHAR(32), CREATE_USER VARCHAR(50), "
                        + "CREATE_TIME TIMESTAMP, UPDATE_USER VARCHAR(50), UPDATE_TIME TIMESTAMP, "
                        + "_sign INT DEFAULT 1)",
                "CREATE TABLE dwd_ast_risk_free_rate (SEC_NQ VARCHAR(64), PORT_ID VARCHAR(64), "
                        + "INT_RATE_ID VARCHAR(64), IS_CURRENCY VARCHAR(16), INPUT_TYPE VARCHAR(32), "
                        + "CREATE_USER VARCHAR(50), CREATE_TIME TIMESTAMP, UPDATE_USER VARCHAR(50), "
                        + "UPDATE_TIME TIMESTAMP, _sign INT DEFAULT 1)",
                "CREATE TABLE tag_foreign_derivative (ID INT, ACCT_TYPE VARCHAR(64), TRAN_NUM VARCHAR(64), "
                        + "ACCT_NAME VARCHAR(200), PRODUCT_TYPE VARCHAR(64), COUNTER_NAME VARCHAR(200), "
                        + "TICKET_NO VARCHAR(64), PRO_DIS VARCHAR(64), TRAN_DATE DATE, DELIVE_DATE DATE, "
                        + "BUY_CUR VARCHAR(16), BUY_AMOUNT DECIMAL(30,6), SALE_CUR VARCHAR(16), "
                        + "SALE_AMOUNT DECIMAL(30,6), CONTRACT_RAT DECIMAL(30,14), "
                        + "OTHER_TRAN_NUM VARCHAR(64), OTHER_CONTRACT_RAT DECIMAL(30,14), "
                        + "SWAP_POINT DECIMAL(30,4), OVERDUE_DAY DECIMAL(30,0), "
                        + "LAST_SORT_RES VARCHAR(64), PERIOD_SCORE_COMMENT VARCHAR(200), "
                        + "PERIOD_SCORE_USER VARCHAR(64), PERIOD_SCORE_RES VARCHAR(64), "
                        + "PERIOD_SCORE_RES_USER VARCHAR(64), PERIOD_REVIEW_RES VARCHAR(64), "
                        + "CREATE_USER VARCHAR(50), CREATE_TIME TIMESTAMP, UPDATE_USER VARCHAR(50), "
                        + "UPDATE_TIME TIMESTAMP, _sign INT DEFAULT 1)");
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

    private static int queryMySqlInt(String sql) throws Exception {
        try (Connection conn = DriverManager.getConnection(JDBC_URL, "sa", "");
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            assertThat(rs.next()).isTrue();
            return rs.getInt(1);
        }
    }

    private static String queryMySqlString(String sql) throws Exception {
        try (Connection conn = DriverManager.getConnection(JDBC_URL, "sa", "");
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            assertThat(rs.next()).isTrue();
            return rs.getString(1);
        }
    }
}
