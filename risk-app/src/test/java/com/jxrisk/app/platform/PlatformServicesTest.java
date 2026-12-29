package com.jxrisk.app.platform;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxrisk.app.platform.auth.JwtTokenProvider;
import com.jxrisk.app.platform.cache.CacheInvalidationService;
import com.jxrisk.app.platform.cache.CacheKeyBuilder;
import com.jxrisk.app.platform.cache.CaffeineResultCache;
import com.jxrisk.app.platform.dict.UnifiedDictService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class PlatformServicesTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String JDBC_URL = "jdbc:h2:mem:platform_it_"
            + UUID.randomUUID().toString().replace("-", "") + ";MODE=MySQL;DB_CLOSE_DELAY=-1";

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
        registry.add("jxdatamid.plugin-dir", () -> "./target/platform-test-empty-plugins");
    }

    @LocalServerPort
    private int port;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private CaffeineResultCache resultCache;

    @Autowired
    private CacheInvalidationService cacheInvalidationService;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3)).build();

    @BeforeEach
    void setUp() throws Exception {
        for (String table : List.of("sys_organ", "tm_sttc_datadict", "sys_datadict_list",
                "jxu_datadict_list", "sys_date", "jxu_sys_date", "sys_table_sort",
                "li_user_search_condition", "export_task", "user_download_task",
                "jxd_datamodel_datasource", "jxd_datamodel_single", "jxd_datamodel_dubbo",
                "jxd_datamodel_readinfo", "jxd_datamodel_field", "jxd_singlemodel_params",
                "jxd_dubmodel_params", "jxd_dmdubbo_field", "cjc_class_index_map",
                "adpt_interfacelog", "jx_acl_task", "jx_acl_cache_invalidation_log")) {
            exec("DELETE FROM " + table);
        }
        cacheInvalidationService.clearHistory();
        resultCache.evictByNamespace("default");
        seedAll();
    }

    @Test
    void t2_2_01_threeTrackDictsUnifiedShapeAndCacheHit() throws Exception {
        String token = userToken("alice");
        HttpResponse<String> upms = get("/api/v1/platform/dicts/upms/UPMS_SEX", token);
        assertThat(upms.statusCode()).isEqualTo(200);
        JsonNode upmsJson = MAPPER.readTree(upms.body());
        assertThat(upmsJson.get("code").asText()).isEqualTo("0");
        JsonNode upmsData = upmsJson.get("data");
        assertThat(upmsData.size()).isEqualTo(2);
        assertThat(upmsData.get(0).get("code").asText()).isEqualTo("M");
        assertThat(upmsData.get(0).get("label").asText()).isEqualTo("男");
        assertThat(upmsData.get(0).get("orderNo").asInt()).isEqualTo(1);
        assertThat(upmsData.get(0).get("defaultValue").asText()).isEqualTo("M");

        HttpResponse<String> sys = get("/api/v1/platform/dicts/sys/SYS_STATUS", token);
        assertThat(sys.statusCode()).isEqualTo(200);
        JsonNode sysData = MAPPER.readTree(sys.body()).get("data");
        assertThat(sysData.size()).isEqualTo(2);
        assertThat(sysData.get(0).get("code").asText()).isEqualTo("A");
        assertThat(sysData.get(0).get("label").asText()).isEqualTo("启用");

        HttpResponse<String> jxu = get("/api/v1/platform/dicts/jxu/JXU_FLAG", token);
        assertThat(jxu.statusCode()).isEqualTo(200);
        JsonNode jxuData = MAPPER.readTree(jxu.body()).get("data");
        assertThat(jxuData.size()).isEqualTo(2);
        assertThat(jxuData.get(0).get("code").asText()).isEqualTo("Y");
        assertThat(jxuData.get(0).get("label").asText()).isEqualTo("是");

        String expectedKey = UnifiedDictService.cacheKey("upms", "UPMS_SEX");
        assertThat(expectedKey).startsWith("v1:default:platform:dict:upms:latest:UPMS_SEX:");
        assertThat(CacheKeyBuilder.split(expectedKey)).hasSize(8);
        assertThat(resultCache.get(expectedKey)).isPresent();

        // Second request must be served from cache even after the underlying row changes.
        exec("UPDATE tm_sttc_datadict SET CNNAME = ? WHERE CLSNO = ? AND ITEMCODE = ?",
                "缓存修改", "UPMS_SEX", "M");
        HttpResponse<String> cached = get("/api/v1/platform/dicts/upms/UPMS_SEX", token);
        assertThat(MAPPER.readTree(cached.body()).get("data").get(0).get("label").asText())
                .isEqualTo("男");

        Map<String, Object> batchBody = new LinkedHashMap<>();
        batchBody.put("items", List.of(
                Map.of("source", "upms", "code", "UPMS_SEX"),
                Map.of("source", "sys", "code", "SYS_STATUS"),
                Map.of("source", "jxu", "code", "JXU_FLAG")));
        HttpResponse<String> batch = postJson("/api/v1/platform/dicts/batch", batchBody, token);
        assertThat(batch.statusCode()).isEqualTo(200);
        JsonNode batchData = MAPPER.readTree(batch.body()).get("data");
        assertThat(batchData.size()).isEqualTo(3);
        assertThat(batchData.get(0).get("source").asText()).isEqualTo("upms");
        assertThat(batchData.get(0).get("items").get(0).get("code").asText()).isEqualTo("M");

        HttpResponse<String> invalid = get("/api/v1/platform/dicts/unknown/CODE", token);
        assertThat(invalid.statusCode()).isEqualTo(400);
    }

    @Test
    void orgTreeBuildsHierarchyAndUsesCache() throws Exception {
        String token = userToken("alice");
        HttpResponse<String> first = get("/api/v1/platform/orgs/tree", token);
        assertThat(first.statusCode()).isEqualTo(200);
        JsonNode tree = MAPPER.readTree(first.body()).get("data");
        assertThat(tree.size()).isEqualTo(1);
        assertThat(tree.get(0).get("orgId").asText()).isEqualTo("ORG-ROOT");
        assertThat(tree.get(0).get("children").size()).isEqualTo(2);
        assertThat(tree.get(0).get("children").get(0).get("orgId").asText()).isEqualTo("ORG-1");
        assertThat(first.body()).doesNotContain("ORG-DISABLED");

        exec("UPDATE sys_organ SET ORGNAME = ? WHERE ORGID = ?", "缓存机构", "ORG-ROOT");
        HttpResponse<String> cached = get("/api/v1/platform/orgs/tree", token);
        assertThat(MAPPER.readTree(cached.body()).get("data").get(0).get("orgName").asText())
                .isEqualTo("总行");
    }

    @Test
    void t2_2_02_advanceBizDateUpdatesTwinTablesAndIncrementsEpochAfterCommit() throws Exception {
        String adminToken = adminToken();
        String userToken = userToken("alice");

        HttpResponse<String> current = get("/api/v1/platform/biz-date", userToken);
        assertThat(current.statusCode()).isEqualTo(200);
        assertThat(MAPPER.readTree(current.body()).get("data").get("bizDate").asText())
                .isEqualTo("2026-12-28");

        HttpResponse<String> forbidden = postJson("/api/v1/platform/biz-date/advance",
                Map.of("targetDate", "2026-12-30"), userToken);
        assertThat(forbidden.statusCode()).isEqualTo(403);
        assertThat(MAPPER.readTree(forbidden.body()).get("code").asText()).isEqualTo("70003");

        long epochBefore = resultCache.currentEpoch("default");
        cacheInvalidationService.clearHistory();
        HttpResponse<String> advance = postJson("/api/v1/platform/biz-date/advance",
                Map.of("targetDate", "2026-12-30"), adminToken);
        assertThat(advance.statusCode()).isEqualTo(200);
        assertThat(MAPPER.readTree(advance.body()).get("data").get("bizDate").asText())
                .isEqualTo("2026-12-30");

        assertThat(queryDate("SELECT CUR_DATE FROM sys_date WHERE SYSTEM_CODE = 'ALL'"))
                .isEqualTo(LocalDate.of(2026, 12, 30));
        assertThat(queryDate("SELECT APP_DATE FROM jxu_sys_date WHERE APP_CODE = 'ALL'"))
                .isEqualTo(LocalDate.of(2026, 12, 30));
        assertThat(resultCache.currentEpoch("default")).isEqualTo(epochBefore + 1);

        List<CacheInvalidationService.InvalidationRecord> history = cacheInvalidationService.getHistory();
        assertThat(history).anyMatch(r -> "L3".equals(r.level())
                && "PLATFORM_DATE_ADVANCED".equals(r.reason())
                && Long.valueOf(epochBefore + 1).equals(r.forcedEpoch()));
        assertThat(queryCount("SELECT COUNT(*) FROM jx_acl_cache_invalidation_log "
                + "WHERE invalidation_level = 'L3' AND reason = 'PLATFORM_DATE_ADVANCED'"))
                .isGreaterThanOrEqualTo(1L);
    }

    @Test
    void t2_2_03_preferencesAreIsolatedPerCurrentUser() throws Exception {
        String aliceToken = userToken("alice");
        String bobToken = userToken("bob");

        HttpResponse<String> saveAlice = putJson("/api/v1/platform/preferences/table-sort/grid1",
                Map.of("columns", List.of("name", "age")), aliceToken);
        assertThat(saveAlice.statusCode()).isEqualTo(200);
        JsonNode aliceView = MAPPER.readTree(saveAlice.body()).get("data");
        assertThat(aliceView.get("userId").asText()).isEqualTo("alice");
        assertThat(aliceView.get("configured").asBoolean()).isTrue();

        JsonNode aliceGet = MAPPER.readTree(
                get("/api/v1/platform/preferences/table-sort/grid1", aliceToken).body()).get("data");
        assertThat(aliceGet.get("columns").isArray()).isTrue();
        assertThat(aliceGet.get("columns").get(0).asText()).isEqualTo("name");

        JsonNode bobGet = MAPPER.readTree(
                get("/api/v1/platform/preferences/table-sort/grid1", bobToken).body()).get("data");
        assertThat(bobGet.get("configured").asBoolean()).isFalse();
        assertThat(bobGet.get("columns").isNull()).isTrue();

        // Bob attempts to spoof userId in the body; still stored under bob only.
        HttpResponse<String> saveBob = putJson("/api/v1/platform/preferences/table-sort/grid1",
                Map.of("userId", "alice", "columns", List.of("bobOnly")), bobToken);
        assertThat(saveBob.statusCode()).isEqualTo(200);
        JsonNode aliceAfter = MAPPER.readTree(
                get("/api/v1/platform/preferences/table-sort/grid1", aliceToken).body()).get("data");
        assertThat(aliceAfter.get("columns").get(0).asText()).isEqualTo("name");
        assertThat(queryCount("SELECT COUNT(*) FROM sys_table_sort WHERE table_id = 'grid1'"))
                .isEqualTo(2L);

        HttpResponse<String> saveCondition = putJson("/api/v1/platform/preferences/search-condition/form1",
                Map.of("condition", Map.of("status", "A", "org", "ORG-1")), aliceToken);
        assertThat(saveCondition.statusCode()).isEqualTo(200);
        JsonNode condition = MAPPER.readTree(
                get("/api/v1/platform/preferences/search-condition/form1", aliceToken).body()).get("data");
        assertThat(condition.get("condition").get("status").asText()).isEqualTo("A");
        assertThat(condition.get("configured").asBoolean()).isTrue();
    }

    @Test
    void t2_2_04_adminDatasourcesSanitizedAndPluginsAndCacheAudit() throws Exception {
        String admin = adminToken();
        String alice = userToken("alice");

        HttpResponse<String> datasources = get("/api/v1/admin/datasources", admin);
        assertThat(datasources.statusCode()).isEqualTo(200);
        String body = datasources.body();
        assertThat(body).doesNotContain("SuperSecretPass!");
        assertThat(body.toLowerCase()).doesNotContain("db_pass_code");
        assertThat(body.toLowerCase()).doesNotContain("secret");
        JsonNode dsData = MAPPER.readTree(body).get("data");
        assertThat(dsData.size()).isEqualTo(1);
        assertThat(dsData.get(0).get("dataSourceId").asText()).isEqualTo("dsd1");
        assertThat(dsData.get(0).get("hasPassword").asBoolean()).isTrue();

        HttpResponse<String> plugins = get("/api/v1/admin/plugins", admin);
        assertThat(plugins.statusCode()).isEqualTo(200);
        JsonNode pluginData = MAPPER.readTree(plugins.body()).get("data");
        List<String> pluginIds = new ArrayList<>();
        pluginData.get("plugins").forEach(p -> pluginIds.add(p.get("pluginId").asText()));
        assertThat(pluginIds).contains("MYSQL", "CLICKHOUSE", "POSTGRESQL",
                "jdbc-chunk-reader", "dwd-ast-info-processor", "clickhouse-idempotent-writer");
        assertThat(pluginData.get("conflicts").size()).isZero();

        HttpResponse<String> denied = get("/api/v1/admin/datasources", alice);
        assertThat(denied.statusCode()).isEqualTo(403);
        assertThat(MAPPER.readTree(denied.body()).get("code").asText()).isEqualTo("70003");

        HttpResponse<String> models = get("/api/v1/admin/models?page=1&pageSize=10", admin);
        assertThat(models.statusCode()).isEqualTo(200);
        JsonNode modelData = MAPPER.readTree(models.body()).get("data");
        assertThat(modelData.get("total").asInt()).isEqualTo(2);
        List<String> modelCodes = new ArrayList<>();
        modelData.get("records").forEach(m -> modelCodes.add(m.get("modelCode").asText()));
        assertThat(modelCodes).containsExactly("mdl_composite", "mdl_single");

        HttpResponse<String> detail = get("/api/v1/admin/models/mdl_single", admin);
        assertThat(detail.statusCode()).isEqualTo(200);
        JsonNode detailData = MAPPER.readTree(detail.body()).get("data");
        assertThat(detailData.get("modelKind").asText()).isEqualTo("SINGLE");
        assertThat(detailData.get("fields").size()).isEqualTo(1);
        assertThat(detailData.get("params").size()).isEqualTo(1);

        HttpResponse<String> logs = get("/api/v1/admin/etl/logs?page=1&pageSize=10", admin);
        assertThat(logs.statusCode()).isEqualTo(200);
        JsonNode logRecords = MAPPER.readTree(logs.body()).get("data").get("records");
        List<String> logSources = new ArrayList<>();
        logRecords.forEach(r -> logSources.add(r.get("source").asText()));
        assertThat(logSources).contains("ADPT_INTERFACELOG", "JX_ACL_TASK");

        // Populate a cache entry then evict by namespace.
        get("/api/v1/platform/dicts/upms/UPMS_SEX", alice);
        String dictKey = UnifiedDictService.cacheKey("upms", "UPMS_SEX");
        assertThat(resultCache.get(dictKey)).isPresent();
        HttpResponse<String> evict = postJson("/api/v1/admin/cache/evict",
                Map.of("namespace", "default"), admin);
        assertThat(evict.statusCode()).isEqualTo(200);
        assertThat(resultCache.get(dictKey)).isEmpty();

        HttpResponse<String> invalidationLogs = get("/api/v1/admin/cache/invalidation-logs?page=1&pageSize=10", admin);
        assertThat(invalidationLogs.statusCode()).isEqualTo(200);
        JsonNode invalidationData = MAPPER.readTree(invalidationLogs.body()).get("data");
        assertThat(invalidationData.get("total").asInt()).isGreaterThanOrEqualTo(1);
    }

    @Test
    void t2_2_05_downloadCenterAggregatesCurrentUserTasksAndMapsReusltFile() throws Exception {
        String alice = userToken("alice");
        HttpResponse<String> response = get("/api/v1/platform/downloads?page=1&pageSize=10", alice);
        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode data = MAPPER.readTree(response.body()).get("data");
        assertThat(data.get("total").asInt()).isEqualTo(3);
        assertThat(data.get("records").size()).isEqualTo(3);
        List<String> taskIds = new ArrayList<>();
        String resultFile = null;
        data.get("records").forEach(r -> {
            taskIds.add(r.get("taskId").asText());
        });
        for (JsonNode record : data.get("records")) {
            if ("exp-1".equals(record.get("taskId").asText())) {
                resultFile = record.get("resultFile").asText();
                assertThat(record.get("reusltFile").asText()).isEqualTo("/tmp/a.xlsx");
            }
        }
        assertThat(taskIds).contains("exp-1", "exp-2", "dl-1");
        assertThat(taskIds).doesNotContain("exp-b", "dl-b");
        assertThat(resultFile).isEqualTo("/tmp/a.xlsx");

        HttpResponse<String> paged = get("/api/v1/platform/downloads?page=1&pageSize=2", alice);
        JsonNode pageData = MAPPER.readTree(paged.body()).get("data");
        assertThat(pageData.get("records").size()).isEqualTo(2);
        assertThat(pageData.get("totalPages").asInt()).isEqualTo(2);
        HttpResponse<String> page2 = get("/api/v1/platform/downloads?page=2&pageSize=2", alice);
        assertThat(MAPPER.readTree(page2.body()).get("data").get("records").size()).isEqualTo(1);

        HttpResponse<String> cancelOwn = postJson("/api/v1/platform/downloads/exp-1/cancel", Map.of(), alice);
        assertThat(cancelOwn.statusCode()).isEqualTo(200);
        assertThat(MAPPER.readTree(cancelOwn.body()).get("data").get("cancelled").asBoolean()).isTrue();
        assertThat(queryString("SELECT STATUS FROM export_task WHERE TASK_ID = 'exp-1'"))
                .isEqualTo("CANCELLED");

        HttpResponse<String> cancelOther = postJson("/api/v1/platform/downloads/exp-b/cancel", Map.of(), alice);
        assertThat(cancelOther.statusCode()).isEqualTo(403);

        String bob = userToken("bob");
        JsonNode bobData = MAPPER.readTree(
                get("/api/v1/platform/downloads?page=1&pageSize=10", bob).body()).get("data");
        assertThat(bobData.get("total").asInt()).isEqualTo(2);
    }

    // ------------------------------------------------------------------ helpers

    private String adminToken() {
        return jwtTokenProvider.generateAccessToken("admin", "ORG-ROOT", "S",
                List.of("datamid:admin:view", "platform:bizdate:advance"));
    }

    private String userToken(String userId) {
        return jwtTokenProvider.generateAccessToken(userId, "ORG-ROOT", "N",
                List.of("datamid:datasource:view"));
    }

    private HttpResponse<String> get(String path, String token) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .timeout(Duration.ofSeconds(10)).GET();
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> postJson(String path, Object body, String token) throws Exception {
        return sendJson("POST", path, body, token);
    }

    private HttpResponse<String> putJson(String path, Object body, String token) throws Exception {
        return sendJson("PUT", path, body, token);
    }

    private HttpResponse<String> sendJson(String method, String path, Object body, String token) throws Exception {
        String json = MAPPER.writeValueAsString(body == null ? Map.of() : body);
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8));
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private String baseUrl() {
        return "http://localhost:" + port;
    }

    private void seedAll() throws Exception {
        exec("INSERT INTO sys_organ (ORGID, SUPTOTORG, ORGNAME, EFFECTFLAG) VALUES (?, ?, ?, ?)",
                "ORG-ROOT", null, "总行", "E");
        exec("INSERT INTO sys_organ (ORGID, SUPTOTORG, ORGNAME, EFFECTFLAG) VALUES (?, ?, ?, ?)",
                "ORG-1", "ORG-ROOT", "分行一", "E");
        exec("INSERT INTO sys_organ (ORGID, SUPTOTORG, ORGNAME, EFFECTFLAG) VALUES (?, ?, ?, ?)",
                "ORG-2", "ORG-ROOT", "分行二", "E");
        exec("INSERT INTO sys_organ (ORGID, SUPTOTORG, ORGNAME, EFFECTFLAG) VALUES (?, ?, ?, ?)",
                "ORG-DISABLED", "ORG-ROOT", "停用分行", "D");

        exec("INSERT INTO tm_sttc_datadict (CLSNO, ITEMCODE, ORDERNO, CNNAME, TM_FLAG, EFFECTFLAG, DEFAULTVALUE) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)", "UPMS_SEX", "M", 1, "男", "E", "E", "M");
        exec("INSERT INTO tm_sttc_datadict (CLSNO, ITEMCODE, ORDERNO, CNNAME, TM_FLAG, EFFECTFLAG, DEFAULTVALUE) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)", "UPMS_SEX", "F", 2, "女", "E", "E", "F");
        exec("INSERT INTO tm_sttc_datadict (CLSNO, ITEMCODE, ORDERNO, CNNAME, TM_FLAG, EFFECTFLAG, DEFAULTVALUE) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)", "UPMS_SEX", "X", 3, "停用", "D", "E", "X");

        exec("INSERT INTO sys_datadict_list (DICT_CODE, ITEM_CODE, ITEM_VALUE, ORDER_NO, DEFAULT_VALUE) "
                + "VALUES (?, ?, ?, ?, ?)", "SYS_STATUS", "A", "启用", 1, "A");
        exec("INSERT INTO sys_datadict_list (DICT_CODE, ITEM_CODE, ITEM_VALUE, ORDER_NO, DEFAULT_VALUE) "
                + "VALUES (?, ?, ?, ?, ?)", "SYS_STATUS", "D", "停用", 2, "D");

        exec("INSERT INTO jxu_datadict_list (DICT_ID, DICT_CODE, ITEM_CODE, ITEM_VALUE, ORDER_NO, DEFAULT_VALUE) "
                + "VALUES (?, ?, ?, ?, ?, ?)", "1", "JXU_FLAG", "Y", "是", 1, "Y");
        exec("INSERT INTO jxu_datadict_list (DICT_ID, DICT_CODE, ITEM_CODE, ITEM_VALUE, ORDER_NO, DEFAULT_VALUE) "
                + "VALUES (?, ?, ?, ?, ?, ?)", "2", "JXU_FLAG", "N", "否", 2, "N");

        Timestamp oldDate = Timestamp.valueOf(LocalDate.of(2026, 12, 28).atStartOfDay());
        exec("INSERT INTO sys_date (CUR_DATE, SYSTEM_CODE, CREATE_USER, CREATE_DEPT, CREATE_TIME, "
                + "UPDATE_USER, UPDATE_TIME) VALUES (?, ?, ?, ?, ?, ?, ?)",
                oldDate, "ALL", "admin", null, oldDate, "admin", oldDate);
        exec("INSERT INTO jxu_sys_date (APP_CODE, APP_DATE, CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME) "
                + "VALUES (?, ?, ?, ?, ?, ?)", "ALL", oldDate, "admin", oldDate, "admin", oldDate);

        Timestamp now = Timestamp.valueOf(LocalDateTime.of(2026, 12, 28, 10, 0));
        exec("INSERT INTO export_task (TASK_ID, FUNCTION_NAME, FUNCTION_CODE, USER_ID, USER_NAME, FILE_TYPE, "
                        + "BUSINESS_PARAMS, PARAM_MD5, STATUS, REUSLT_FILE, FILE_NAME, FILE_SIZE, TOTAL_ROWS, "
                        + "CREATED_TIME, UPDATE_TIME, LOCK_VERSION, DEL_FLAG) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                "exp-1", "资产导出", "EXPORT_ASSET", "alice", "Alice", "XLSX",
                "{}", "d41d8cd98f00b204e9800998ecf8427e", "PENDING", "/tmp/a.xlsx",
                "a.xlsx", "12KB", 100L, now, now, 0, 0);
        exec("INSERT INTO export_task (TASK_ID, FUNCTION_NAME, FUNCTION_CODE, USER_ID, USER_NAME, FILE_TYPE, "
                        + "BUSINESS_PARAMS, PARAM_MD5, STATUS, REUSLT_FILE, FILE_NAME, FILE_SIZE, TOTAL_ROWS, "
                        + "CREATED_TIME, UPDATE_TIME, LOCK_VERSION, DEL_FLAG) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                "exp-2", "风险导出", "EXPORT_RISK", "alice", "Alice", "CSV",
                "{}", "d41d8cd98f00b204e9800998ecf8427e", "SUCCESS", "/tmp/b.csv",
                "b.csv", "1KB", 10L, Timestamp.valueOf(now.toLocalDateTime().minusMinutes(5)),
                now, 0, 0);
        exec("INSERT INTO export_task (TASK_ID, FUNCTION_NAME, FUNCTION_CODE, USER_ID, USER_NAME, FILE_TYPE, "
                        + "BUSINESS_PARAMS, PARAM_MD5, STATUS, REUSLT_FILE, FILE_NAME, FILE_SIZE, TOTAL_ROWS, "
                        + "CREATED_TIME, UPDATE_TIME, LOCK_VERSION, DEL_FLAG) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                "exp-b", "他人导出", "EXPORT_OTHER", "bob", "Bob", "CSV",
                "{}", "d41d8cd98f00b204e9800998ecf8427e", "PENDING", "/tmp/bob.csv",
                "bob.csv", "1KB", 1L, now, now, 0, 0);

        exec("INSERT INTO user_download_task (REQUEST_ID, USER_ID, FILE_NAME, FILE_DATA_SIZE, TOTAL_DATA_SIZE, "
                        + "CURRENT_PROGRESS, STATUS, CREATE_USER, CREATE_DEPT, CREATE_TIME, UPDATE_USER, UPDATE_TIME) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                "dl-1", "alice", "download.dat", 50, 100L, new BigDecimal("50.0000"), "running",
                "alice", null, now, "alice", now);
        exec("INSERT INTO user_download_task (REQUEST_ID, USER_ID, FILE_NAME, FILE_DATA_SIZE, TOTAL_DATA_SIZE, "
                        + "CURRENT_PROGRESS, STATUS, CREATE_USER, CREATE_DEPT, CREATE_TIME, UPDATE_USER, UPDATE_TIME) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                "dl-b", "bob", "bob.dat", 10, 10L, new BigDecimal("100.0000"), "done",
                "bob", null, now, "bob", now);

        exec("INSERT INTO jxd_datamodel_datasource (SEQ_NO, DATA_SOURCE_NAME, DB_TYPE, DB_URL, DATA_BASE, "
                        + "DB_USER, DB_PASS_CODE, MAXCONNE, MAXSHARE, MINCACHE) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                "dsd1", "主数据源", "MYSQL", "jdbc:mysql://127.0.0.1:3306/demo", "demo",
                "demo_user", "SuperSecretPass!", 8, 2, 1);

        exec("INSERT INTO jxd_datamodel_single (MODEL_CODE, CLASS_INFO_ID, MODEL_NAME, MODEL_DESC, MODEL_TYPE, "
                        + "READ_DB_TYPE, WRITE_DB_TYPE, IS_APPEND) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                "mdl_single", "cls1", "单元模型", "测试单元模型", "SQL", "MYSQL", "MYSQL", 0);
        exec("INSERT INTO jxd_datamodel_readinfo (READINFO_ID, MODEL_CODE, DATASOURCE_ID, DBTYPE, `SQL`) "
                        + "VALUES (?, ?, ?, ?, ?)",
                "ri1", "mdl_single", "dsd1", "MYSQL", "SELECT 1");
        exec("INSERT INTO jxd_datamodel_field (FIELD_KEY, FIELD_ALIAS, FIELD_LABEL, FIELD_TYPE, FIELD_DESC, "
                        + "FIELD_HIDE, BACK_FUNC, model_code) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                "f1", "f1", "字段一", "STRING", "测试字段", false, null, "mdl_single");
        exec("INSERT INTO jxd_singlemodel_params (PARAM, PARAM_DESC, PARAM_TYPE, CRITERIA_LEFT, CALC_METHOD, "
                        + "DEFAULT_VALUE, must_not_empty, model_code) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                "P1", "参数一", "STRING", "=", "EQ", "A", true, "mdl_single");

        exec("INSERT INTO jxd_datamodel_dubbo (MODEL_CODE, CLASS_INFO_ID, MODEL_NAME, MODEL_DESC, IND_LEVEL) "
                        + "VALUES (?, ?, ?, ?, ?)",
                "mdl_composite", "cls2", "复合模型", "测试复合模型", "DAY");
        exec("INSERT INTO jxd_dmdubbo_field (SEQ_NO, MODEL_CODE, SINGLE_MODEL_CODE, FIELD_KEY, FIELD_ALIAS, "
                        + "FIELD_LABEL, FIELD_TYPE, FIELD_DESC, field_hide) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                "1", "mdl_composite", "mdl_single", "f1", "f1", "字段一", "STRING", "测试字段", false);
        exec("INSERT INTO jxd_dubmodel_params (SEQ_NO, MODEL_CODE, PARAM_NAME, PARAM_TYPE, PARAM_DESC, "
                        + "CALC_METHOD, FIELD_NAME) VALUES (?, ?, ?, ?, ?, ?, ?)",
                "1", "mdl_composite", "P1", "STRING", "参数一", "EQ", "f1");
        exec("INSERT INTO cjc_class_index_map (CLASS_INFO_ID, INDEX_TEXT) VALUES (?, ?)", "cls2", "[]");

        exec("INSERT INTO adpt_interfacelog (CURSTATUS, STARTTIME, ENDTIME, ERRORMSG, SUCCESSNUM, FAILEDNUM, "
                        + "SOURCEID, INSTANCE_ID, resultFlag) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                new BigDecimal("1"), now, now, null, new BigDecimal("5"), new BigDecimal("0"),
                new BigDecimal("1"), "inst-1", true);
        exec("INSERT INTO jx_acl_task (task_id, queue_name, task_type, state, progress_percent, "
                        + "biz_date, retry_count, max_retry, lock_version, created_at, updated_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                "task-1", "default", "ETL", "SUCCEEDED", 100, "2026-12-28", 0, 0, 0, now, now);
    }

    private static void initializeDatabase() {
        try (Connection conn = DriverManager.getConnection(JDBC_URL, "sa", "");
             Statement st = conn.createStatement()) {
            for (String ddl : ddl()) {
                st.execute(ddl);
            }
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize platform test database", ex);
        }
    }

    private static List<String> ddl() {
        return List.of(
                "CREATE TABLE sys_organ (ORGID VARCHAR(64) PRIMARY KEY, SUPTOTORG VARCHAR(64), "
                        + "ORGNAME VARCHAR(256), EFFECTFLAG VARCHAR(2))",
                "CREATE TABLE tm_sttc_datadict (CLSNO VARCHAR(64), ITEMCODE VARCHAR(64), ORDERNO INT, "
                        + "CNNAME VARCHAR(256), TM_FLAG VARCHAR(2), EFFECTFLAG VARCHAR(2), "
                        + "DEFAULTVALUE VARCHAR(64), PRIMARY KEY (CLSNO, ITEMCODE))",
                "CREATE TABLE sys_datadict_list (DICT_CODE VARCHAR(50), ITEM_CODE VARCHAR(50), "
                        + "ITEM_VALUE VARCHAR(200), ORDER_NO INT, DEFAULT_VALUE VARCHAR(50), "
                        + "PRIMARY KEY (DICT_CODE, ITEM_CODE))",
                "CREATE TABLE jxu_datadict_list (DICT_ID VARCHAR(50) PRIMARY KEY, DICT_CODE VARCHAR(50), "
                        + "ITEM_CODE VARCHAR(50), ITEM_VALUE VARCHAR(200), ORDER_NO INT, "
                        + "DEFAULT_VALUE VARCHAR(100))",
                "CREATE TABLE sys_date (CUR_DATE TIMESTAMP NOT NULL, SYSTEM_CODE VARCHAR(50) NOT NULL, "
                        + "CREATE_USER VARCHAR(20) NOT NULL, CREATE_DEPT VARCHAR(32), "
                        + "CREATE_TIME TIMESTAMP NOT NULL, UPDATE_USER VARCHAR(20) NOT NULL, "
                        + "UPDATE_TIME TIMESTAMP NOT NULL, PRIMARY KEY (CUR_DATE, SYSTEM_CODE))",
                "CREATE TABLE jxu_sys_date (APP_CODE VARCHAR(32) PRIMARY KEY, APP_DATE TIMESTAMP, "
                        + "CREATE_USER VARCHAR(20), CREATE_TIME TIMESTAMP, UPDATE_USER VARCHAR(20), "
                        + "UPDATE_TIME TIMESTAMP)",
                "CREATE TABLE sys_table_sort (user_id VARCHAR(64) NOT NULL, table_id VARCHAR(256) NOT NULL, "
                        + "columns TEXT, PRIMARY KEY (user_id, table_id))",
                "CREATE TABLE li_user_search_condition (ID BIGINT AUTO_INCREMENT PRIMARY KEY, "
                        + "FORM_ID VARCHAR(100) NOT NULL, USER_NAME VARCHAR(32) NOT NULL, `JSON` TEXT, "
                        + "CREATE_USER VARCHAR(20) NOT NULL, CREATE_DEPT VARCHAR(32), "
                        + "CREATE_TIME TIMESTAMP NOT NULL, UPDATE_USER VARCHAR(20) NOT NULL, "
                        + "UPDATE_TIME TIMESTAMP NOT NULL, UNIQUE (FORM_ID))",
                "CREATE TABLE export_task (TASK_ID VARCHAR(64) PRIMARY KEY, FUNCTION_NAME VARCHAR(128), "
                        + "FUNCTION_CODE VARCHAR(64), USER_ID VARCHAR(64), USER_NAME VARCHAR(128), "
                        + "FILE_TYPE VARCHAR(16), BUSINESS_PARAMS CLOB, VIEW_PARAMS VARCHAR(2000), "
                        + "PARAM_MD5 CHAR(32), STATUS VARCHAR(20), RETRY_COUNT INT DEFAULT 0, "
                        + "WORKER_NODE VARCHAR(256), REUSLT_FILE VARCHAR(1024), FILE_NAME VARCHAR(512), "
                        + "FILE_BYTE_SIZE BIGINT, FILE_SIZE VARCHAR(64), TOTAL_ROWS BIGINT, "
                        + "EXPORT_DURATION_MS BIGINT, DOWNLOAD_TIME TIMESTAMP, ERROR_CODE VARCHAR(64), "
                        + "ERROR_MESSAGE VARCHAR(2000), CREATED_TIME TIMESTAMP, UPDATE_TIME TIMESTAMP, "
                        + "LOCK_VERSION INT DEFAULT 0, DEL_FLAG TINYINT DEFAULT 0, DELETE_TIME TIMESTAMP)",
                "CREATE TABLE user_download_task (REQUEST_ID VARCHAR(64) PRIMARY KEY, USER_ID VARCHAR(32), "
                        + "FILE_NAME VARCHAR(64), FILE_DATA_SIZE INT, TOTAL_DATA_SIZE BIGINT, "
                        + "CURRENT_PROGRESS DECIMAL(30,4) DEFAULT 0, STATUS VARCHAR(32), "
                        + "CREATE_USER VARCHAR(20), CREATE_DEPT VARCHAR(32), CREATE_TIME TIMESTAMP, "
                        + "UPDATE_USER VARCHAR(20), UPDATE_TIME TIMESTAMP)",
                "CREATE TABLE jxd_datamodel_datasource (SEQ_NO VARCHAR(64) PRIMARY KEY, "
                        + "DATA_SOURCE_NAME VARCHAR(128), DB_TYPE VARCHAR(32), DB_URL VARCHAR(1024), "
                        + "DATA_BASE VARCHAR(128), DB_USER VARCHAR(64), DB_PASS_CODE VARCHAR(256), "
                        + "MAXCONNE INT, MAXSHARE INT, MINCACHE INT)",
                "CREATE TABLE jxd_datamodel_single (MODEL_CODE VARCHAR(64) PRIMARY KEY, "
                        + "CLASS_INFO_ID VARCHAR(64), MODEL_NAME VARCHAR(200), MODEL_DESC VARCHAR(500), "
                        + "MODEL_TYPE VARCHAR(32), READ_DB_TYPE VARCHAR(32), WRITE_DB_TYPE VARCHAR(32), "
                        + "IS_APPEND INT DEFAULT 0)",
                "CREATE TABLE jxd_datamodel_dubbo (MODEL_CODE VARCHAR(64) PRIMARY KEY, "
                        + "CLASS_INFO_ID VARCHAR(64), MODEL_NAME VARCHAR(200), MODEL_DESC VARCHAR(500), "
                        + "IND_LEVEL VARCHAR(32))",
                "CREATE TABLE jxd_datamodel_readinfo (READINFO_ID VARCHAR(64) PRIMARY KEY, "
                        + "MODEL_CODE VARCHAR(64), DATASOURCE_ID VARCHAR(64), DBTYPE VARCHAR(32), `SQL` CLOB)",
                "CREATE TABLE jxd_datamodel_field (FIELD_KEY VARCHAR(128), FIELD_ALIAS VARCHAR(128), "
                        + "FIELD_LABEL VARCHAR(128), FIELD_TYPE VARCHAR(32), FIELD_DESC VARCHAR(256), "
                        + "FIELD_HIDE BOOLEAN, BACK_FUNC VARCHAR(64), model_code VARCHAR(64))",
                "CREATE TABLE jxd_singlemodel_params (PARAM VARCHAR(128), PARAM_DESC VARCHAR(256), "
                        + "PARAM_TYPE VARCHAR(32), CRITERIA_LEFT VARCHAR(64), CALC_METHOD VARCHAR(64), "
                        + "DEFAULT_VALUE VARCHAR(128), must_not_empty BOOLEAN, model_code VARCHAR(64))",
                "CREATE TABLE jxd_dubmodel_params (SEQ_NO VARCHAR(32) PRIMARY KEY, MODEL_CODE VARCHAR(32), "
                        + "PARAM_NAME VARCHAR(128), PARAM_TYPE VARCHAR(32), PARAM_DESC VARCHAR(256), "
                        + "CALC_METHOD VARCHAR(32), FIELD_NAME VARCHAR(128))",
                "CREATE TABLE jxd_dmdubbo_field (SEQ_NO VARCHAR(32) PRIMARY KEY, MODEL_CODE VARCHAR(32), "
                        + "SINGLE_MODEL_CODE VARCHAR(32), FIELD_KEY VARCHAR(128), FIELD_ALIAS VARCHAR(128), "
                        + "FIELD_LABEL VARCHAR(128), FIELD_TYPE VARCHAR(32), FIELD_DESC VARCHAR(256), "
                        + "field_hide BOOLEAN)",
                "CREATE TABLE cjc_class_index_map (CLASS_INFO_ID VARCHAR(64), INDEX_TEXT CLOB)",
                "CREATE TABLE adpt_interfacelog (ID INT AUTO_INCREMENT PRIMARY KEY, CURSTATUS DECIMAL(10,0), "
                        + "DELRECORDS DECIMAL(10,0), ENDTIME TIMESTAMP, ERRORMSG CLOB, EXEUSER DECIMAL(10,0), "
                        + "FAILEDNUM DECIMAL(10,0), SOURCEID DECIMAL(10,0), STARTTIME TIMESTAMP, "
                        + "SUCCESSNUM DECIMAL(10,0), OUTPARAMS CLOB, RECORDINFO CLOB, INSTANCE_ID VARCHAR(50), "
                        + "resultFlag TINYINT DEFAULT 0)",
                "CREATE TABLE jx_acl_task (task_id VARCHAR(64) PRIMARY KEY, instance_id VARCHAR(64), "
                        + "parent_instance_id VARCHAR(64), queue_name VARCHAR(64) NOT NULL, task_type VARCHAR(64), "
                        + "state VARCHAR(32) NOT NULL, progress_percent INT DEFAULT 0, idempotency_key VARCHAR(128), "
                        + "biz_date VARCHAR(16), payload_json CLOB, result_ref_json CLOB, error_code VARCHAR(32), "
                        + "error_message VARCHAR(1000), retry_count INT DEFAULT 0, max_retry INT DEFAULT 0, "
                        + "lock_version BIGINT DEFAULT 0, lease_expire_at TIMESTAMP, created_at TIMESTAMP, "
                        + "updated_at TIMESTAMP)",
                "CREATE TABLE jx_acl_cache_invalidation_log (id BIGINT AUTO_INCREMENT PRIMARY KEY, "
                        + "event_id VARCHAR(128), event_type VARCHAR(64), namespace VARCHAR(128), "
                        + "invalidation_level VARCHAR(16), affected_tables CLOB, affected_dates CLOB, "
                        + "model_refs CLOB, tags CLOB, evicted_count BIGINT DEFAULT 0, forced_epoch BIGINT, "
                        + "reason VARCHAR(512), created_at TIMESTAMP)");
    }

    private static void exec(String sql, Object... params) throws Exception {
        try (Connection conn = DriverManager.getConnection(JDBC_URL, "sa", "");
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            ps.executeUpdate();
        }
    }

    private static LocalDate queryDate(String sql) throws Exception {
        try (Connection conn = DriverManager.getConnection(JDBC_URL, "sa", "");
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            assertThat(rs.next()).isTrue();
            Timestamp timestamp = rs.getTimestamp(1);
            return timestamp.toLocalDateTime().toLocalDate();
        }
    }

    private static long queryCount(String sql) throws Exception {
        try (Connection conn = DriverManager.getConnection(JDBC_URL, "sa", "");
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            assertThat(rs.next()).isTrue();
            return rs.getLong(1);
        }
    }

    private static String queryString(String sql) throws Exception {
        try (Connection conn = DriverManager.getConnection(JDBC_URL, "sa", "");
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            assertThat(rs.next()).isTrue();
            return rs.getString(1);
        }
    }
}
