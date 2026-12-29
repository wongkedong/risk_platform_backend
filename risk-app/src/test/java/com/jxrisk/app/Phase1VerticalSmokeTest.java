package com.jxrisk.app;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.jxdatamid.plugin.etl.sample.ClickHouseIdempotentWriterPlugin;
import com.jxdatamid.plugin.etl.sample.DwdAstInfoProcessorPlugin;
import com.jxdatamid.plugin.etl.sample.JdbcChunkReaderPlugin;
import com.jxdatamid.spi.infra.CacheEnvelope;
import com.jxrisk.app.datamid.etl.EtlPipelineOrchestrator;
import com.jxrisk.app.platform.auth.JwtTokenProvider;
import com.jxrisk.app.platform.cache.CacheInvalidationService;
import com.jxrisk.app.platform.cache.CacheKeyBuilder;
import com.jxrisk.app.platform.cache.CaffeineResultCache;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import javax.sql.DataSource;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Phase 1 vertical smoke suite (Task 5, T5-05): Sample A ETL -> Sample B SQL model
 * -> Sample C fin query -> Sample D async stress -> cache invalidation closure.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class Phase1VerticalSmokeTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final WireMockServer ONLINE = new WireMockServer(options().dynamicPort());
    private static final WireMockServer HEAVY = new WireMockServer(options().dynamicPort());
    private static final String JDBC_URL = "jdbc:h2:mem:t5_vertical_" + UUID.randomUUID().toString().replace("-", "")
            + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final String HMAC_SECRET = "test-secret";
    private static final String BIZ_DATE = "2026-12-29";

    static {
        ONLINE.start();
        HEAVY.start();
        initializeDatabase();
    }

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("acl.fin.online.nodes", () -> "http://localhost:" + ONLINE.port());
        registry.add("acl.fin.heavy.nodes", () -> "http://localhost:" + HEAVY.port());
        registry.add("acl.fin.online.timeout", () -> "3s");
        registry.add("acl.fin.heavy.timeout", () -> "10s");
        registry.add("acl.fin.online.max-rows", () -> "50000");
        registry.add("acl.batch.base-url", () -> "http://localhost:" + ONLINE.port());
        registry.add("acl.batch.unknown-status-threshold", () -> "3");
        registry.add("acl.callback.hmac-secret", () -> HMAC_SECRET);
        registry.add("acl.callback.replay-window", () -> "5m");
        registry.add("acl.persistence.jdbc-url", () -> JDBC_URL);
        registry.add("acl.persistence.username", () -> "sa");
        registry.add("acl.persistence.password", () -> "");
        registry.add("jxdatamid.metadata.jdbc-url", () -> JDBC_URL);
        registry.add("jxdatamid.metadata.username", () -> "sa");
        registry.add("jxdatamid.metadata.password", () -> "");
        registry.add("spring.flyway.enabled", () -> "false");
    }

    @LocalServerPort
    private int port;

    @Autowired
    @Qualifier("aclDataSource")
    private DataSource aclDataSource;

    @Autowired
    private CaffeineResultCache resultCache;

    @Autowired
    private CacheInvalidationService cacheInvalidationService;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private String accessToken;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3)).build();

    @BeforeEach
    void setUp() throws Exception {
        accessToken = jwtTokenProvider.generateAccessToken("smoke", "default", "S", List.of());
        ONLINE.resetAll();
        HEAVY.resetAll();
        cacheInvalidationService.clearHistory();
        resultCache.evictByNamespace("default");
        try (Connection conn = aclDataSource.getConnection();
             Statement st = conn.createStatement()) {
            for (String table : List.of("jx_acl_task", "jx_acl_idempotency",
                    "jx_acl_cache_invalidation_log", "jxd_interfacelog", "export_task",
                    "cjc_view", "tm_sys_parameter", "jxd_datamodel_single",
                    "jxd_datamodel_readinfo", "jxd_datamodel_field",
                    "jxd_singlemodel_params", "jxd_datamodel_datasource",
                    "src_ast_info", "tag_st_asset_ind_value")) {
                st.execute("DELETE FROM " + table);
            }
        }
    }

    @Test
    void t5_05_verticalSmokeEtlToModelToFinToStressAndCacheInvalidation() throws Exception {
        seedSampleASource();
        seedSampleBMetadata();
        seedSampleCView();

        String keyEtl = CacheKeyBuilder.build("default", "master", "asset", "list", BIZ_DATE, "p1",
                Map.of("table", "dwd_ast_info"));
        String keyEtlOtherDate = CacheKeyBuilder.build("default", "master", "asset", "list",
                "2026-12-30", "p1", Map.of("table", "dwd_ast_info"));
        String keyModel = CacheKeyBuilder.build("default", "master", "model", "result",
                "2022-08-31", "liq_asset_ratio_ptl_md", Map.of("PORT_IDS", "P1,P2"));
        resultCache.put(envelope(keyEtl, BIZ_DATE, "asset", "list",
                List.of("dwd_ast_info"), List.of("dwd_ast_info")));
        resultCache.put(envelope(keyEtlOtherDate, "2026-12-30", "asset", "list",
                List.of("dwd_ast_info"), List.of("dwd_ast_info")));
        resultCache.put(envelope(keyModel, "2022-08-31", "model", "result",
                List.of("liq_asset_ratio_ptl_md", "PRM_ST_0004_FXYZ_API"),
                List.of("liq_asset_ratio_ptl_md", "PRM_ST_0004_FXYZ_API")));

        // ---- Sample A: ETL pipeline (DWD_AST_INFO) with idempotent writer and L1 invalidation ----
        JdbcDataSource sourceDataSource = new JdbcDataSource();
        sourceDataSource.setURL(JDBC_URL);
        sourceDataSource.setUser("sa");
        sourceDataSource.setPassword("");
        JdbcChunkReaderPlugin reader = new JdbcChunkReaderPlugin();
        DwdAstInfoProcessorPlugin processor = new DwdAstInfoProcessorPlugin();
        ClickHouseIdempotentWriterPlugin writer = new ClickHouseIdempotentWriterPlugin();
        EtlPipelineOrchestrator orchestrator = new EtlPipelineOrchestrator(cacheInvalidationService);
        EtlPipelineOrchestrator.EtlPipelineRequest etlRequest = EtlPipelineOrchestrator.EtlPipelineRequest.builder()
                .taskId("t5-vertical-etl")
                .reader(reader)
                .processor(processor)
                .writer(writer)
                .sourceRef("src_ast_info")
                .targetTable("dwd_ast_info")
                .targetRef("dwd_ast_info")
                .context(com.jxdatamid.spi.model.ExecutionContext.builder()
                        .executionId("t5-exec")
                        .traceId("t5-trace")
                        .tenantId("default")
                        .bizDate(LocalDate.parse(BIZ_DATE))
                        .batchNo("T5")
                        .operatorId("smoke")
                        .build())
                .chunkSize(2)
                .readerOptions(Map.of("dataSource", sourceDataSource))
                .build();
        EtlPipelineOrchestrator.EtlRunResult etlResult = orchestrator.execute(etlRequest);
        assertThat(etlResult.committed()).isTrue();
        assertThat(etlResult.readCount()).isEqualTo(2);
        assertThat(etlResult.writtenRows()).isEqualTo(2);
        assertThat(etlResult.event().eventType()).isEqualTo("ETL_PLUGIN_LOAD");
        assertThat(etlResult.cacheInvalidation()).isNotNull();
        assertThat(etlResult.cacheInvalidation().level()).isEqualTo("L1");
        assertThat(etlResult.cacheInvalidation().evictedCount()).isEqualTo(1L);
        List<Map<String, Object>> etlRows = writer.rowsFor("dwd_ast_info");
        assertThat(etlRows).hasSize(2);
        Map<String, Object> s1 = etlRows.stream()
                .filter(row -> "S1".equals(row.get("SEC_ID"))).findFirst().orElseThrow();
        assertThat(s1.get("OUPON_SPECIES")).isEqualTo("国债");
        assertThat(s1.get("STOCT_INVEST_NATURE")).isEqualTo("股权");
        assertThat(s1.get("CHENG_TOU_ELVEL")).isEqualTo("1级");
        assertThat(s1.get("CHENG_TOU_FALG")).isEqualTo("Y");
        assertThat(s1.get("COL_RATE")).isEqualTo(BigDecimal.ZERO);
        assertThat(s1.get("_sign")).isEqualTo(1);
        assertThat(resultCache.get(keyEtl)).isEmpty();
        assertThat(resultCache.get(keyEtlOtherDate)).isPresent();
        assertThat(resultCache.get(keyModel)).isPresent();

        // ---- Sample B: SQL unit model query over HTTP ----
        Map<String, Object> modelBody = new LinkedHashMap<>();
        modelBody.put("params", Map.of("DATA_DATE", "2022-08-31", "PORT_IDS", "P1,P2"));
        modelBody.put("pageSize", 10);
        modelBody.put("offset", 0);
        modelBody.put("tenantId", "default");
        modelBody.put("bizDate", "2022-08-31");
        HttpResponse<String> modelResponse = postJson("/api/v1/platform/models/liq_asset_ratio_ptl_md/query",
                modelBody, Map.of("X-Operator-Id", "smoke", "X-Trace-Id", "t5-model"));
        assertThat(modelResponse.statusCode()).isEqualTo(200);
        JsonNode modelJson = MAPPER.readTree(modelResponse.body());
        assertThat(modelJson.get("code").asText()).isEqualTo("0");
        JsonNode modelRows = modelJson.get("data").get("rows");
        assertThat(modelRows).hasSize(3);
        boolean foundP1PrimaryLiquidity = false;
        for (JsonNode row : modelRows) {
            if ("P1".equals(row.get("PORT_ID").asText()) && "一级流动性资产".equals(row.get("SEC_TAG").asText())) {
                foundP1PrimaryLiquidity = true;
                assertThat(new BigDecimal(row.get("RAT").asText())).isEqualByComparingTo("0.40000000");
                assertThat(row.get("MANAGERS").asText()).isEqualTo("张三");
            }
        }
        assertThat(foundP1PrimaryLiquidity).isTrue();

        // ---- Sample C: fin online getPyResult ----
        String pyResult = "{\"code\":\"0\",\"status\":true,\"message\":\"ok\",\"records\":2,\"total\":2,"
                + "\"root\":[{\"PORT_ID\":\"P1\",\"default_ind_lib.NAV\":1.2345,"
                + "\"default_ind_lib.TRIAL_NAV\":1.2123,\"default_ind_lib.NV_LOSS_RATE\":0.085,"
                + "\"default_ind_lib.NV_LOSS\":325000000.00,"
                + "\"default_ind_lib.TRIAL_NET_ASSET\":125050000000.00},"
                + "{\"PORT_ID\":\"P2\",\"default_ind_lib.NAV\":0.9876,"
                + "\"default_ind_lib.TRIAL_NAV\":0.9701,\"default_ind_lib.NV_LOSS_RATE\":0.0177,"
                + "\"default_ind_lib.NV_LOSS\":1000000.50,"
                + "\"default_ind_lib.TRIAL_NET_ASSET\":56000000000.00}],"
                + "\"data\":[],\"ind_name_list\":[{\"indCode\":\"NAV\"}],\"msg_list\":[],\"dataCount\":\"2\"}";
        ONLINE.stubFor(post(urlEqualTo("/robot_tool/query_ind_libs"))
                .willReturn(aResponse().withStatus(200)
                        .withHeader("Content-Type", "application/json").withBody(pyResult)));
        Map<String, Object> finBody = new LinkedHashMap<>();
        finBody.put("resource", "PRM_ST_0004_FXYZ_API");
        finBody.put("paramMaps", Map.of("PORT_IDS", "P1,P2", "DATA_DATE", "2022-08-31"));
        HttpResponse<String> finResponse = postJson("/api/v1/acl/fin/getPyResult", finBody,
                Map.of("X-Operator-Id", "smoke"));
        assertThat(finResponse.statusCode()).isEqualTo(200);
        JsonNode finJson = MAPPER.readTree(finResponse.body());
        assertThat(finJson.get("code").asText()).isEqualTo("0");
        JsonNode finRoot = finJson.get("data").get("root");
        assertThat(finRoot).hasSize(2);
        assertThat(finRoot.get(0).get("PORT_ID").asText()).isEqualTo("P1");
        assertThat(finRoot.get(0).get("default_ind_lib.NAV").asDouble()).isEqualTo(1.2345);
        assertThat(finJson.get("data").get("cacheEnabled").asBoolean()).isTrue();
        ONLINE.verify(1, postRequestedFor(urlEqualTo("/robot_tool/query_ind_libs")));

        // ---- Sample D: async stress test routed to fin-heavy ----
        HEAVY.stubFor(post(urlEqualTo("/tool/run_method/stress_test_base"))
                .willReturn(aResponse().withStatus(200).withFixedDelay(80)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"code\":\"0\",\"status\":true,\"message\":\"ok\"}")));
        Map<String, Object> stressBody = new LinkedHashMap<>();
        stressBody.put("task_type", "stress_test_base");
        stressBody.put("base_date", "2022-08-31");
        stressBody.put("port_ids", "P1,P2");
        stressBody.put("scene_id", "SCENE-01");
        stressBody.put("test_name", "T5-VERTICAL-SMOKE");
        stressBody.put("PENETRATE_TYPE", "Y");
        HttpResponse<String> stressResponse = postJson("/api/v1/acl/fin/stress-test", stressBody,
                Map.of("X-Operator-Id", "smoke"));
        assertThat(stressResponse.statusCode()).isEqualTo(200);
        JsonNode stressJson = MAPPER.readTree(stressResponse.body());
        assertThat(stressJson.get("code").asText()).isEqualTo("0");
        String taskId = stressJson.get("data").get("taskId").asText();
        assertThat(taskId).isNotBlank();
        assertThat(stressJson.get("data").get("state").asText()).isEqualTo("QUEUED");
        awaitUntil(() -> "SUCCEEDED".equals(receiptState(taskId)), Duration.ofSeconds(5));
        HEAVY.verify(1, postRequestedFor(urlEqualTo("/tool/run_method/stress_test_base")));

        // ---- Cache invalidation closure via signed batch callback ----
        Map<String, Object> callbackBody = new LinkedHashMap<>();
        callbackBody.put("eventId", "t5-vertical-evt-1");
        callbackBody.put("eventType", "STRESS_TEST_BATCH");
        callbackBody.put("state", "SUCCEEDED");
        callbackBody.put("tenantId", "default");
        callbackBody.put("bizDate", "2022-08-31");
        callbackBody.put("affectedBusinessDates", List.of("2022-08-31"));
        callbackBody.put("affectedTables", List.of("tag_st_asset_ind_value"));
        callbackBody.put("affectedModels", List.of("liq_asset_ratio_ptl_md", "PRM_ST_0004_FXYZ_API"));
        HttpResponse<String> callbackResponse = postSignedCallback(callbackBody);
        assertThat(callbackResponse.statusCode()).isEqualTo(200);
        JsonNode callbackJson = MAPPER.readTree(callbackResponse.body());
        assertThat(callbackJson.get("code").asText()).isEqualTo("0");
        assertThat(callbackJson.get("data").get("invalidated").asBoolean()).isTrue();
        assertThat(callbackJson.get("data").get("level").asText()).isEqualTo("L1");
        assertThat(resultCache.get(keyModel)).isEmpty();
        assertThat(resultCache.get(keyEtl)).isEmpty();
        assertThat(resultCache.get(keyEtlOtherDate)).isPresent();
        assertThat(countAuditRows("t5-vertical-evt-1")).isEqualTo(1);
    }

    private void seedSampleASource() throws Exception {
        exec("INSERT INTO src_ast_info (SEC_ID, VDATE, SEC_NAME, COUPON_SPECIES, STOCK_INVEST_NATURE, "
                        + "CHENG_TOU_LEVEL, CHENG_TOU_FLAG, IS_MODIFY) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                "S1", Date.valueOf(BIZ_DATE), "债券一", "国债", "股权", "1级", "Y", null);
        exec("INSERT INTO src_ast_info (SEC_ID, VDATE, SEC_NAME, COUPON_SPECIES, STOCK_INVEST_NATURE, "
                        + "CHENG_TOU_LEVEL, CHENG_TOU_FLAG, IS_MODIFY) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                "S2", Date.valueOf(BIZ_DATE), "债券二", "金融债", "债权", "2级", "N", null);
    }

    private void seedSampleBMetadata() throws Exception {
        exec("INSERT INTO jxd_datamodel_datasource (SEQ_NO, DATA_SOURCE_NAME, DB_TYPE, DB_URL, "
                        + "DATA_BASE, DB_USER, DB_PASS_CODE, MAXCONNE, MAXSHARE, MINCACHE) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                "DS_H2", "h2-mysql", "1", JDBC_URL, "test", "sa", "", 8, 0, 1);
        exec("INSERT INTO jxd_datamodel_single (MODEL_CODE, CLASS_INFO_ID, MODEL_NAME, MODEL_DESC, "
                        + "MODEL_TYPE, READ_DB_TYPE, WRITE_DB_TYPE, IS_APPEND) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                "liq_asset_ratio_ptl_md", "C_LIQ", "流动性资产比例模型", "sample B vertical smoke",
                "SQL", "1", "1", 0);
        String[][] fields = {
                {"PORT_ID", "组合代码", "STRING"},
                {"PORT_NAME", "组合名称", "STRING"},
                {"MANAGERS", "投资经理", "STRING"},
                {"DEAL_DEPT", "投资部门", "STRING"},
                {"SEC_TAG", "流动性资产标签", "STRING"},
                {"RAT", "占比", "DECIMAL"}
        };
        for (String[] field : fields) {
            exec("INSERT INTO jxd_datamodel_field (FIELD_KEY, FIELD_ALIAS, FIELD_LABEL, FIELD_TYPE, "
                            + "FIELD_DESC, FIELD_HIDE, BACK_FUNC, model_code) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                    field[0], field[0], field[1], field[2], field[1], false, null, "liq_asset_ratio_ptl_md");
        }
        exec("INSERT INTO jxd_datamodel_readinfo (READINFO_ID, MODEL_CODE, DATASOURCE_ID, DBTYPE, `SQL`) "
                        + "VALUES (?, ?, ?, ?, ?)",
                "RI_LIQ", "liq_asset_ratio_ptl_md", "DS_H2", "1",
                "SELECT sqlFields[PORT_ID,PORT_NAME,MANAGERS,DEAL_DEPT,SEC_TAG,RAT] "
                        + "FROM tag_st_asset_ind_value WHERE DATA_DATE = {DATA_DATE} "
                        + "AND PORT_ID IN ({PORT_IDS}) ORDER BY PORT_ID, SEC_TAG");
        exec("INSERT INTO jxd_singlemodel_params (PARAM, PARAM_DESC, PARAM_TYPE, CRITERIA_LEFT, "
                        + "CALC_METHOD, DEFAULT_VALUE, must_not_empty, model_code) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                "DATA_DATE", "业务日期", "Date", null, null, null, true, "liq_asset_ratio_ptl_md");
        exec("INSERT INTO jxd_singlemodel_params (PARAM, PARAM_DESC, PARAM_TYPE, CRITERIA_LEFT, "
                        + "CALC_METHOD, DEFAULT_VALUE, must_not_empty, model_code) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                "PORT_IDS", "组合列表", "String", null, null, null, false, "liq_asset_ratio_ptl_md");

        insertAssetRow("P1", "组合一", "张三", "投资一部", "一级流动性资产", new BigDecimal("0.400000"), "2022-08-31");
        insertAssetRow("P1", "组合一", "张三", "投资一部", "二级流动性资产", new BigDecimal("0.600000"), "2022-08-31");
        insertAssetRow("P2", "组合二", "李四", "投资二部", "一级流动性资产", new BigDecimal("1.000000"), "2022-08-31");
    }

    private void insertAssetRow(String portId, String portName, String managers, String dept,
                                String secTag, BigDecimal rat, String dataDate) throws Exception {
        exec("INSERT INTO tag_st_asset_ind_value (PORT_ID, PORT_NAME, MANAGERS, DEAL_DEPT, SEC_TAG, RAT, DATA_DATE) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?)",
                portId, portName, managers, dept, secTag, rat, dataDate);
    }

    private void seedSampleCView() throws Exception {
        exec("INSERT INTO cjc_view (SEQ_NO, LABEL_TYPE, VIEW_NAME, VIEW_PARAMS, CREATE_USER, "
                        + "CREATE_TIME, UPDATE_USER, UPDATE_TIME) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                UUID.randomUUID().toString().substring(0, 20), "API", "PRM_ST_0004_FXYZ_API",
                "{\"appType\":\"DATAMODEL\",\"appApi\":\"\",\"appFields\":[{\"key\":\"PORT_ID\"}],"
                        + "\"appGroupList\":[],\"sortByList\":[]}",
                "system", java.sql.Timestamp.from(Instant.now()),
                "system", java.sql.Timestamp.from(Instant.now()));
        exec("INSERT INTO tm_sys_parameter (PARACODE, DATATYPE, PARANAME, PARAVALUE, SYSID) "
                + "VALUES (?, ?, ?, ?, ?)", "TICM-ZT", "SWITCH", "缓存开关", "true", "TICM");
    }

    private CacheEnvelope envelope(String key, String bizDate, String domain, String cacheName,
                                   List<String> tags, List<String> modelRefs) {
        return new CacheEnvelope(
                key, "default", "v1", "default", domain, cacheName, "list",
                bizDate, "p1", List.of(bizDate), tags, modelRefs,
                CacheKeyBuilder.paramDigest(Map.of()), Instant.now(), 300, "1",
                resultCache.currentEpoch("default"), "cached-row");
    }

    private HttpResponse<String> postJson(String path, Object body, Map<String, String> headers) throws Exception {
        String json = body == null ? "{}" : MAPPER.writeValueAsString(body);
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8));
        headers.forEach(builder::header);
        if (path.startsWith("/api/v1") && headers.keySet().stream().noneMatch("Authorization"::equalsIgnoreCase)) {
            builder.header("Authorization", "Bearer " + accessToken);
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> postSignedCallback(Map<String, Object> body) throws Exception {
        String raw = MAPPER.writeValueAsString(body);
        String timestamp = String.valueOf(Instant.now().getEpochSecond());
        String signature = hmac(HMAC_SECRET, timestamp + "." + raw);
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl() + "/internal/acl/batch-callback"))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .header("X-Acl-Timestamp", timestamp)
                .header("X-Acl-Signature", signature)
                .POST(HttpRequest.BodyPublishers.ofString(raw, StandardCharsets.UTF_8))
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .timeout(Duration.ofSeconds(5)).GET();
        if (path.startsWith("/api/v1")) {
            builder.header("Authorization", "Bearer " + accessToken);
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private String receiptState(String taskId) {
        try {
            HttpResponse<String> response = get("/api/v1/acl/tasks/" + taskId + "/receipt");
            if (response.statusCode() != 200) {
                return "";
            }
            return MAPPER.readTree(response.body()).get("data").get("state").asText();
        } catch (Exception ex) {
            return "";
        }
    }

    private void awaitUntil(BooleanSupplier condition, Duration timeout) throws Exception {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < deadline) {
            if (condition.getAsBoolean()) {
                return;
            }
            Thread.sleep(50);
        }
        assertThat(condition.getAsBoolean()).isTrue();
    }

    private void exec(String sql, Object... params) throws Exception {
        try (Connection conn = aclDataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            ps.executeUpdate();
        }
    }

    private int countAuditRows(String eventId) throws Exception {
        try (Connection conn = aclDataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT COUNT(*) FROM jx_acl_cache_invalidation_log WHERE event_id = ?")) {
            ps.setString(1, eventId);
            try (java.sql.ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private String baseUrl() {
        return "http://localhost:" + port;
    }

    private static String hmac(String secret, String message) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] bytes = mac.doFinal(message.getBytes(StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(Character.forDigit((b >> 4) & 0xF, 16));
            sb.append(Character.forDigit(b & 0xF, 16));
        }
        return sb.toString();
    }

    private static void initializeDatabase() {
        try (Connection conn = java.sql.DriverManager.getConnection(JDBC_URL, "sa", "");
             Statement st = conn.createStatement()) {
            String script;
            try (var in = Phase1VerticalSmokeTest.class.getResourceAsStream(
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
            for (String sql : cleaned.toString().split(";")) {
                String trimmed = sql.trim();
                if (!trimmed.isEmpty()) {
                    st.execute(trimmed);
                }
            }
            for (String ddl : legacyDdl()) {
                st.execute(ddl);
            }
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize vertical smoke database", ex);
        }
    }

    private static List<String> legacyDdl() {
        List<String> statements = new ArrayList<>();
        statements.add("CREATE TABLE cjc_view ("
                + "SEQ_NO VARCHAR(32) PRIMARY KEY, LABEL_TYPE VARCHAR(50), "
                + "VIEW_NAME VARCHAR(200) NOT NULL, VIEW_PARAMS CLOB, "
                + "CREATE_USER VARCHAR(20), CREATE_DEPT VARCHAR(32), CREATE_TIME TIMESTAMP, "
                + "UPDATE_USER VARCHAR(20), UPDATE_TIME TIMESTAMP, API_DESC VARCHAR(200), "
                + "API_ADDRESS CLOB, CLASS_ID VARCHAR(50))");
        statements.add("CREATE TABLE tm_sys_parameter ("
                + "PARACODE VARCHAR(64) PRIMARY KEY, DATATYPE VARCHAR(10), PARANAME VARCHAR(256), "
                + "PARAVALUE VARCHAR(4000), SYSID VARCHAR(64), PARACLSNO VARCHAR(64), "
                + "REMARK VARCHAR(1200), EFFECTFLAG VARCHAR(2))");
        statements.add("CREATE TABLE jxd_interfacelog ("
                + "seq_no BIGINT AUTO_INCREMENT PRIMARY KEY, curstatus INT, endtime TIMESTAMP NOT NULL, "
                + "errormsg CLOB, exeuser VARCHAR(200), sourceid VARCHAR(200), starttime TIMESTAMP, "
                + "read_num BIGINT, classify VARCHAR(10), req_msg CLOB)");
        statements.add("CREATE TABLE export_task ("
                + "TASK_ID VARCHAR(64) PRIMARY KEY, FUNCTION_NAME VARCHAR(128), "
                + "FUNCTION_CODE VARCHAR(64), USER_ID VARCHAR(64), USER_NAME VARCHAR(128), "
                + "FILE_TYPE VARCHAR(16), BUSINESS_PARAMS CLOB, VIEW_PARAMS VARCHAR(2000), "
                + "PARAM_MD5 CHAR(32), STATUS VARCHAR(20), RETRY_COUNT INT DEFAULT 0, "
                + "WORKER_NODE VARCHAR(256), REUSLT_FILE VARCHAR(1024), FILE_NAME VARCHAR(512), "
                + "FILE_BYTE_SIZE BIGINT, FILE_SIZE VARCHAR(64), TOTAL_ROWS BIGINT, "
                + "EXPORT_DURATION_MS BIGINT, DOWNLOAD_TIME TIMESTAMP, ERROR_CODE VARCHAR(64), "
                + "ERROR_MESSAGE VARCHAR(2000), CREATED_TIME TIMESTAMP, UPDATE_TIME TIMESTAMP, "
                + "LOCK_VERSION INT DEFAULT 0, DEL_FLAG TINYINT DEFAULT 0, DELETE_TIME TIMESTAMP)");
        statements.add("CREATE TABLE jxd_datamodel_single ("
                + "MODEL_CODE VARCHAR(64) PRIMARY KEY, CLASS_INFO_ID VARCHAR(64), "
                + "MODEL_NAME VARCHAR(200), MODEL_DESC VARCHAR(500), MODEL_TYPE VARCHAR(32), "
                + "READ_DB_TYPE VARCHAR(32), WRITE_DB_TYPE VARCHAR(32), IS_APPEND INT DEFAULT 0)");
        statements.add("CREATE TABLE jxd_datamodel_readinfo ("
                + "READINFO_ID VARCHAR(64) PRIMARY KEY, MODEL_CODE VARCHAR(64), "
                + "DATASOURCE_ID VARCHAR(64), DBTYPE VARCHAR(32), `SQL` CLOB)");
        statements.add("CREATE TABLE jxd_datamodel_field ("
                + "FIELD_KEY VARCHAR(128), FIELD_ALIAS VARCHAR(128), FIELD_LABEL VARCHAR(128), "
                + "FIELD_TYPE VARCHAR(32), FIELD_DESC VARCHAR(256), FIELD_HIDE BOOLEAN, "
                + "BACK_FUNC VARCHAR(64), model_code VARCHAR(64))");
        statements.add("CREATE TABLE jxd_singlemodel_params ("
                + "PARAM VARCHAR(128), PARAM_DESC VARCHAR(256), PARAM_TYPE VARCHAR(32), "
                + "CRITERIA_LEFT VARCHAR(64), CALC_METHOD VARCHAR(64), DEFAULT_VALUE VARCHAR(128), "
                + "must_not_empty BOOLEAN, model_code VARCHAR(64))");
        statements.add("CREATE TABLE jxd_datamodel_datasource ("
                + "SEQ_NO VARCHAR(64) PRIMARY KEY, DATA_SOURCE_NAME VARCHAR(128), DB_TYPE VARCHAR(32), "
                + "DB_URL VARCHAR(1024), DATA_BASE VARCHAR(128), DB_USER VARCHAR(64), "
                + "DB_PASS_CODE VARCHAR(256), MAXCONNE INT, MAXSHARE INT, MINCACHE INT)");
        statements.add("CREATE TABLE src_ast_info ("
                + "SEC_ID VARCHAR(32), VDATE DATE, SEC_NAME VARCHAR(100), "
                + "COUPON_SPECIES VARCHAR(32), STOCK_INVEST_NATURE VARCHAR(32), "
                + "CHENG_TOU_LEVEL VARCHAR(32), CHENG_TOU_FLAG VARCHAR(32), IS_MODIFY VARCHAR(4))");
        statements.add("CREATE TABLE tag_st_asset_ind_value ("
                + "PORT_ID VARCHAR(64), PORT_NAME VARCHAR(128), MANAGERS VARCHAR(128), "
                + "DEAL_DEPT VARCHAR(128), SEC_TAG VARCHAR(128), RAT DECIMAL(18,6), DATA_DATE VARCHAR(20))");
        return statements;
    }
}
