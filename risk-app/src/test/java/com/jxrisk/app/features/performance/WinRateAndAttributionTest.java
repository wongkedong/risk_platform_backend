package com.jxrisk.app.features.performance;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxdatamid.plugin.dialect.clickhouse.ClickHouseCollapseWriter;
import com.jxdatamid.spi.dialect.DataSourceDialectSpi;
import com.jxdatamid.spi.model.AsyncReceipt;
import com.jxrisk.app.acl.fin.FinAsyncStressAdapter;
import com.jxrisk.app.acl.fin.FinPyResultRequest;
import com.jxrisk.app.platform.auth.JwtTokenProvider;
import com.jxrisk.app.platform.cache.CacheInvalidationService;
import com.jxrisk.app.platform.event.DomainEventPublisher;
import com.jxrisk.ext.api.DomainEvent;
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
import org.springframework.web.util.UriUtils;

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
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({WinRateAndAttributionTest.ClickHouseTestConfig.class})
class WinRateAndAttributionTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String RANDOM = UUID.randomUUID().toString().replace("-", "");
    private static final String JDBC_URL =
            "jdbc:h2:mem:winrate_attr_" + RANDOM + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final String CK_JDBC_URL =
            "jdbc:h2:mem:winrate_attr_ck_" + RANDOM + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final String API_SECRET = "winrate-attribution-test-secret";
    private static final List<String> PERMISSIONS = List.of(
            "performance:winrate:view", "performance:attribution:view",
            "performance:attribution:write");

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
        registry.add("jxdatamid.plugin-dir", () -> "./target/winrate-test-empty-plugins");
    }

    @LocalServerPort
    private int port;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private CacheInvalidationService cacheInvalidationService;

    @Autowired
    private DomainEventPublisher domainEventPublisher;

    @MockitoBean
    private FinAsyncStressAdapter finAsyncStressAdapter;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3)).build();

    private String token;

    @BeforeEach
    void setUp() throws Exception {
        token = jwtTokenProvider.generateAccessToken("alice", "ORG-ROOT", "N", PERMISSIONS);
        for (String table : List.of("tm_campisi_mapping")) {
            execMySql("DELETE FROM " + table);
        }
        for (String table : List.of(
                "tag_ptl_perform_daily", "tag_ptl_risk_daily", "tag_ptl_fin_daily",
                "tag_ptl_performance_brinson", "tag_perform_brinson_ptl", "tag_ptl_sector_brinson",
                "tag_perform_campisi_ptl", "tag_campisi_bond", "tag_bond_campisi_pierce",
                "tag_ptl_asset_allt", "tag_ptl_asset_contribute",
                "tag_perform_cl_ptl", "tag_perform_hm_ptl", "tag_perform_tm_ptl")) {
            execCk("DELETE FROM " + table);
        }
        seedWinRateData();
        seedAttributionData();
        // Advance epoch between tests so prior cached values cannot interfere.
        cacheInvalidationService.incrementGlobalEpoch("TEST_RESET");
    }

    @Test
    void t3c_2_01_winRateSummaryTimeseriesAndMetricsUseCacheAndInvalidate() throws Exception {
        HttpResponse<String> summaryResp = get(
                "/api/v1/performance/winrate/summary?portIds=DEMO_PTL_001&bizDate=2026-12-30", token);
        assertThat(summaryResp.statusCode()).as(summaryResp.body()).isEqualTo(200);
        JsonNode summaryData = MAPPER.readTree(summaryResp.body()).get("data");
        assertThat(summaryData.size()).isEqualTo(1);
        JsonNode summary = summaryData.get(0);
        assertThat(summary.get("portId").asText()).isEqualTo("DEMO_PTL_001");
        assertThat(summary.get("portReturn1M").decimalValue())
                .isEqualByComparingTo(new BigDecimal("0.0123"));
        assertThat(summary.get("winRate1M").decimalValue())
                .isEqualByComparingTo(new BigDecimal("0.61"));
        assertThat(summary.get("nav").decimalValue())
                .isEqualByComparingTo(new BigDecimal("1.0500"));
        assertThat(summary.get("sharpe1M").decimalValue())
                .isEqualByComparingTo(new BigDecimal("1.11"));
        assertThat(summary.get("sharpRtioThis").decimalValue())
                .isEqualByComparingTo(new BigDecimal("0.88"));

        // Second call is served from cache even if the backing row changes.
        execCk("UPDATE tag_ptl_perform_daily SET PORT_RETURN_1M = 0.0999 "
                + "WHERE PORT_ID = 'DEMO_PTL_001' AND VALID_DATE = '2026-12-30'");
        HttpResponse<String> cachedSummary = get(
                "/api/v1/performance/winrate/summary?portIds=DEMO_PTL_001&bizDate=2026-12-30", token);
        assertThat(MAPPER.readTree(cachedSummary.body()).get("data").get(0)
                .get("portReturn1M").decimalValue()).isEqualByComparingTo(new BigDecimal("0.0123"));

        // Platform business date advancement (global epoch L3) invalidates cache.
        cacheInvalidationService.incrementGlobalEpoch("PLATFORM_DATE_ADVANCED");
        HttpResponse<String> refreshed = get(
                "/api/v1/performance/winrate/summary?portIds=DEMO_PTL_001&bizDate=2026-12-30", token);
        assertThat(MAPPER.readTree(refreshed.body()).get("data").get(0)
                .get("portReturn1M").decimalValue()).isEqualByComparingTo(new BigDecimal("0.0999"));

        // EVENT_PERFORMANCE_CONFIG_CHANGED evicts by L1 tag.
        execCk("UPDATE tag_ptl_risk_daily SET WIN_RATE_1M = 0.7777 "
                + "WHERE PORT_ID = 'DEMO_PTL_001' AND VALID_DATE = '2026-12-30'");
        domainEventPublisher.publishAfterCommit(new DomainEvent(
                UUID.randomUUID().toString().replace("-", ""),
                DomainEvent.EVENT_PERFORMANCE_CONFIG_CHANGED,
                "PERFORMANCE", DomainEvent.STATE_SUCCEEDED, "default", "2026-12-30",
                List.of("user_scale_config"), List.of("user_scale_config"),
                List.of("user_scale_config"), Instant.now(), Map.of("operation", "UPDATE")));
        HttpResponse<String> configEvicted = get(
                "/api/v1/performance/winrate/summary?portIds=DEMO_PTL_001&bizDate=2026-12-30", token);
        assertThat(MAPPER.readTree(configEvicted.body()).get("data").get(0)
                .get("winRate1M").decimalValue()).isEqualByComparingTo(new BigDecimal("0.7777"));

        HttpResponse<String> timeseriesResp = get(
                "/api/v1/performance/winrate/timeseries?portId=DEMO_PTL_001"
                        + "&startDate=2026-12-28&endDate=2026-12-30", token);
        assertThat(timeseriesResp.statusCode()).as(timeseriesResp.body()).isEqualTo(200);
        JsonNode timeseries = MAPPER.readTree(timeseriesResp.body()).get("data");
        assertThat(timeseries.size()).isEqualTo(3);
        assertThat(timeseries.get(0).get("validDate").asText()).isEqualTo("2026-12-28");
        assertThat(timeseries.get(2).get("validDate").asText()).isEqualTo("2026-12-30");
        assertThat(timeseries.get(2).get("nav").isNumber()).isTrue();
        assertThat(timeseries.get(2).get("portReturn1D").isNumber()).isTrue();
        assertThat(timeseries.get(2).get("maxDrawdown1M").isNumber()).isTrue();

        execCk("UPDATE tag_ptl_fin_daily SET NAV = 1.9999 "
                + "WHERE PORT_ID = 'DEMO_PTL_001' AND VALID_DATE = '2026-12-30'");
        HttpResponse<String> cachedTimeseries = get(
                "/api/v1/performance/winrate/timeseries?portId=DEMO_PTL_001"
                        + "&startDate=2026-12-28&endDate=2026-12-30", token);
        assertThat(MAPPER.readTree(cachedTimeseries.body()).get("data").get(2)
                .get("nav").decimalValue()).isEqualByComparingTo(new BigDecimal("1.0500"));
        cacheInvalidationService.incrementGlobalEpoch("PLATFORM_DATE_ADVANCED");
        HttpResponse<String> refreshedTimeseries = get(
                "/api/v1/performance/winrate/timeseries?portId=DEMO_PTL_001"
                        + "&startDate=2026-12-28&endDate=2026-12-30", token);
        assertThat(MAPPER.readTree(refreshedTimeseries.body()).get("data").get(2)
                .get("nav").decimalValue()).isEqualByComparingTo(new BigDecimal("1.9999"));

        HttpResponse<String> metricsResp = get(
                "/api/v1/performance/winrate/metrics?portIds=DEMO_PTL_001"
                        + "&startDate=2026-12-28&endDate=2026-12-30&page=1&pageSize=2", token);
        assertThat(metricsResp.statusCode()).as(metricsResp.body()).isEqualTo(200);
        JsonNode metrics = MAPPER.readTree(metricsResp.body()).get("data");
        assertThat(metrics.get("total").asLong()).isEqualTo(3L);
        assertThat(metrics.get("items").size()).isEqualTo(2);
        JsonNode firstMetric = metrics.get("items").get(0);
        assertThat(firstMetric.get("winRate1M").isNumber()).isTrue();
        assertThat(firstMetric.get("winRateTic").decimalValue())
                .isEqualByComparingTo(new BigDecimal("0.70"));
        assertThat(firstMetric.get("semivar1M").decimalValue())
                .isEqualByComparingTo(new BigDecimal("0.0011"));
        assertThat(firstMetric.get("semiVar1M").decimalValue())
                .isEqualByComparingTo(new BigDecimal("0.0022"));
        HttpResponse<String> metricsPage2 = get(
                "/api/v1/performance/winrate/metrics?portIds=DEMO_PTL_001"
                        + "&startDate=2026-12-28&endDate=2026-12-30&page=2&pageSize=2", token);
        assertThat(MAPPER.readTree(metricsPage2.body()).get("data").get("items").size()).isEqualTo(1);

        String source = Files.readString(
                Path.of("src/main/java/com/jxrisk/app/features/performance/winrate/WinRateRepository.java"),
                StandardCharsets.UTF_8);
        assertThat(source).doesNotContain("SELECT *")
                .doesNotContain("SELECT  *")
                .doesNotContain("INSERT INTO ")
                .doesNotContain("DELETE FROM ")
                .doesNotContain("UPDATE ")
                .doesNotContain("dwd_brinson_data");
        assertThat(source).contains("SHARP_RTIO_THIS", "WIN_RATE_TIC", "SEMIVAR_1M", "SEMI_VAR_1M",
                "tag_ptl_perform_daily", "tag_ptl_risk_daily", "tag_ptl_fin_daily");
    }

    @Test
    void t3c_2_02_brinsonCampisiAndContributionsReturnExactDecimals() throws Exception {
        HttpResponse<String> brinsonResp = get(
                "/api/v1/performance/attribution/brinson?portId=DEMO_PTL_001"
                        + "&startDate=2026-12-01&endDate=2026-12-30", token);
        assertThat(brinsonResp.statusCode()).as(brinsonResp.body()).isEqualTo(200);
        JsonNode brinson = MAPPER.readTree(brinsonResp.body()).get("data");
        assertThat(brinson.get("portfolio").size()).isEqualTo(2);
        JsonNode portfolioRow = brinson.get("portfolio").get(0);
        assertThat(portfolioRow.get("sourceTable").asText()).isEqualTo("tag_ptl_performance_brinson");
        assertThat(portfolioRow.get("alphaReturn").decimalValue())
                .isEqualByComparingTo(new BigDecimal("0.0123"));
        assertThat(brinson.get("sector").size()).isEqualTo(1);
        assertThat(brinson.get("sector").get(0).get("carinoRatio").decimalValue())
                .isEqualByComparingTo(new BigDecimal("0.77"));
        assertThat(brinson.get("models").get("cl").size()).isEqualTo(1);
        assertThat(brinson.get("models").get("cl").get(0).get("zsnl").decimalValue())
                .isEqualByComparingTo(new BigDecimal("0.11"));
        assertThat(brinson.get("models").get("hm").size()).isEqualTo(1);
        assertThat(brinson.get("models").get("tm").size()).isEqualTo(1);

        HttpResponse<String> campisiResp = get(
                "/api/v1/performance/attribution/campisi?portId=DEMO_PTL_001"
                        + "&startDate=2026-12-01&endDate=2026-12-30", token);
        assertThat(campisiResp.statusCode()).as(campisiResp.body()).isEqualTo(200);
        JsonNode campisi = MAPPER.readTree(campisiResp.body()).get("data");
        assertThat(campisi.get("portfolio").size()).isEqualTo(1);
        assertThat(campisi.get("portfolio").get(0).get("totalIncome").decimalValue())
                .isEqualByComparingTo(new BigDecimal("12.5000"));
        assertThat(campisi.get("bond").size()).isEqualTo(1);
        assertThat(campisi.get("bond").get(0).get("totalReturn").decimalValue())
                .isEqualByComparingTo(new BigDecimal("8.8000"));
        assertThat(campisi.get("pierce").size()).isEqualTo(1);
        assertThat(campisi.get("pierce").get(0).get("secId").asText()).isEqualTo("SEC_P1");
        assertThat(campisi.get("items").size()).isGreaterThanOrEqualTo(3);

        HttpResponse<String> contributionResp = get(
                "/api/v1/performance/attribution/contributions?portId=DEMO_PTL_001"
                        + "&bizDate=2026-12-30", token);
        assertThat(contributionResp.statusCode()).as(contributionResp.body()).isEqualTo(200);
        JsonNode contributions = MAPPER.readTree(contributionResp.body()).get("data");
        assertThat(contributions.get("assetAllocation").size()).isEqualTo(1);
        assertThat(contributions.get("assetAllocation").get(0).get("totalAssetRatioZq").decimalValue())
                .isEqualByComparingTo(new BigDecimal("0.5000"));
        assertThat(contributions.get("contribution").size()).isEqualTo(1);
        assertThat(contributions.get("contribution").get(0).get("conReturnPort").decimalValue())
                .isEqualByComparingTo(new BigDecimal("0.0200"));

        HttpResponse<String> modelsResp = get(
                "/api/v1/performance/attribution/models?portId=DEMO_PTL_001"
                        + "&startDate=2026-12-01&endDate=2026-12-30", token);
        assertThat(modelsResp.statusCode()).as(modelsResp.body()).isEqualTo(200);
        JsonNode models = MAPPER.readTree(modelsResp.body()).get("data").get("models");
        assertThat(models.get("cl").size()).isEqualTo(1);
        assertThat(models.get("hm").size()).isEqualTo(1);
        assertThat(models.get("tm").size()).isEqualTo(1);

        String source = Files.readString(
                Path.of("src/main/java/com/jxrisk/app/features/performance/attribution/AttributionRepository.java"),
                StandardCharsets.UTF_8);
        assertThat(source).doesNotContain("SELECT *")
                .doesNotContain("SELECT  *")
                .doesNotContain("INSERT INTO ")
                .doesNotContain("DELETE FROM ")
                .doesNotContain("UPDATE ")
                .doesNotContain("dwd_brinson_data")
                .doesNotContain("double")
                .doesNotContain("float");
        assertThat(source).contains("tag_campisi_bond", "VALID_DATE BETWEEN ? AND ?",
                "tag_bond_campisi_pierce", "tag_ptl_performance_brinson",
                "tag_ptl_sector_brinson", "tag_ptl_asset_allt", "tag_ptl_asset_contribute",
                "tag_perform_cl_ptl", "tag_perform_hm_ptl", "tag_perform_tm_ptl");
    }

    @Test
    void t3c_2_03_campisiMappingCrudIsBoundToMySqlTable() throws Exception {
        Map<String, Object> create = new LinkedHashMap<>();
        create.put("fcType", "利率债");
        create.put("level1ModuleCode", "L1");
        create.put("level2SectionName", "国债");
        create.put("level2ModuleCode", "L2");
        create.put("rateClass", "AAA");
        create.put("decisionRules", "RULE_AAA");
        create.put("yieldName", "中债国债收益率曲线");
        create.put("yieldCode", "YC_GOV_AAA");
        create.put("noRiskYieldName", "无风险曲线");
        create.put("noRiskYieldCode", "RF_001");
        create.put("level1SectionName", "债券");
        HttpResponse<String> created = postJson(
                "/api/v1/performance/attribution/campisi-mappings", create, token);
        assertThat(created.statusCode()).as(created.body()).isEqualTo(200);
        assertThat(MAPPER.readTree(created.body()).get("data").get("decisionRules").asText())
                .isEqualTo("RULE_AAA");
        assertThat(queryLong("SELECT COUNT(*) FROM tm_campisi_mapping WHERE DECISION_RULES = 'RULE_AAA'"))
                .isEqualTo(1L);

        HttpResponse<String> duplicate = postJson(
                "/api/v1/performance/attribution/campisi-mappings", create, token);
        assertThat(duplicate.statusCode()).as(duplicate.body()).isEqualTo(400);
        assertThat(MAPPER.readTree(duplicate.body()).get("code").asText()).isEqualTo("10001");

        HttpResponse<String> listed = get(
                "/api/v1/performance/attribution/campisi-mappings?keyword=RULE_AAA", token);
        assertThat(listed.statusCode()).as(listed.body()).isEqualTo(200);
        assertThat(MAPPER.readTree(listed.body()).get("data").size()).isEqualTo(1);

        Map<String, Object> update = new LinkedHashMap<>();
        update.put("rateClass", "AAA+");
        update.put("yieldName", "中债国债收益率曲线V2");
        String pathKey = UriUtils.encodePathSegment("RULE_AAA", StandardCharsets.UTF_8);
        HttpResponse<String> updated = putJson(
                "/api/v1/performance/attribution/campisi-mappings/" + pathKey, update, token);
        assertThat(updated.statusCode()).as(updated.body()).isEqualTo(200);
        assertThat(MAPPER.readTree(updated.body()).get("data").get("rateClass").asText())
                .isEqualTo("AAA+");
        assertThat(queryString("SELECT YIELD_NAME FROM tm_campisi_mapping WHERE DECISION_RULES = 'RULE_AAA'"))
                .isEqualTo("中债国债收益率曲线V2");

        HttpResponse<String> deleted = delete(
                "/api/v1/performance/attribution/campisi-mappings/" + pathKey, token);
        assertThat(deleted.statusCode()).as(deleted.body()).isEqualTo(200);
        assertThat(MAPPER.readTree(deleted.body()).get("data").get("deleted").asBoolean()).isTrue();
        assertThat(queryLong("SELECT COUNT(*) FROM tm_campisi_mapping")).isZero();

        String source = Files.readString(
                Path.of("src/main/java/com/jxrisk/app/features/performance/attribution/CampisiMappingRepository.java"),
                StandardCharsets.UTF_8);
        assertThat(source).contains("tm_campisi_mapping", "PlatformDataSource")
                .doesNotContain("clickHouseJdbcTemplate")
                .doesNotContain("sys_campisi_mapping_table")
                .doesNotContain("SELECT *");
    }

    @Test
    void t3c_2_04_recalculateDelegatesToAclAsyncAdapter() throws Exception {
        when(finAsyncStressAdapter.submitExport(any(FinPyResultRequest.class), anyString()))
                .thenReturn(AsyncReceipt.queued("exp-test", "inst-test", "EXPORT_ASYNC", Instant.now()));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("portId", "DEMO_PTL_001");
        body.put("startDate", "2026-12-01");
        body.put("endDate", "2026-12-30");
        HttpResponse<String> response = postJson(
                "/api/v1/performance/attribution/recalculate", body, token);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        JsonNode data = MAPPER.readTree(response.body()).get("data");
        assertThat(data.get("taskId").asText()).isEqualTo("exp-test");
        assertThat(data.get("state").asText()).isEqualTo("QUEUED");
        verify(finAsyncStressAdapter).submitExport(any(FinPyResultRequest.class), anyString());
    }

    // ------------------------------------------------------------------ seed and http helpers

    private static void seedWinRateData() throws Exception {
        execCk("INSERT INTO tag_ptl_perform_daily (PORT_ID, VALID_DATE, PORT_RETURN_1D, PORT_RETURN_1M, "
                + "PORT_RETURN_3M, PORT_RETURN_1Y, SHARPE_1M, SHARPE_3M, SHARPE_6M, SHARPE_12M, SHARPE_1Y, "
                + "SHARP_RTIO_THIS, NET_CHANGE, NET_CHANGE_PERCENT, TOTAL_RETURN, _sign) VALUES "
                + "('DEMO_PTL_001', '2026-12-28', 0.0010, 0.0123, 0.0200, 0.0300, 1.11, 1.12, 1.13, 1.14, 1.15, "
                + "0.88, 0.0010, 0.10, 100.00, 1),"
                + "('DEMO_PTL_001', '2026-12-29', 0.0020, 0.0123, 0.0200, 0.0300, 1.11, 1.12, 1.13, 1.14, 1.15, "
                + "0.88, 0.0020, 0.20, 120.00, 1),"
                + "('DEMO_PTL_001', '2026-12-30', 0.0030, 0.0123, 0.0200, 0.0300, 1.11, 1.12, 1.13, 1.14, 1.15, "
                + "0.88, 0.0030, 0.30, 130.00, 1)");
        execCk("INSERT INTO tag_ptl_risk_daily (PORT_ID, VALID_DATE, STD_1M, SEMIVAR_1M, SEMI_VAR_1M, "
                + "WIN_RATE_1M, WIN_RATE_3M, WIN_RATE_6M, WIN_RATE_12M, WIN_RATE_1Y, WIN_RATE_2Y, "
                + "WIN_RATE_Y, WIN_RATE_B, WIN_RATE_TIC, MAX_DRAWDOWN_1M, MAX_DRAWDOWN_1Y, MAXDD_AMT_1M, _sign) VALUES "
                + "('DEMO_PTL_001', '2026-12-28', 0.0100, 0.0011, 0.0022, 0.61, 0.62, 0.63, 0.64, 0.65, 0.66, "
                + "0.67, 0.68, 0.70, 0.0500, 0.0800, 100.00, 1),"
                + "('DEMO_PTL_001', '2026-12-29', 0.0100, 0.0011, 0.0022, 0.61, 0.62, 0.63, 0.64, 0.65, 0.66, "
                + "0.67, 0.68, 0.70, 0.0500, 0.0800, 100.00, 1),"
                + "('DEMO_PTL_001', '2026-12-30', 0.0100, 0.0011, 0.0022, 0.61, 0.62, 0.63, 0.64, 0.65, 0.66, "
                + "0.67, 0.68, 0.70, 0.0500, 0.0800, 100.00, 1)");
        execCk("INSERT INTO tag_ptl_fin_daily (PORT_ID, VALID_DATE, NAV, LJ_NAV, FQ_NAV, NET_ASSET, "
                + "TOTAL_ASSET, SHARES, JZRZZL, JZNZZL, PORT_NI_RATE, PORT_NV_RATE, SUB_SHARES, RED_SHARES, "
                + "NET_RED_SHARES, _sign) VALUES "
                + "('DEMO_PTL_001', '2026-12-28', 1.0400, 1.0400, 1.0400, 1000.00, 1100.00, 100.00, 0.10, 0.20, "
                + "0.01, 0.02, 10.00, 5.00, 5.00, 1),"
                + "('DEMO_PTL_001', '2026-12-29', 1.0450, 1.0450, 1.0450, 1010.00, 1110.00, 101.00, 0.11, 0.21, "
                + "0.01, 0.02, 11.00, 6.00, 5.00, 1),"
                + "('DEMO_PTL_001', '2026-12-30', 1.0500, 1.0500, 1.0500, 1020.00, 1120.00, 102.00, 0.12, 0.22, "
                + "0.01, 0.02, 12.00, 7.00, 5.00, 1)");
    }

    private static void seedAttributionData() throws Exception {
        execCk("INSERT INTO tag_ptl_performance_brinson (START_DATE, END_DATE, PORT_ID, PORT_NAME, "
                + "BENCHMARK_ID, BENCHMARK_NAME, PORT_RETURN, BENCHMARK_RETURN, ALPHA_RETURN, AR_RETURN, "
                + "SR_RETURN, CROSS_RETURN, _sign) VALUES "
                + "('2026-12-01 00:00:00', '2026-12-30 00:00:00', 'DEMO_PTL_001', '演示组合', "
                + "'BM_001', '演示基准', 0.0500, 0.0377, 0.0123, 0.0070, 0.0040, 0.0013, 1)");
        execCk("INSERT INTO tag_perform_brinson_ptl (PORT_ID, PORT_NAME, BENCHMARK_ID, BENCHMARK_NAME, "
                + "PORT_RETURN, BENCHMARK_RETURN, ALPHA_RETURN, ZCPZ_RETURN, GQXZ_RETURN, JH_RETURN, _sign) "
                + "VALUES ('DEMO_PTL_001', '演示组合', 'BM_001', '演示基准', 0.0500, 0.0377, 0.0123, "
                + "0.0070, 0.0040, 0.0013, 1)");
        execCk("INSERT INTO tag_ptl_sector_brinson (START_DATE, END_DATE, PORT_ID, PORT_NAME, "
                + "BENCHMARK_ID, BENCHMARK_NAME, SECTOR_ID, SECTOR_NAME, SECTOR_PORT_W, SECTOR_BENCHMARK_W, "
                + "PORT_RETURN, BENCHMARK_RETURN, ALPHA_RETURN, AR_RETURN, SR_RETURN, CROSS_RETURN, "
                + "Q2_RETURN, Q3_RETURN, CARINO_RATIO, _sign) VALUES "
                + "('2026-12-01 00:00:00', '2026-12-30 00:00:00', 'DEMO_PTL_001', '演示组合', "
                + "'BM_001', '演示基准', 'S1', '金融业', 0.5000, 0.4000, 0.0500, 0.0400, 0.0100, "
                + "0.0060, 0.0030, 0.0010, 0.0020, 0.0010, 0.7700, 1)");
        execCk("INSERT INTO tag_perform_campisi_ptl (PORT_ID, PORT_NAME, START_DATE, END_DATE, "
                + "INT_INCOME, PX_XY, JGSL_XY, ZBLD, GZQX_XY, QI_XY, LC_XY, HD_XY, QT_XY, TOTAL_INCOME, "
                + "TOTAL_REVENUE, TOTAL_REVENUE_PER, _sign) VALUES "
                + "('DEMO_PTL_001', '演示组合', '2026-12-01', '2026-12-30', 1.0000, 2.0000, 0.5000, "
                + "3.0000, 1.5000, 0.5000, 2.0000, 0.1000, 1.9000, 12.5000, 100.0000, 0.1250, 1)");
        execCk("INSERT INTO tag_campisi_bond (PORT_ID, VALID_DATE, SEC_ID, SEC_ABBR, SEC_TYPE, "
                + "HOLDING_AMOUNT, FULL_MV, NET_MV, M_DURATION, YTM, REMAIN_YEARS, TOTAL_RETURN, "
                + "TOTAL_RETURN_CON, STATIC_RETURN, STATIC_RETURN_CON, VAL_RETURN, VAL_RETURN_CON, "
                + "TERM_RETURN, TERM_RETURN_CON, CREDIT_RETURN, CREDIT_RETURN_CON, TRADE_RETURN, "
                + "TRADE_RETURN_CON, SPEC_RETURN, SPEC_RETURN_CON, _sign) VALUES "
                + "('DEMO_PTL_001', '2026-12-30', 'SEC_B1', '演示债券', '利率债', 1000.0000, 100000.00, "
                + "100000.00, 3.5000, 0.0300, 5.0000, 8.8000, 0.0050, 5.0000, 0.0030, 1.0000, 0.0005, "
                + "1.5000, 0.0010, 0.8000, 0.0003, 0.2000, 0.0001, 0.3000, 0.0001, 1)");
        execCk("INSERT INTO tag_bond_campisi_pierce (PORT_ID, VALID_DATE, SEC_ID, SEC_ABBR, SEC_TYPE3, "
                + "HOLDING_AMOUNT, FUNC_MARKET, M_DURATION, YTM, TERMTOMATURITY, TOTAL_GL, INTEREST_GL, "
                + "LEVER_RATIO, G06_TYPE2, WIND_TYPE, _sign) VALUES "
                + "('DEMO_PTL_001', '2026-12-30', 'SEC_P1', '穿透债券', '利率债', 500.0000, 50000.00, "
                + "2.5000, 0.0250, 3.0000, 3.2000, 1.0000, 1.0500, '国债', '利率债', 1)");
        execCk("INSERT INTO tag_ptl_asset_allt (PORT_ID, VALID_DATE, FULL_MV_XJJHQJS, TOTAL_ASSET_RATIO_XJJHQJS, "
                + "FULL_MV_TYCD, TOTAL_ASSET_RATIO_TYCD, FULL_MV_LLZ, TOTAL_ASSET_RATIO_LLZ, "
                + "FULL_MV_SYXJRZQ, TOTAL_ASSET_RATIO_SYXJRZQ, FULL_MV_GSZQ, TOTAL_ASSET_RATIO_GSZQ, "
                + "FULL_MV_QYZWRZGJ, TOTAL_ASSET_RATIO_QYZWRZGJ, FULL_MV_ZCZCZJ, TOTAL_ASSET_RATIO_ZCZCZJ, "
                + "FULL_MV_ZQ, TOTAL_ASSET_RATIO_ZQ, FULL_MV_GMJJ, TOTAL_ASSET_RATIO_GMJJ, "
                + "FULL_MV_QYLTZ, TOTAL_ASSET_RATIO_QYLTZ, FULL_MV_QT, TOTAL_ASSET_RATIO_QT, _sign) VALUES "
                + "('DEMO_PTL_001', '2026-12-30', 100.00, 0.1000, 50.00, 0.0500, 200.00, 0.2000, "
                + "100.00, 0.1000, 50.00, 0.0500, 100.00, 0.1000, 50.00, 0.0500, "
                + "1000.00, 0.5000, 100.00, 0.1000, 200.00, 0.2000, 50.00, 0.0500, 1)");
        execCk("INSERT INTO tag_ptl_asset_contribute (PORT_ID, VALID_DATE, CON_RETURN_PORT, "
                + "CON_RETURN_XJJHQJS, CON_RETURN_TYCD, CON_RETURN_LLZ, CON_RETURN_SYXJRZQ, "
                + "CON_RETURN_GSZQ, CON_RETURN_QYZWRZGJ, CON_RETURN_ZCZCZJ, CON_RETURN_ZQ, "
                + "CON_RETURN_PTG, CON_RETURN_QYLTZ, CON_RETURN_GMJJ, CON_RETURN_SPJYSP, CON_RETURN_QT, _sign) "
                + "VALUES ('DEMO_PTL_001', '2026-12-30', 0.0200, 0.0010, 0.0010, 0.0040, 0.0010, "
                + "0.0010, 0.0010, 0.0010, 0.0050, 0.0020, 0.0040, 0.0020, 0.0010, 0.0010, 1)");
        insertModel("tag_perform_cl_ptl");
        insertModel("tag_perform_hm_ptl");
        insertModel("tag_perform_tm_ptl");
    }

    private static void insertModel(String table) throws Exception {
        execCk("INSERT INTO " + table + " (PORT_ID, PORT_NAME, BENCHMARK_ID, BENCHMARK_NAME, "
                + "START_DATE, END_DATE, ZSNL, ZSNL_P, ZGNL, ZGNL_P, R_VALUE, _sign) VALUES "
                + "('DEMO_PTL_001', '演示组合', 'BM_001', '演示基准', '2026-12-01', '2026-12-30', "
                + "0.1100, 0.0200, 0.2200, 0.0300, 0.9000, 1)");
    }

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
            for (String ddl : migrationStatements()) {
                st.execute(ddl);
            }
            st.execute("CREATE TABLE tm_campisi_mapping ("
                    + "FC_TYPE VARCHAR(150), LEVEL1_MODULE_CODE VARCHAR(50), "
                    + "LEVEL2_SECTION_NAME VARCHAR(150), LEVEL2_MODULE_CODE VARCHAR(50), "
                    + "RATE_CLASS VARCHAR(50), DECISION_RULES VARCHAR(500) NOT NULL PRIMARY KEY, "
                    + "YIELD_NAME VARCHAR(150), YIELD_CODE VARCHAR(50), "
                    + "NO_RISK_YIELD_NAME VARCHAR(150), NO_RISK_YIELD_CODE VARCHAR(50), "
                    + "LEVEL1_SECTION_NAME VARCHAR(50))");
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize win-rate/attribution MySQL test database", ex);
        }
    }

    private static List<String> migrationStatements() throws Exception {
        String script;
        try (var in = WinRateAndAttributionTest.class.getResourceAsStream(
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
            st.execute("CREATE TABLE tag_ptl_perform_daily ("
                    + "PORT_ID VARCHAR(64), VALID_DATE DATE, PORT_RETURN_1D DECIMAL(30,14), "
                    + "PORT_RETURN_1M DECIMAL(30,14), PORT_RETURN_3M DECIMAL(30,14), "
                    + "PORT_RETURN_1Y DECIMAL(30,14), SHARPE_1M DECIMAL(30,14), "
                    + "SHARPE_3M DECIMAL(30,14), SHARPE_6M DECIMAL(30,14), "
                    + "SHARPE_12M DECIMAL(30,14), SHARPE_1Y DECIMAL(30,14), "
                    + "SHARP_RTIO_THIS DECIMAL(30,14), NET_CHANGE DECIMAL(30,4), "
                    + "NET_CHANGE_PERCENT DECIMAL(30,14), TOTAL_RETURN DECIMAL(30,4), "
                    + "_sign INT DEFAULT 1)");
            st.execute("CREATE TABLE tag_ptl_risk_daily ("
                    + "PORT_ID VARCHAR(64), VALID_DATE DATE, STD_1M DECIMAL(30,14), "
                    + "STD_3M DECIMAL(30,14), STD_6M DECIMAL(30,14), STD_1Y DECIMAL(30,14), "
                    + "SEMIVAR_1M DECIMAL(30,14), SEMIVAR_3M DECIMAL(30,14), SEMIVAR_6M DECIMAL(30,14), "
                    + "SEMI_VAR_1M DECIMAL(30,14), SEMI_VAR_3M DECIMAL(30,14), SEMI_VAR_6M DECIMAL(30,14), "
                    + "WIN_RATE_1M DECIMAL(30,14), WIN_RATE_3M DECIMAL(30,14), WIN_RATE_6M DECIMAL(30,14), "
                    + "WIN_RATE_12M DECIMAL(30,14), WIN_RATE_1Y DECIMAL(30,14), WIN_RATE_2Y DECIMAL(30,14), "
                    + "WIN_RATE_Y DECIMAL(30,14), WIN_RATE_B DECIMAL(30,14), WIN_RATE_TIC DECIMAL(30,14), "
                    + "MAX_DRAWDOWN_1M DECIMAL(30,14), MAX_DRAWDOWN_3M DECIMAL(30,14), "
                    + "MAX_DRAWDOWN_1Y DECIMAL(30,14), MAX_DRAWDOWN_B DECIMAL(30,14), "
                    + "MAXDD_AMT_1M DECIMAL(30,4), _sign INT DEFAULT 1)");
            st.execute("CREATE TABLE tag_ptl_fin_daily ("
                    + "PORT_ID VARCHAR(64), VALID_DATE DATE, NAV DECIMAL(30,14), LJ_NAV DECIMAL(30,14), "
                    + "FQ_NAV DECIMAL(30,14), NET_ASSET DECIMAL(30,4), TOTAL_ASSET DECIMAL(30,4), "
                    + "SHARES DECIMAL(30,4), JZRZZL DECIMAL(30,14), JZNZZL DECIMAL(30,14), "
                    + "PORT_NI_RATE DECIMAL(30,14), PORT_NV_RATE DECIMAL(30,14), "
                    + "SUB_SHARES DECIMAL(30,4), RED_SHARES DECIMAL(30,4), "
                    + "NET_RED_SHARES DECIMAL(30,4), _sign INT DEFAULT 1)");
            st.execute("CREATE TABLE tag_ptl_performance_brinson ("
                    + "START_DATE TIMESTAMP, END_DATE TIMESTAMP, PORT_ID VARCHAR(64), PORT_NAME VARCHAR(200), "
                    + "BENCHMARK_ID VARCHAR(64), BENCHMARK_NAME VARCHAR(200), PORT_RETURN DECIMAL(30,14), "
                    + "BENCHMARK_RETURN DECIMAL(30,14), ALPHA_RETURN DECIMAL(30,14), "
                    + "AR_RETURN DECIMAL(30,14), SR_RETURN DECIMAL(30,14), CROSS_RETURN DECIMAL(30,14), "
                    + "_sign INT DEFAULT 1)");
            st.execute("CREATE TABLE tag_perform_brinson_ptl ("
                    + "PORT_ID VARCHAR(64), PORT_NAME VARCHAR(200), BENCHMARK_ID VARCHAR(64), "
                    + "BENCHMARK_NAME VARCHAR(200), PORT_RETURN DECIMAL(30,14), "
                    + "BENCHMARK_RETURN DECIMAL(30,14), ALPHA_RETURN DECIMAL(30,14), "
                    + "ZCPZ_RETURN DECIMAL(30,14), GQXZ_RETURN DECIMAL(30,14), "
                    + "JH_RETURN DECIMAL(30,14), _sign INT DEFAULT 1)");
            st.execute("CREATE TABLE tag_ptl_sector_brinson ("
                    + "START_DATE TIMESTAMP, END_DATE TIMESTAMP, PORT_ID VARCHAR(64), PORT_NAME VARCHAR(200), "
                    + "BENCHMARK_ID VARCHAR(64), BENCHMARK_NAME VARCHAR(200), SECTOR_ID VARCHAR(64), "
                    + "SECTOR_NAME VARCHAR(200), SECTOR_PORT_W DECIMAL(30,14), "
                    + "SECTOR_BENCHMARK_W DECIMAL(30,14), PORT_RETURN DECIMAL(30,14), "
                    + "BENCHMARK_RETURN DECIMAL(30,14), ALPHA_RETURN DECIMAL(30,14), "
                    + "AR_RETURN DECIMAL(30,14), SR_RETURN DECIMAL(30,14), CROSS_RETURN DECIMAL(30,14), "
                    + "Q2_RETURN DECIMAL(30,14), Q3_RETURN DECIMAL(30,14), "
                    + "CARINO_RATIO DECIMAL(30,14), _sign INT DEFAULT 1)");
            st.execute("CREATE TABLE tag_perform_campisi_ptl ("
                    + "PORT_ID VARCHAR(64), PORT_NAME VARCHAR(200), START_DATE DATE, END_DATE DATE, "
                    + "INT_INCOME DECIMAL(30,14), PX_XY DECIMAL(30,14), JGSL_XY DECIMAL(30,14), "
                    + "ZBLD DECIMAL(30,14), GZQX_XY DECIMAL(30,14), QI_XY DECIMAL(30,14), "
                    + "LC_XY DECIMAL(30,14), HD_XY DECIMAL(30,14), QT_XY DECIMAL(30,14), "
                    + "TOTAL_INCOME DECIMAL(30,14), TOTAL_REVENUE DECIMAL(30,14), "
                    + "TOTAL_REVENUE_PER DECIMAL(30,14), _sign INT DEFAULT 1)");
            st.execute("CREATE TABLE tag_campisi_bond ("
                    + "PORT_ID VARCHAR(64), VALID_DATE DATE, SEC_ID VARCHAR(64), SEC_ABBR VARCHAR(200), "
                    + "SEC_TYPE VARCHAR(64), HOLDING_AMOUNT DECIMAL(30,4), FULL_MV DECIMAL(30,4), "
                    + "NET_MV DECIMAL(30,4), M_DURATION DECIMAL(30,14), YTM DECIMAL(30,14), "
                    + "REMAIN_YEARS DECIMAL(30,14), TOTAL_RETURN DECIMAL(30,4), "
                    + "TOTAL_RETURN_CON DECIMAL(30,14), STATIC_RETURN DECIMAL(30,4), "
                    + "STATIC_RETURN_CON DECIMAL(30,14), VAL_RETURN DECIMAL(30,4), "
                    + "VAL_RETURN_CON DECIMAL(30,14), TERM_RETURN DECIMAL(30,4), "
                    + "TERM_RETURN_CON DECIMAL(30,14), CREDIT_RETURN DECIMAL(30,4), "
                    + "CREDIT_RETURN_CON DECIMAL(30,14), TRADE_RETURN DECIMAL(30,4), "
                    + "TRADE_RETURN_CON DECIMAL(30,14), SPEC_RETURN DECIMAL(30,4), "
                    + "SPEC_RETURN_CON DECIMAL(30,14), _sign INT DEFAULT 1)");
            st.execute("CREATE TABLE tag_bond_campisi_pierce ("
                    + "PORT_ID VARCHAR(64), VALID_DATE DATE, SEC_ID VARCHAR(64), SEC_ABBR VARCHAR(200), "
                    + "SEC_TYPE3 VARCHAR(64), HOLDING_AMOUNT DECIMAL(30,4), FUNC_MARKET DECIMAL(30,14), "
                    + "M_DURATION DECIMAL(30,14), YTM DECIMAL(30,14), TERMTOMATURITY DECIMAL(30,14), "
                    + "TOTAL_GL DECIMAL(30,14), INTEREST_GL DECIMAL(30,14), LEVER_RATIO DECIMAL(30,14), "
                    + "G06_TYPE2 VARCHAR(64), WIND_TYPE VARCHAR(64), _sign INT DEFAULT 1)");
            st.execute("CREATE TABLE tag_ptl_asset_allt ("
                    + "PORT_ID VARCHAR(64), VALID_DATE DATE, "
                    + "FULL_MV_XJJHQJS DECIMAL(30,4), TOTAL_ASSET_RATIO_XJJHQJS DECIMAL(30,4), "
                    + "FULL_MV_TYCD DECIMAL(30,4), TOTAL_ASSET_RATIO_TYCD DECIMAL(30,4), "
                    + "FULL_MV_LLZ DECIMAL(30,4), TOTAL_ASSET_RATIO_LLZ DECIMAL(30,4), "
                    + "FULL_MV_SYXJRZQ DECIMAL(30,4), TOTAL_ASSET_RATIO_SYXJRZQ DECIMAL(30,4), "
                    + "FULL_MV_GSZQ DECIMAL(30,4), TOTAL_ASSET_RATIO_GSZQ DECIMAL(30,4), "
                    + "FULL_MV_QYZWRZGJ DECIMAL(30,4), TOTAL_ASSET_RATIO_QYZWRZGJ DECIMAL(30,4), "
                    + "FULL_MV_ZCZCZJ DECIMAL(30,4), TOTAL_ASSET_RATIO_ZCZCZJ DECIMAL(30,4), "
                    + "FULL_MV_ZQ DECIMAL(30,4), TOTAL_ASSET_RATIO_ZQ DECIMAL(30,4), "
                    + "FULL_MV_GMJJ DECIMAL(30,4), TOTAL_ASSET_RATIO_GMJJ DECIMAL(30,4), "
                    + "FULL_MV_QYLTZ DECIMAL(30,4), TOTAL_ASSET_RATIO_QYLTZ DECIMAL(30,4), "
                    + "FULL_MV_QT DECIMAL(30,4), TOTAL_ASSET_RATIO_QT DECIMAL(30,4), "
                    + "_sign INT DEFAULT 1)");
            st.execute("CREATE TABLE tag_ptl_asset_contribute ("
                    + "PORT_ID VARCHAR(64), VALID_DATE DATE, CON_RETURN_PORT DECIMAL(30,4), "
                    + "CON_RETURN_XJJHQJS DECIMAL(30,4), CON_RETURN_TYCD DECIMAL(30,4), "
                    + "CON_RETURN_LLZ DECIMAL(30,4), CON_RETURN_SYXJRZQ DECIMAL(30,4), "
                    + "CON_RETURN_GSZQ DECIMAL(30,4), CON_RETURN_QYZWRZGJ DECIMAL(30,4), "
                    + "CON_RETURN_ZCZCZJ DECIMAL(30,4), CON_RETURN_ZQ DECIMAL(30,4), "
                    + "CON_RETURN_PTG DECIMAL(30,4), CON_RETURN_QYLTZ DECIMAL(30,4), "
                    + "CON_RETURN_GMJJ DECIMAL(30,4), CON_RETURN_SPJYSP DECIMAL(30,4), "
                    + "CON_RETURN_QT DECIMAL(30,4), _sign INT DEFAULT 1)");
            String modelDdl = "CREATE TABLE %s (PORT_ID VARCHAR(64), PORT_NAME VARCHAR(200), "
                    + "BENCHMARK_ID VARCHAR(64), BENCHMARK_NAME VARCHAR(200), START_DATE DATE, END_DATE DATE, "
                    + "ZSNL DECIMAL(30,14), ZSNL_P DECIMAL(30,14), ZGNL DECIMAL(30,14), "
                    + "ZGNL_P DECIMAL(30,14), R_VALUE DECIMAL(30,14), _sign INT DEFAULT 1)";
            st.execute(String.format(modelDdl, "tag_perform_cl_ptl"));
            st.execute(String.format(modelDdl, "tag_perform_hm_ptl"));
            st.execute(String.format(modelDdl, "tag_perform_tm_ptl"));
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize win-rate/attribution ClickHouse test database", ex);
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
