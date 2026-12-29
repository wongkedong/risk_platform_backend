package com.jxrisk.app.acl;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.jxdatamid.spi.infra.CacheEnvelope;
import com.jxrisk.app.acl.fin.FinNodeRouter;
import com.jxrisk.app.acl.log.SensitiveLogSanitizer;
import com.jxrisk.app.platform.cache.CacheInvalidationService;
import com.jxrisk.app.platform.cache.CacheKeyBuilder;
import com.jxrisk.app.platform.auth.JwtTokenProvider;
import com.jxrisk.app.platform.cache.CaffeineResultCache;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import javax.sql.DataSource;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AclFinBatchIntegrationTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final WireMockServer ONLINE = new WireMockServer(options().dynamicPort());
    private static final WireMockServer HEAVY = new WireMockServer(options().dynamicPort());
    private static final String JDBC_URL = "jdbc:h2:mem:acl_it_" + UUID.randomUUID().toString().replace("-", "")
            + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";
    private static final String HMAC_SECRET = "test-secret";

    static {
        ONLINE.start();
        HEAVY.start();
        AclTestDatabase.initialize(JDBC_URL);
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
        accessToken = jwtTokenProvider.generateAccessToken("acl-tester", "default", "S", java.util.List.of());
        ONLINE.resetAll();
        HEAVY.resetAll();
        cacheInvalidationService.clearHistory();
        resultCache.evictByNamespace("default");
        try (Connection conn = aclDataSource.getConnection();
             var st = conn.createStatement()) {
            for (String table : List.of("jx_acl_task", "jx_acl_idempotency",
                    "jx_acl_cache_invalidation_log", "jxd_interfacelog", "export_task",
                    "cjc_view", "tm_sys_parameter", "jxd_datamodel_single",
                    "jxd_datamodel_readinfo", "jxd_datamodel_field",
                    "jxd_singlemodel_params", "jxd_datamodel_datasource")) {
                st.execute("DELETE FROM " + table);
            }
        }
    }

    @AfterEach
    void tearDown() {
        ONLINE.resetAll();
        HEAVY.resetAll();
    }

    @Test
    void t4_01_onlineGetPyResultRoutesToOnlinePoolAndAsyncExportGoesHeavy() throws Exception {
        seedView("PRM_ST_0004_FXYZ_API", "{\"appType\":\"DATAMODEL\",\"appApi\":\"\","
                + "\"appFields\":[{\"key\":\"PORT_ID\"}],\"appGroupList\":[],\"sortByList\":[]}");
        seedCacheSwitch("true");
        String pyResult = "{\"code\":\"0\",\"status\":true,\"message\":\"ok\",\"records\":1,\"total\":1,"
                + "\"root\":[{\"PORT_ID\":\"P1\",\"default_ind_lib.NAV\":1.2345}],"
                + "\"data\":[],\"ind_name_list\":[{\"indCode\":\"NAV\"}],\"msg_list\":[],\"dataCount\":\"1\"}";
        ONLINE.stubFor(post(urlEqualTo("/robot_tool/query_ind_libs"))
                .willReturn(aResponse().withStatus(200)
                        .withHeader("Content-Type", "application/json").withBody(pyResult)));
        HEAVY.stubFor(post(urlEqualTo("/robot_tool/query_ind_libs"))
                .willReturn(aResponse().withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"code\":\"0\",\"status\":true,\"message\":\"accepted\"}")));

        Map<String, Object> syncBody = new LinkedHashMap<>();
        syncBody.put("resource", "PRM_ST_0004_FXYZ_API");
        syncBody.put("paramMaps", Map.of("PORT_IDS", "P1,P2", "DATA_DATE", "2022-08-31"));
        HttpResponse<String> syncResponse = postJson("/api/v1/acl/fin/getPyResult", syncBody,
                Map.of("X-Operator-Id", "u001"));
        assertThat(syncResponse.statusCode()).isEqualTo(200);
        JsonNode syncJson = MAPPER.readTree(syncResponse.body());
        assertThat(syncJson.get("code").asText()).isEqualTo("0");
        JsonNode syncData = syncJson.get("data");
        assertThat(syncData.get("status").asBoolean()).isTrue();
        assertThat(syncData.get("root").get(0).get("PORT_ID").asText()).isEqualTo("P1");
        assertThat(syncData.get("cacheEnabled").asBoolean()).isTrue();
        ONLINE.verify(1, postRequestedFor(urlEqualTo("/robot_tool/query_ind_libs")));
        assertThat(HEAVY.countRequestsMatching(
                postRequestedFor(urlEqualTo("/robot_tool/query_ind_libs")).build()).getCount()).isZero();

        Map<String, Object> asyncBody = new LinkedHashMap<>();
        asyncBody.put("resource", "PRM_ST_0004_FXYZ_API");
        Map<String, Object> asyncParams = new LinkedHashMap<>();
        asyncParams.put("PORT_IDS", "P1,P2");
        asyncParams.put("is_async_export", true);
        asyncBody.put("paramMaps", asyncParams);
        HttpResponse<String> asyncResponse = postJson("/api/v1/acl/fin/getPyResult", asyncBody,
                Map.of("X-Operator-Id", "u001"));
        assertThat(asyncResponse.statusCode()).isEqualTo(200);
        JsonNode asyncJson = MAPPER.readTree(asyncResponse.body());
        assertThat(asyncJson.get("code").asText()).isEqualTo("0");
        JsonNode receipt = asyncJson.get("data");
        String taskId = receipt.get("taskId").asText();
        assertThat(taskId).isNotBlank();
        assertThat(receipt.get("state").asText()).isEqualTo("QUEUED");

        awaitUntil(() -> HEAVY.countRequestsMatching(
                postRequestedFor(urlEqualTo("/robot_tool/query_ind_libs")).build()).getCount() >= 1,
                Duration.ofSeconds(5));
        assertThat(ONLINE.countRequestsMatching(
                postRequestedFor(urlEqualTo("/robot_tool/query_ind_libs")).build()).getCount()).isEqualTo(1);

        Map<String, Object> taskRow = querySingleRow(
                "SELECT queue_name, task_type, state FROM jx_acl_task WHERE task_id = ?", taskId);
        assertThat(taskRow.get("queue_name")).isEqualTo("fin-heavy");
        assertThat(taskRow.get("task_type")).isEqualTo("EXPORT_ASYNC");
        Map<String, Object> exportRow = querySingleRow(
                "SELECT STATUS, REUSLT_FILE FROM export_task WHERE TASK_ID = ?", taskId);
        assertThat(exportRow).isNotNull();
    }

    @Test
    void t4_02_stressTaskIdempotencyAndSseStream() throws Exception {
        HEAVY.stubFor(post(urlEqualTo("/tool/run_method/stress_test_base"))
                .willReturn(aResponse().withStatus(200).withFixedDelay(500)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"code\":\"0\",\"status\":true,\"message\":\"ok\"}")));
        Map<String, Object> body = sampleStressBody("T4-02-stress", "SCENE-02");
        HttpResponse<String> first = postJson("/api/v1/acl/fin/stress-test", body,
                Map.of("X-Operator-Id", "u002"));
        assertThat(first.statusCode()).isEqualTo(200);
        JsonNode firstJson = MAPPER.readTree(first.body());
        assertThat(firstJson.get("code").asText()).isEqualTo("0");
        String taskId = firstJson.get("data").get("taskId").asText();
        assertThat(firstJson.get("data").get("state").asText()).isEqualTo("QUEUED");

        HttpResponse<String> second = postJson("/api/v1/acl/fin/stress-test", body,
                Map.of("X-Operator-Id", "u002"));
        assertThat(second.statusCode()).isEqualTo(200);
        assertThat(MAPPER.readTree(second.body()).get("data").get("taskId").asText()).isEqualTo(taskId);

        List<SseFrame> frames = readSse(taskId, null, Duration.ofSeconds(8));
        List<String> eventNames = frames.stream().map(SseFrame::event).toList();
        assertThat(eventNames.get(0)).isEqualTo("snapshot");
        int progressCount = (int) eventNames.stream().filter("progress"::equals).count();
        assertThat(progressCount).isGreaterThan(0);
        assertThat(eventNames.get(eventNames.size() - 1)).isEqualTo("terminal");
        long lastSeq = 0;
        String terminalState = null;
        for (SseFrame frame : frames) {
            JsonNode data = MAPPER.readTree(frame.data());
            if ("progress".equals(frame.event())) {
                long seq = data.get("seq").asLong();
                assertThat(seq).isGreaterThan(lastSeq);
                lastSeq = seq;
                assertThat(data.get("phase").asText()).isNotBlank();
            }
            if ("terminal".equals(frame.event())) {
                terminalState = data.get("state").asText();
            }
        }
        assertThat(terminalState).isEqualTo("SUCCEEDED");
        HEAVY.verify(1, postRequestedFor(urlEqualTo("/tool/run_method/stress_test_base")));

        // Last-Event-ID resume: reconnect after the first progress event should not replay it again.
        SseFrame firstProgress = frames.stream().filter(f -> "progress".equals(f.event())).findFirst().orElseThrow();
        List<SseFrame> resumed = readSse(taskId, firstProgress.id(), Duration.ofSeconds(5));
        assertThat(resumed.get(0).event()).isEqualTo("snapshot");
        assertThat(resumed.stream().filter(f -> "progress".equals(f.event()))
                .allMatch(f -> Long.parseLong(f.id()) > Long.parseLong(firstProgress.id()))).isTrue();
        assertThat(resumed.get(resumed.size() - 1).event()).isEqualTo("terminal");
    }

    @Test
    void t4_03_cancelRunningStressTaskTransitionsToCancelledWithoutInvalidation() throws Exception {
        HEAVY.stubFor(post(urlEqualTo("/tool/run_method/stress_test_base"))
                .willReturn(aResponse().withStatus(200).withFixedDelay(1200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("{\"code\":\"0\",\"status\":true,\"message\":\"ok\"}")));
        int historyBefore = cacheInvalidationService.history().size();
        Map<String, Object> body = sampleStressBody("T4-03-stress", "SCENE-03");
        HttpResponse<String> submit = postJson("/api/v1/acl/fin/stress-test", body,
                Map.of("X-Operator-Id", "u003"));
        String taskId = MAPPER.readTree(submit.body()).get("data").get("taskId").asText();

        awaitUntil(() -> receiptState(taskId).equals("RUNNING"), Duration.ofSeconds(3));
        HttpResponse<String> cancel = postJson("/api/v1/acl/tasks/" + taskId + "/cancel",
                Map.of(), Map.of());
        assertThat(cancel.statusCode()).isEqualTo(200);
        JsonNode cancelJson = MAPPER.readTree(cancel.body());
        assertThat(cancelJson.get("data").get("state").asText()).isEqualTo("CANCELLED");

        // wait for the late downstream response to return and be discarded
        awaitUntil(() -> HEAVY.countRequestsMatching(
                postRequestedFor(urlEqualTo("/tool/run_method/stress_test_base")).build()).getCount() >= 1,
                Duration.ofSeconds(3));
        Thread.sleep(300);
        assertThat(receiptState(taskId)).isEqualTo("CANCELLED");
        assertThat(cacheInvalidationService.history()).hasSize(historyBefore);

        HttpResponse<String> events = get("/api/v1/acl/tasks/" + taskId + "/events");
        JsonNode eventsJson = MAPPER.readTree(events.body());
        boolean hasCancelledTerminal = false;
        for (JsonNode event : eventsJson.get("data")) {
            if ("terminal".equals(event.get("type").asText())
                    && "CANCELLED".equals(event.get("state").asText())) {
                hasCancelledTerminal = true;
            }
        }
        assertThat(hasCancelledTerminal).isTrue();
    }

    @Test
    void t4_04_inboundLegacyFacadeUpdatesExportTaskAndReturnsModelConfig() throws Exception {
        Instant now = Instant.now();
        exec("INSERT INTO export_task (TASK_ID, FUNCTION_NAME, FUNCTION_CODE, USER_ID, FILE_TYPE, "
                        + "BUSINESS_PARAMS, PARAM_MD5, STATUS, RETRY_COUNT, CREATED_TIME, UPDATE_TIME, "
                        + "LOCK_VERSION, DEL_FLAG) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                "exp-cb-1", "export", "export", "u004", "XLSX", "{}", "0123456789abcdef0123456789abcdef",
                "RUNNING", 0, Timestamp.from(now), Timestamp.from(now), 0, 0);
        exec("INSERT INTO export_task (TASK_ID, FUNCTION_NAME, FUNCTION_CODE, USER_ID, FILE_TYPE, "
                        + "BUSINESS_PARAMS, PARAM_MD5, STATUS, RETRY_COUNT, CREATED_TIME, UPDATE_TIME, "
                        + "LOCK_VERSION, DEL_FLAG) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                "exp-cb-2", "export", "export", "u004", "XLSX", "{}", "fedcba9876543210fedcba9876543210",
                "RUNNING", 0, Timestamp.from(now), Timestamp.from(now), 0, 0);

        Map<String, Object> callback = new LinkedHashMap<>();
        callback.put("taskId", "exp-cb-1");
        callback.put("status", "SUCCESS");
        callback.put("reusltFile", "/data/export_folder/exp-cb-1.xlsx");
        callback.put("fileByteSize", 2048);
        callback.put("fileSize", "2KB");
        callback.put("totalRows", 100);
        callback.put("exportDurationMs", 1234);
        callback.put("fileType", "XLSX");
        callback.put("workerNode", "http://node-1:8000");
        HttpResponse<String> cbResponse = postJson("/export/pythonExportFinished", callback, Map.of());
        assertThat(cbResponse.statusCode()).isEqualTo(200);
        assertThat(MAPPER.readTree(cbResponse.body()).get("code").asText()).isEqualTo("0");
        Map<String, Object> row1 = querySingleRow(
                "SELECT STATUS, REUSLT_FILE, LOCK_VERSION FROM export_task WHERE TASK_ID = ?", "exp-cb-1");
        assertThat(row1.get("status")).isEqualTo("SUCCESS");
        assertThat(row1.get("reuslt_file")).isEqualTo("/data/export_folder/exp-cb-1.xlsx");
        assertThat(((Number) row1.get("lock_version")).intValue()).isEqualTo(1);

        // duplicate success callback is idempotent and does not bump LOCK_VERSION
        HttpResponse<String> duplicate = postJson("/export/pythonExportFinished", callback, Map.of());
        assertThat(duplicate.statusCode()).isEqualTo(200);
        Map<String, Object> row1Again = querySingleRow(
                "SELECT LOCK_VERSION FROM export_task WHERE TASK_ID = ?", "exp-cb-1");
        assertThat(((Number) row1Again.get("lock_version")).intValue()).isEqualTo(1);

        Map<String, Object> aliasCallback = new LinkedHashMap<>(callback);
        aliasCallback.put("taskId", "exp-cb-2");
        aliasCallback.put("reusltFile", "/data/export_folder/exp-cb-2.xlsx");
        HttpResponse<String> aliasResponse = postJson("/export/exportStatusUpdate", aliasCallback, Map.of());
        assertThat(aliasResponse.statusCode()).isEqualTo(200);
        Map<String, Object> row2 = querySingleRow(
                "SELECT STATUS, REUSLT_FILE FROM export_task WHERE TASK_ID = ?", "exp-cb-2");
        assertThat(row2.get("status")).isEqualTo("SUCCESS");
        assertThat(row2.get("reuslt_file")).isEqualTo("/data/export_folder/exp-cb-2.xlsx");

        seedMetadata();
        HttpResponse<String> modelResponse = postJson("/dataModel/getModelConfigList",
                Map.of("mode_codes", List.of("m1")), Map.of());
        assertThat(modelResponse.statusCode()).isEqualTo(200);
        JsonNode models = MAPPER.readTree(modelResponse.body());
        assertThat(models.get("size").asInt()).isEqualTo(1);
        assertThat(models.get("list").get(0).get("modelCode").asText()).isEqualTo("m1");
        assertThat(models.get("list").get(0).get("config").get("readInfo").get("sql").asText())
                .contains("select");

        HttpResponse<String> connResponse = postJson("/dataModel/getAllDbConnList", Map.of(), Map.of());
        assertThat(connResponse.statusCode()).isEqualTo(200);
        JsonNode conns = MAPPER.readTree(connResponse.body());
        assertThat(conns.get("size").asInt()).isEqualTo(1);
        assertThat(conns.get("list").get(0).get("password").asText()).isEqualTo("***");

        HttpResponse<String> portResponse = postJson("/port/getUserPortList", Map.of(), Map.of());
        assertThat(portResponse.statusCode()).isEqualTo(200);
        assertThat(MAPPER.readTree(portResponse.body()).get("size").asInt()).isEqualTo(0);
    }

    @Test
    void t4_05_timeoutAndSensitiveSanitization() throws Exception {
        seedView("PRM_ST_0004_FXYZ_API", "{\"appType\":\"DATAMODEL\",\"appFields\":[],"
                + "\"appGroupList\":[],\"sortByList\":[]}");
        ONLINE.stubFor(post(urlEqualTo("/robot_tool/query_ind_libs"))
                .willReturn(aResponse().withStatus(504).withBody("gateway timeout")));

        Logger aclLogger = (Logger) LoggerFactory.getLogger("com.jxrisk.app.acl");
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        aclLogger.addAppender(appender);
        try {
            Map<String, Object> params = new LinkedHashMap<>();
            params.put("port_ids", "P001,P002,P003,P004,P005,P006");
            params.put("password", "SuperSecret123!");
            params.put("DATA_DATE", "2022-08-31");
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("resource", "PRM_ST_0004_FXYZ_API");
            body.put("paramMaps", params);
            body.put("curUser", Map.of("userName", "zhangsan", "realName", "Zhang San", "orgCode", "D1"));

            HttpResponse<String> response = postJson("/api/v1/acl/fin/getPyResult", body,
                    Map.of("X-Operator-Id", "u005"));
            assertThat(response.statusCode()).isEqualTo(504);
            JsonNode json = MAPPER.readTree(response.body());
            assertThat(json.get("code").asText()).isEqualTo("40004");

            List<String> lines = appender.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
            assertThat(lines).anyMatch(line -> line.contains("ACL fin getPyResult request="));
            assertThat(lines).noneMatch(line -> line.contains("SuperSecret123!"));
            assertThat(lines).noneMatch(line -> line.contains("P001,P002,P003"));
            assertThat(lines).anyMatch(line -> line.contains("***") && line.contains("count=6")
                    && line.contains("digest="));
        } finally {
            aclLogger.detachAppender(appender);
            appender.stop();
        }

        List<Map<String, Object>> logs = queryRows(
                "SELECT curstatus, endtime, req_msg, errormsg FROM jxd_interfacelog "
                        + "WHERE sourceid = ? ORDER BY seq_no DESC", "PRM_ST_0004_FXYZ_API");
        assertThat(logs).isNotEmpty();
        Map<String, Object> logRow = logs.get(0);
        assertThat(logRow.get("endtime")).isNotNull();
        String reqMsg = String.valueOf(logRow.get("req_msg"));
        assertThat(reqMsg).doesNotContain("SuperSecret123!");
        assertThat(reqMsg).doesNotContain("P001,P002,P003");
        assertThat(reqMsg).contains("***");
        assertThat(reqMsg).contains("count=6");
        assertThat(reqMsg).contains("digest=");
        assertThat(String.valueOf(logRow.get("errormsg"))).contains("40004");
    }

    @Test
    void t4_06_batchCallbackInvalidatesOnSuccessOnlyAndIsIdempotent() throws Exception {
        String keyA = CacheKeyBuilder.build("default", "master", "asset", "list", "2026-12-29", "p1", Map.of());
        String keyB = CacheKeyBuilder.build("default", "master", "asset", "list", "2026-12-30", "p1", Map.of());
        resultCache.put(envelope(keyA, "2026-12-29"));
        resultCache.put(envelope(keyB, "2026-12-30"));

        Map<String, Object> successBody = new LinkedHashMap<>();
        successBody.put("eventId", "evt-succ-1");
        successBody.put("eventType", "ETL_PLUGIN_LOAD");
        successBody.put("state", "SUCCEEDED");
        successBody.put("tenantId", "default");
        successBody.put("bizDate", "2026-12-29");
        successBody.put("affectedBusinessDates", List.of("2026-12-29"));
        successBody.put("affectedTables", List.of("dwd_ast_info"));
        HttpResponse<String> successResponse = postSignedCallback(successBody);
        assertThat(successResponse.statusCode()).isEqualTo(200);
        JsonNode successJson = MAPPER.readTree(successResponse.body());
        assertThat(successJson.get("code").asText()).isEqualTo("0");
        assertThat(successJson.get("data").get("invalidated").asBoolean()).isTrue();
        assertThat(successJson.get("data").get("level").asText()).isEqualTo("L1");
        assertThat(resultCache.get(keyA)).isEmpty();
        assertThat(resultCache.get(keyB)).isPresent();
        assertThat(countAuditRows("evt-succ-1")).isEqualTo(1);
        Map<String, Object> audit = querySingleRow(
                "SELECT invalidation_level, affected_dates FROM jx_acl_cache_invalidation_log WHERE event_id = ?",
                "evt-succ-1");
        assertThat(audit.get("invalidation_level")).isEqualTo("L1");
        assertThat(String.valueOf(audit.get("affected_dates"))).contains("2026-12-29");

        HttpResponse<String> duplicate = postSignedCallback(successBody);
        assertThat(duplicate.statusCode()).isEqualTo(200);
        JsonNode duplicateJson = MAPPER.readTree(duplicate.body());
        assertThat(duplicateJson.get("data").get("duplicate").asBoolean()).isTrue();
        assertThat(countAuditRows("evt-succ-1")).isEqualTo(1);

        resultCache.put(envelope(keyA, "2026-12-29"));
        Map<String, Object> failedBody = new LinkedHashMap<>(successBody);
        failedBody.put("eventId", "evt-fail-1");
        failedBody.put("state", "FAILED");
        HttpResponse<String> failedResponse = postSignedCallback(failedBody);
        assertThat(failedResponse.statusCode()).isEqualTo(200);
        JsonNode failedJson = MAPPER.readTree(failedResponse.body());
        assertThat(failedJson.get("data").get("invalidated").asBoolean()).isFalse();
        assertThat(failedJson.get("data").get("level").asText()).isEqualTo("SKIPPED");
        assertThat(resultCache.get(keyA)).isPresent();
        assertThat(countAuditRows("evt-fail-1")).isEqualTo(1);

        long epochBefore = cacheInvalidationService.currentEpoch("default");
        Map<String, Object> platformBody = new LinkedHashMap<>();
        platformBody.put("eventId", "evt-platform-1");
        platformBody.put("eventType", "batch_platform_date");
        platformBody.put("state", "SUCCEEDED");
        platformBody.put("tenantId", "default");
        HttpResponse<String> platformResponse = postSignedCallback(platformBody);
        assertThat(platformResponse.statusCode()).isEqualTo(200);
        JsonNode platformJson = MAPPER.readTree(platformResponse.body());
        assertThat(platformJson.get("data").get("level").asText()).isEqualTo("L3");
        assertThat(cacheInvalidationService.currentEpoch("default")).isEqualTo(epochBefore + 1);
        Map<String, Object> platformAudit = querySingleRow(
                "SELECT invalidation_level, forced_epoch FROM jx_acl_cache_invalidation_log WHERE event_id = ?",
                "evt-platform-1");
        assertThat(platformAudit.get("invalidation_level")).isEqualTo("L3");
        assertThat(platformAudit.get("forced_epoch")).isNotNull();

        // invalid signature and expired timestamp are rejected
        String raw = MAPPER.writeValueAsString(successBody);
        String timestamp = String.valueOf(Instant.now().getEpochSecond());
        HttpResponse<String> badSignature = postRaw("/internal/acl/batch-callback", raw,
                Map.of("X-Acl-Timestamp", timestamp, "X-Acl-Signature", "deadbeef"));
        assertThat(badSignature.statusCode()).isEqualTo(400);
        String expiredTimestamp = String.valueOf(Instant.now().minus(Duration.ofMinutes(10)).getEpochSecond());
        HttpResponse<String> expired = postRaw("/internal/acl/batch-callback", raw,
                Map.of("X-Acl-Timestamp", expiredTimestamp,
                        "X-Acl-Signature", hmac(HMAC_SECRET, expiredTimestamp + "." + raw)));
        assertThat(expired.statusCode()).isEqualTo(400);
    }

    private Map<String, Object> sampleStressBody(String testName, String sceneId) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("task_type", "stress_test_base");
        body.put("base_date", "2022-08-31");
        body.put("port_ids", "P1,P2");
        body.put("scene_id", sceneId);
        body.put("test_name", testName);
        body.put("PENETRATE_TYPE", "Y");
        return body;
    }

    private CacheEnvelope envelope(String key, String bizDate) {
        return new CacheEnvelope(
                key, "default", "v1", "default", "master", "asset", "list",
                bizDate, "p1", List.of(bizDate), List.of("dwd_ast_info"), List.of("dwd_ast_info"),
                CacheKeyBuilder.paramDigest(Map.of()), Instant.now(), 300, "1", 0L, "row");
    }

    private void seedView(String viewName, String viewParams) throws Exception {
        exec("INSERT INTO cjc_view (SEQ_NO, LABEL_TYPE, VIEW_NAME, VIEW_PARAMS, CREATE_USER, "
                        + "CREATE_TIME, UPDATE_USER, UPDATE_TIME) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                UUID.randomUUID().toString().substring(0, 20), "API", viewName, viewParams,
                "system", Timestamp.from(Instant.now()), "system", Timestamp.from(Instant.now()));
    }

    private void seedCacheSwitch(String value) throws Exception {
        exec("INSERT INTO tm_sys_parameter (PARACODE, DATATYPE, PARANAME, PARAVALUE, SYSID) "
                + "VALUES (?, ?, ?, ?, ?)", "TICM-ZT", "SWITCH", "缓存开关", value, "TICM");
    }

    private void seedMetadata() throws Exception {
        exec("INSERT INTO jxd_datamodel_datasource (SEQ_NO, DATA_SOURCE_NAME, DB_TYPE, DB_URL, "
                        + "DATA_BASE, DB_USER, DB_PASS_CODE, MAXCONNE, MAXSHARE, MINCACHE) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                "ds1", "clickhouse-main", "CLICKHOUSE", "127.0.0.1:8123", "cebrisk",
                "reader", "secret-pass", 8, 2, 1);
        exec("INSERT INTO jxd_datamodel_single (MODEL_CODE, CLASS_INFO_ID, MODEL_NAME, MODEL_DESC, "
                        + "MODEL_TYPE, READ_DB_TYPE, WRITE_DB_TYPE, IS_APPEND) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                "m1", "CLS-1", "模型一", "测试模型", "SQL", "MYSQL", "MYSQL", 0);
        exec("INSERT INTO jxd_datamodel_readinfo (READINFO_ID, MODEL_CODE, DATASOURCE_ID, DBTYPE, `SQL`) "
                        + "VALUES (?, ?, ?, ?, ?)",
                "ri1", "m1", "ds1", "MYSQL", "select * from t1 where dt = #{dt}");
        exec("INSERT INTO jxd_datamodel_field (FIELD_KEY, FIELD_ALIAS, FIELD_LABEL, FIELD_TYPE, "
                        + "FIELD_DESC, FIELD_HIDE, BACK_FUNC, model_code) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                "PORT_ID", "PORT_ID", "组合", "STRING", "组合代码", false, null, "m1");
        exec("INSERT INTO jxd_singlemodel_params (PARAM, PARAM_DESC, PARAM_TYPE, CRITERIA_LEFT, "
                        + "CALC_METHOD, DEFAULT_VALUE, must_not_empty, model_code) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                "dt", "日期", "DATE", "dt", "EQ", "2022-08-31", true, "m1");
    }

    private HttpResponse<String> postSignedCallback(Map<String, Object> body) throws Exception {
        String raw = MAPPER.writeValueAsString(body);
        String timestamp = String.valueOf(Instant.now().getEpochSecond());
        String signature = hmac(HMAC_SECRET, timestamp + "." + raw);
        return postRaw("/internal/acl/batch-callback", raw,
                Map.of("X-Acl-Timestamp", timestamp, "X-Acl-Signature", signature));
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

    private HttpResponse<String> postRaw(String path, String raw, Map<String, String> headers) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(raw, StandardCharsets.UTF_8));
        headers.forEach(builder::header);
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .timeout(Duration.ofSeconds(5)).GET();
        if (path.startsWith("/api/v1")) {
            builder.header("Authorization", "Bearer " + accessToken);
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private List<SseFrame> readSse(String taskId, String lastEventId, Duration timeout) throws Exception {
        ExecutorService executor = Executors.newSingleThreadExecutor();
        Future<List<SseFrame>> future = executor.submit(() -> {
            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
            HttpRequest.Builder builder = HttpRequest.newBuilder(
                            URI.create(baseUrl() + "/api/v1/acl/tasks/" + taskId + "/events/stream"))
                    .timeout(timeout)
                    .header("Accept", "text/event-stream")
                    .header("Authorization", "Bearer " + accessToken)
                    .GET();
            if (lastEventId != null && !lastEventId.isBlank()) {
                builder.header("Last-Event-ID", lastEventId);
            }
            HttpResponse<InputStream> response = client.send(builder.build(),
                    HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() != 200) {
                throw new IllegalStateException("SSE status=" + response.statusCode());
            }
            assertThat(response.headers().firstValue("Content-Type").orElse("")).contains("text/event-stream");
            List<SseFrame> frames = new ArrayList<>();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
                String line;
                String event = null;
                String id = null;
                StringBuilder data = null;
                while ((line = reader.readLine()) != null) {
                    if (line.isEmpty()) {
                        if (event != null) {
                            frames.add(new SseFrame(event, id, data == null ? "" : data.toString()));
                            if ("terminal".equals(event)) {
                                break;
                            }
                        }
                        event = null;
                        id = null;
                        data = null;
                        continue;
                    }
                    if (line.startsWith(":")) {
                        continue;
                    }
                    int idx = line.indexOf(':');
                    String field = idx >= 0 ? line.substring(0, idx) : line;
                    String value = idx >= 0 ? line.substring(idx + 1) : "";
                    if (value.startsWith(" ")) {
                        value = value.substring(1);
                    }
                    if ("event".equals(field)) {
                        event = value;
                    } else if ("id".equals(field)) {
                        id = value;
                    } else if ("data".equals(field)) {
                        if (data == null) {
                            data = new StringBuilder();
                        } else {
                            data.append('\n');
                        }
                        data.append(value);
                    }
                }
            }
            return frames;
        });
        try {
            return future.get(timeout.toMillis() + 2000, TimeUnit.MILLISECONDS);
        } catch (TimeoutException ex) {
            future.cancel(true);
            throw new AssertionError("SSE stream timed out", ex);
        } finally {
            executor.shutdownNow();
        }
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

    private void awaitUntil(java.util.function.BooleanSupplier condition, Duration timeout) throws Exception {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < deadline) {
            if (condition.getAsBoolean()) {
                return;
            }
            Thread.sleep(50);
        }
        assertThat(condition.getAsBoolean()).isTrue();
    }

    private int countAuditRows(String eventId) throws Exception {
        try (Connection conn = aclDataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT COUNT(*) FROM jx_acl_cache_invalidation_log WHERE event_id = ?")) {
            ps.setString(1, eventId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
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

    private Map<String, Object> querySingleRow(String sql, Object... params) throws Exception {
        List<Map<String, Object>> rows = queryRows(sql, params);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private List<Map<String, Object>> queryRows(String sql, Object... params) throws Exception {
        List<Map<String, Object>> rows = new ArrayList<>();
        try (Connection conn = aclDataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                int columns = rs.getMetaData().getColumnCount();
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (int i = 1; i <= columns; i++) {
                        Object value = rs.getObject(i);
                        if (value instanceof java.sql.Clob clob) {
                            value = clob.getSubString(1, (int) clob.length());
                        }
                        row.put(rs.getMetaData().getColumnLabel(i).toLowerCase(java.util.Locale.ROOT),
                                value);
                    }
                    rows.add(row);
                }
            }
        }
        return rows;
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

    private record SseFrame(String event, String id, String data) {
    }
}
