package com.jxrisk.app.features.fivelevel;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxdatamid.plugin.dialect.clickhouse.ClickHouseCollapseWriter;
import com.jxdatamid.spi.dialect.DataSourceDialectSpi;
import com.jxrisk.app.platform.auth.JwtTokenProvider;
import com.jxrisk.ext.api.DomainEvent;
import com.jxrisk.ext.api.ExternalRiskPushExt;
import com.jxrisk.ext.api.masterdata.MasterDataAssetCommand;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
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
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({FiveLevelSliceTest.ClickHouseTestConfig.class, FiveLevelSliceTest.ExternalPushTestConfig.class})
class FiveLevelSliceTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String RANDOM = UUID.randomUUID().toString().replace("-", "");
    private static final String JDBC_URL = "jdbc:h2:mem:fivelevel_" + RANDOM + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final String CK_JDBC_URL = "jdbc:h2:mem:fivelevel_ck_" + RANDOM + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final String API_SECRET = "fivelevel-inbound-test-secret";
    private static final String API_KEY = "risk-client";
    private static final List<String> PERMISSIONS = List.of("md:asset:view", "md:asset:write");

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
    private ClickHouseTestConfig.CapturingCollapseWriter collapseWriter;

    @Autowired
    private ExternalPushTestConfig.ExternalPushRecorder pushRecorder;

    @Autowired
    private FiveLevelDeleteGuard deleteGuard;

    @MockitoBean
    private MasterDataAssetCommand masterDataAssetCommand;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3)).build();

    private String token;

    @BeforeEach
    void setUp() throws Exception {
        token = jwtTokenProvider.generateAccessToken("alice", "ORG-ROOT", "N", PERMISSIONS);
        collapseWriter.clear();
        pushRecorder.clear();
        clearInvocations(masterDataAssetCommand);
        for (String table : List.of("tm_sttc_datadict")) {
            execMySql("DELETE FROM " + table);
        }
        for (String table : List.of("tag_five_classify", "tag_five_classify_his",
                "tag_five_classify_his_temp", "tag_five_risk_log")) {
            execCk("DELETE FROM " + table);
        }
        seedClassify("SEC_F1", "FUND_A", "ACCT_1", "DEPT_1", "2", "20261228");
        seedClassify("SEC_F2", "FUND_B", "ACCT_2", "DEPT_2", "2", "20261228");
    }

    @Test
    void t3b_3_01_confirmAndBatchWriteClassifySnapshotsCallCommandAndTriggerPush() throws Exception {
        Map<String, Object> confirm = new LinkedHashMap<>();
        confirm.put("fundSource", "FUND_A");
        confirm.put("acctType", "ACCT_1");
        confirm.put("assetManDept", "DEPT_1");
        confirm.put("periodReviewRes", "3");
        confirm.put("batchDate", "20261229");
        HttpResponse<String> confirmed = postJson(
                "/api/v1/fivelevel/classifications/SEC_F1/confirm", confirm, token);
        assertThat(confirmed.statusCode()).as(confirmed.body()).isEqualTo(200);
        JsonNode confirmedData = MAPPER.readTree(confirmed.body()).get("data");
        assertThat(confirmedData.get("secId").asText()).isEqualTo("SEC_F1");
        assertThat(confirmedData.get("fundSource").asText()).isEqualTo("FUND_A");
        assertThat(confirmedData.get("periodReviewRes").asText()).isEqualTo("3");
        assertThat(confirmedData.get("batchDate").asText()).isEqualTo("20261229");

        DataSourceDialectSpi.BatchWritePlan classifyPlan =
                collapseWriter.latest("tag_five_classify").orElseThrow();
        assertThat(classifyPlan.operation()).isEqualTo(DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPDATE);
        assertThat(classifyPlan.keyColumns()).contains("SEC_ID", "FUND_SORCE", "ACCT_TYPE", "ASSET_MAN_DEPT");
        assertThat(classifyPlan.columns()).contains("FUND_SORCE", "PERIOD_REVIEW_RES", "BATCH_DATE");
        assertThat(classifyPlan.columns()).doesNotContain("_SIGN");
        Map<String, Object> classifyRow = classifyPlan.rows().get(0);
        assertThat(classifyRow.get("FUND_SORCE")).isEqualTo("FUND_A");
        assertThat(classifyRow.get("PERIOD_REVIEW_RES")).isEqualTo("3");
        assertThat(classifyRow.get("BATCH_DATE")).isEqualTo("20261229");

        DataSourceDialectSpi.BatchWritePlan hisPlan =
                collapseWriter.latest("tag_five_classify_his").orElseThrow();
        assertThat(hisPlan.operation()).isEqualTo(DataSourceDialectSpi.BatchWritePlan.WriteOperation.INSERT);
        Map<String, Object> hisRow = hisPlan.rows().get(0);
        assertThat(hisRow.get("SEC_ID")).isEqualTo("SEC_F1");
        assertThat(hisRow.get("FUND_SORCE")).isEqualTo("FUND_A");
        assertThat(hisRow.get("PERIOD_REVIEW_RES")).isEqualTo("3");
        assertThat(hisRow.get("BATCH_DATE")).isEqualTo("20261229");
        assertThat(hisRow.get("BATCH_DATE")).isNotNull();
        assertThat(hisRow.get("CLASS_NEWEAST")).isNotNull();
        assertThat(hisRow.get("CREATE_USER")).isEqualTo("alice");
        assertThat(hisRow.get("INPUT_TYPE")).isEqualTo("MANUAL");

        DataSourceDialectSpi.BatchWritePlan tempPlan =
                collapseWriter.latest("tag_five_classify_his_temp").orElseThrow();
        assertThat(tempPlan.operation()).isEqualTo(DataSourceDialectSpi.BatchWritePlan.WriteOperation.INSERT);
        assertThat(tempPlan.rows().get(0).get("BATCH_DATE")).isEqualTo("20261229");
        assertThat(collapseWriter.plansFor("dwd_ast_info")).isEmpty();

        verify(masterDataAssetCommand).updateFiveLevelAttributes(argThat(attrs ->
                "SEC_F1".equals(attrs.secId())
                        && "3".equals(attrs.periodReviewRes())
                        && "alice".equals(attrs.operator())));
        assertThat(pushRecorder.events).hasSize(1);
        DomainEvent pushed = pushRecorder.events.get(0);
        assertThat(pushed.eventType()).isEqualTo(DomainEvent.EVENT_FIVELEVEL_CHANGED);
        assertThat(String.valueOf(pushed.payload().get("batchDate"))).isEqualTo("20261229");
        assertThat(((List<?>) pushed.payload().get("secIds")).stream().map(String::valueOf).toList())
                .contains("SEC_F1");

        List<Path> scanned = List.of(
                Path.of("src/main/java/com/jxrisk/app/features/fivelevel/FiveLevelRepository.java"),
                Path.of("src/main/java/com/jxrisk/app/features/fivelevel/FiveLevelService.java"));
        for (Path path : scanned) {
            String source = Files.readString(path, StandardCharsets.UTF_8);
            assertThat(source).doesNotContain("dwd_ast_info");
            assertThat(source).doesNotContain("ptl_fiveclass_dict");
        }

        collapseWriter.clear();
        pushRecorder.clear();
        clearInvocations(masterDataAssetCommand);
        Map<String, Object> item1 = new LinkedHashMap<>();
        item1.put("secId", "SEC_F1");
        item1.put("fundSource", "FUND_A");
        item1.put("acctType", "ACCT_1");
        item1.put("assetManDept", "DEPT_1");
        item1.put("periodReviewRes", "4");
        Map<String, Object> item2 = new LinkedHashMap<>();
        item2.put("secId", "SEC_F2");
        item2.put("fundSource", "FUND_B");
        item2.put("acctType", "ACCT_2");
        item2.put("assetManDept", "DEPT_2");
        item2.put("periodReviewRes", "1");
        Map<String, Object> batch = new LinkedHashMap<>();
        batch.put("batchDate", "20261230");
        batch.put("items", List.of(item1, item2));
        HttpResponse<String> batchResp = postJson(
                "/api/v1/fivelevel/classifications/batch-confirm", batch, token);
        assertThat(batchResp.statusCode()).as(batchResp.body()).isEqualTo(200);
        JsonNode batchData = MAPPER.readTree(batchResp.body()).get("data");
        assertThat(batchData.get("confirmedCount").asInt()).isEqualTo(2);
        assertThat(batchData.get("batchDate").asText()).isEqualTo("20261230");
        List<DataSourceDialectSpi.BatchWritePlan> hisPlans = collapseWriter.plansFor("tag_five_classify_his");
        assertThat(hisPlans).hasSize(2);
        assertThat(hisPlans).allMatch(plan -> "20261230".equals(plan.rows().get(0).get("BATCH_DATE")));
        verify(masterDataAssetCommand, times(2)).updateFiveLevelAttributes(
                org.mockito.ArgumentMatchers.any());
        assertThat(pushRecorder.events).hasSize(1);
        assertThat(pushRecorder.events.get(0).payload().get("batchDate")).isEqualTo("20261230");
        assertThat(((List<?>) pushRecorder.events.get(0).payload().get("secIds")).stream()
                .map(String::valueOf).toList())
                .containsExactly("SEC_F1", "SEC_F2");

        HttpResponse<String> classifications = get("/api/v1/fivelevel/classifications?fundSource=FUND_A", token);
        assertThat(classifications.statusCode()).as(classifications.body()).isEqualTo(200);
        JsonNode classificationData = MAPPER.readTree(classifications.body()).get("data");
        assertThat(classificationData.get("total").asLong()).isEqualTo(1L);
        assertThat(classificationData.get("items").get(0).get("fundSource").asText()).isEqualTo("FUND_A");
        assertThat(classificationData.get("items").get(0).get("acctType").asText()).isEqualTo("ACCT_1");

        execCk("INSERT INTO tag_five_classify_his (SEC_ID, FUND_SORCE, ACCT_TYPE, ASSET_MAN_DEPT, "
                + "PERIOD_REVIEW_RES, BATCH_DATE, CLASS_NEWEAST, _sign) VALUES "
                + "('SEC_F1', 'FUND_A', 'ACCT_1', 'DEPT_1', '3', '20261229', '1', 1)");
        HttpResponse<String> history = get(
                "/api/v1/fivelevel/classifications/history?batchDate=20261229", token);
        assertThat(history.statusCode()).as(history.body()).isEqualTo(200);
        JsonNode historyData = MAPPER.readTree(history.body()).get("data");
        assertThat(historyData.size()).isEqualTo(1);
        assertThat(historyData.get(0).get("batchDate").asText()).isEqualTo("20261229");
        assertThat(historyData.get(0).get("fundSource").asText()).isEqualTo("FUND_A");

        collapseWriter.clear();
        Map<String, Object> log = new LinkedHashMap<>();
        log.put("secId", "SEC_F1");
        log.put("commentMsg", "风险点评");
        log.put("warnLevel", "HIGH");
        HttpResponse<String> logCreated = postJson("/api/v1/fivelevel/logs", log, token);
        assertThat(logCreated.statusCode()).as(logCreated.body()).isEqualTo(200);
        DataSourceDialectSpi.BatchWritePlan logPlan =
                collapseWriter.latest("tag_five_risk_log").orElseThrow();
        assertThat(logPlan.operation()).isEqualTo(DataSourceDialectSpi.BatchWritePlan.WriteOperation.INSERT);
        assertThat(logPlan.rows().get(0).get("SEC_ID")).isEqualTo("SEC_F1");
        assertThat(logPlan.rows().get(0).get("COMMENT_TIME")).isNotNull();
        assertThat(logPlan.rows().get(0).get("COMMENT_MSG")).isEqualTo("风险点评");

        execCk("INSERT INTO tag_five_risk_log (SEC_ID, COMMENT_MSG, COMMENT_TIME, WARN_LEVEL, _sign) "
                + "VALUES ('SEC_F1', '已有点评', '2026-12-29 10:00:00', 'HIGH', 1)");
        HttpResponse<String> logs = get("/api/v1/fivelevel/logs?secId=SEC_F1&warnLevel=HIGH", token);
        assertThat(logs.statusCode()).as(logs.body()).isEqualTo(200);
        JsonNode logsData = MAPPER.readTree(logs.body()).get("data");
        assertThat(logsData.size()).isEqualTo(1);
        assertThat(logsData.get(0).get("warnLevel").asText()).isEqualTo("HIGH");

        execMySql("INSERT INTO tm_sttc_datadict (ITEMCODE, CNNAME, ORDERNO, DEFAULTVALUE, CLSNO, TM_FLAG, EFFECTFLAG) "
                + "VALUES ('1', '正常', 1, '1', 'ASSET_RISK_CLASS', 'E', 'E')");
        HttpResponse<String> dict = get("/api/v1/fivelevel/dicts?source=upms&code=ASSET_RISK_CLASS", token);
        assertThat(dict.statusCode()).as(dict.body()).isEqualTo(200);
        JsonNode dictData = MAPPER.readTree(dict.body()).get("data");
        assertThat(dictData.size()).isEqualTo(1);
        assertThat(dictData.get(0).get("code").asText()).isEqualTo("1");
        assertThat(dictData.get(0).get("label").asText()).isEqualTo("正常");

        Map<String, Object> exportBody = new LinkedHashMap<>();
        exportBody.put("secId", "SEC_F1");
        HttpResponse<String> exported = postJson("/api/v1/fivelevel/exports", exportBody, token);
        assertThat(exported.statusCode()).as(exported.body()).isEqualTo(200);
        JsonNode exportData = MAPPER.readTree(exported.body()).get("data");
        assertThat(exportData.get("taskId").asText()).startsWith("flf-");
        assertThat(exportData.get("state").asText()).isEqualTo("QUEUED");
        assertThat(exportData.get("totalRows").asInt()).isGreaterThanOrEqualTo(1);

        assertThat(deleteGuard.beforeDelete(new com.jxrisk.ext.api.EntityDeleteGuardExt.DeleteContext(
                "ASSET", "SEC_F1", "alice", "default")).allowed()).isFalse();
        assertThat(deleteGuard.beforeDelete(new com.jxrisk.ext.api.EntityDeleteGuardExt.DeleteContext(
                "ASSET", "SEC_UNKNOWN", "alice", "default")).allowed()).isTrue();
    }

    @Test
    void t3b_3_02_riskInboundRequiresValidHmacSignatureAndReplayWindow() throws Exception {
        HttpResponse<String> unsigned = getWithHeaders("/interf/risk/ping", Map.of(), null);
        assertThat(unsigned.statusCode()).isEqualTo(401);
        assertThat(MAPPER.readTree(unsigned.body()).get("code").asText()).isEqualTo("70001");

        String expiredTs = String.valueOf(Instant.now().minusSeconds(600).getEpochSecond());
        String expiredBody = "{\"ping\":\"expired\"}";
        Map<String, String> expiredHeaders = new LinkedHashMap<>();
        expiredHeaders.put("X-Api-Key", API_KEY);
        expiredHeaders.put("X-Timestamp", expiredTs);
        expiredHeaders.put("X-Signature", hmac(API_SECRET, expiredTs + "." + expiredBody));
        HttpResponse<String> expired = postRaw("/interf/risk/ping", expiredBody, expiredHeaders);
        assertThat(expired.statusCode()).isEqualTo(401);
        assertThat(MAPPER.readTree(expired.body()).get("code").asText()).isEqualTo("70001");

        String ts = String.valueOf(Instant.now().getEpochSecond());
        String rawBody = "{\"ping\":\"ok\"}";
        Map<String, String> validHeaders = new LinkedHashMap<>();
        validHeaders.put("X-Api-Key", API_KEY);
        validHeaders.put("X-Timestamp", ts);
        validHeaders.put("X-Signature", hmac(API_SECRET, ts + "." + rawBody));
        HttpResponse<String> valid = postRaw("/interf/risk/ping", rawBody, validHeaders);
        assertThat(valid.statusCode()).as(valid.body()).isEqualTo(200);
        JsonNode validData = MAPPER.readTree(valid.body()).get("data");
        assertThat(validData.get("received").asBoolean()).isTrue();

        Map<String, String> badSignature = new LinkedHashMap<>(validHeaders);
        badSignature.put("X-Signature", "sha256=deadbeef");
        HttpResponse<String> tampered = postRaw("/interf/risk/ping", rawBody, badSignature);
        assertThat(tampered.statusCode()).isEqualTo(401);
        assertThat(MAPPER.readTree(tampered.body()).get("code").asText()).isEqualTo("70001");
    }

    @Nested
    @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
            properties = "features.fivelevel.enabled=false")
    @Import({FiveLevelSliceTest.ClickHouseTestConfig.class, FiveLevelSliceTest.ExternalPushTestConfig.class})
    class FiveLevelDisabledContextTest {

        @DynamicPropertySource
        static void registerDisabledProperties(DynamicPropertyRegistry registry) {
            applyBaseProperties(registry);
            registry.add("features.fivelevel.enabled", () -> "false");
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
        void t3b_3_03_disabledContextDoesNotRegisterFiveLevelBeansRoutesGuardOrWidget() throws Exception {
            assertThat(applicationContext.getBeansOfType(FiveLevelModuleConfiguration.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(FiveLevelService.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(FiveLevelRepository.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(FiveLevelDeleteGuard.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(FiveLevelDashboardWidget.class)).isEmpty();
            assertThat(applicationContext.getBeanNamesForType(FiveLevelController.class)).isEmpty();

            List<String> patterns = handlerMapping.getHandlerMethods().keySet().stream()
                    .flatMap(info -> info.getPatternValues().stream())
                    .toList();
            assertThat(patterns).noneMatch(pattern -> pattern.startsWith("/api/v1/fivelevel"));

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
            boolean hasFiveLevel = false;
            for (JsonNode module : modules) {
                if ("fivelevel".equals(module.get("moduleId").asText())) {
                    hasFiveLevel = true;
                }
            }
            assertThat(hasFiveLevel).isFalse();
        }
    }

    // ------------------------------------------------------------------ helpers

    private static void seedClassify(String secId, String fundSource, String acctType,
                                     String assetManDept, String reviewRes, String batchDate) throws Exception {
        execCk("INSERT INTO tag_five_classify (SEC_ID, SEC_ABBR, FUND_SORCE, ACCT_TYPE, ASSET_MAN_DEPT, "
                + "PERIOD_REVIEW_RES, PERIOD_SCORE_RES, BATCH_DATE, TYPE_STATUS, PORT_ID, _sign) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, '待确认', 'P1', 1)",
                secId, secId + "简称", fundSource, acctType, assetManDept, reviewRes, reviewRes, batchDate);
    }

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
        registry.add("features.integration.risk-inbound.api-secret", () -> API_SECRET);
        registry.add("jxdatamid.plugin-dir", () -> "./target/fivelevel-test-empty-plugins");
    }

    private HttpResponse<String> postJson(String path, Object body, String bearer) throws Exception {
        String json = MAPPER.writeValueAsString(body == null ? Map.of() : body);
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Content-Type", "application/json");
        headers.put("Authorization", "Bearer " + bearer);
        return postRaw(path, json, headers);
    }

    private HttpResponse<String> get(String path, String bearer) throws Exception {
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Authorization", "Bearer " + bearer);
        return getWithHeaders(path, headers, null);
    }

    private HttpResponse<String> getWithHeaders(String path, Map<String, String> headers,
                                                String body) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(10))
                .GET();
        headers.forEach(builder::header);
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> postRaw(String path, String body, Map<String, String> headers) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(10))
                .POST(HttpRequest.BodyPublishers.ofString(body == null ? "" : body, StandardCharsets.UTF_8));
        headers.forEach(builder::header);
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private static String hmac(String secret, String message) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] bytes = mac.doFinal(message.getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            hex.append(Character.forDigit((b >> 4) & 0xF, 16));
            hex.append(Character.forDigit(b & 0xF, 16));
        }
        return hex.toString();
    }

    // ------------------------------------------------------------------ test configs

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
                List<DataSourceDialectSpi.BatchWritePlan> found = plansFor(table);
                return found.isEmpty()
                        ? java.util.Optional.empty()
                        : java.util.Optional.of(found.get(found.size() - 1));
            }

            List<DataSourceDialectSpi.BatchWritePlan> plansFor(String table) {
                List<DataSourceDialectSpi.BatchWritePlan> found = new ArrayList<>();
                for (DataSourceDialectSpi.BatchWritePlan plan : plans) {
                    if (table.equals(plan.targetTable())) {
                        found.add(plan);
                    }
                }
                return List.copyOf(found);
            }

            void clear() {
                plans.clear();
            }
        }
    }

    @TestConfiguration
    static class ExternalPushTestConfig {

        @Bean
        ExternalPushRecorder externalPushRecorder() {
            return new ExternalPushRecorder();
        }

        static class ExternalPushRecorder implements ExternalRiskPushExt {

            private final List<DomainEvent> events = new CopyOnWriteArrayList<>();

            @Override
            public String providerId() {
                return "test-risk-push";
            }

            @Override
            public void onRiskEvent(DomainEvent event) {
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
            for (String ddl : mysqlDdl()) {
                st.execute(ddl);
            }
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize five-level test database", ex);
        }
    }

    private static List<String> migrationStatements() throws Exception {
        String script;
        try (var in = FiveLevelSliceTest.class.getResourceAsStream(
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
                "CREATE TABLE tm_sttc_datadict (ITEMCODE VARCHAR(64), CNNAME VARCHAR(200), "
                        + "ORDERNO INT, DEFAULTVALUE VARCHAR(200), CLSNO VARCHAR(64), "
                        + "TM_FLAG VARCHAR(8), EFFECTFLAG VARCHAR(8))");
    }

    private static final String CLASSIFY_COLUMNS_DDL =
            "SEC_ID VARCHAR(64), SEC_ABBR VARCHAR(200), G06_TYPE1 VARCHAR(64), G06_TYPE2 VARCHAR(64), "
                    + "SEC_TYPE4 VARCHAR(64), APPLICABLE_ACC VARCHAR(64), BUS_VAL DECIMAL(30,4), "
                    + "BUS_BALANCE DECIMAL(30,4), PERIOD_SCORE_COMMENT VARCHAR(500), "
                    + "PERIOD_SCORE_USER VARCHAR(64), PERIOD_SCORE_RES VARCHAR(64), "
                    + "PERIOD_SCORE_RES_USER VARCHAR(64), PERIOD_REVIEW_RES VARCHAR(64), "
                    + "PORT_ID VARCHAR(64), INVEST_DEPT VARCHAR(64), FUND_SORCE VARCHAR(64), "
                    + "TYPE_QUARTER VARCHAR(32), TYPE_STATUS VARCHAR(64), BATCH_DATE VARCHAR(64), "
                    + "TYPE_DATE DATE, ACCT_NAME VARCHAR(200), ACCT_TYPE VARCHAR(64), "
                    + "SECFULL_NAME VARCHAR(200), CCY VARCHAR(16), ASSET_MAN_DEPT VARCHAR(64), "
                    + "PERIOD_SCORE_TIME TIMESTAMP, PERIOD_REVIEW_TIME TIMESTAMP, SEND_TIME TIMESTAMP, "
                    + "CREATE_TIME TIMESTAMP, UPDATE_TIME TIMESTAMP, _sign INT DEFAULT 1";

    private static void initializeClickHouseDatabase() {
        try (Connection conn = DriverManager.getConnection(CK_JDBC_URL, "sa", "");
             Statement st = conn.createStatement()) {
            st.execute("CREATE TABLE tag_five_classify (" + CLASSIFY_COLUMNS_DDL + ")");
            st.execute("CREATE TABLE tag_five_classify_his (" + CLASSIFY_COLUMNS_DDL + ", "
                    + "CLASS_NEWEAST VARCHAR(8), CREATE_USER VARCHAR(32), UPDATE_USER VARCHAR(32), "
                    + "INPUT_TYPE VARCHAR(32))");
            st.execute("CREATE TABLE tag_five_classify_his_temp (" + CLASSIFY_COLUMNS_DDL + ", "
                    + "CLASS_NEWEAST VARCHAR(8), CREATE_USER VARCHAR(32), UPDATE_USER VARCHAR(32), "
                    + "INPUT_TYPE VARCHAR(32))");
            st.execute("CREATE TABLE tag_five_risk_log (SEC_ID VARCHAR(64), OPINION_MSG VARCHAR(500), "
                    + "OPINION_TIME TIMESTAMP, COMMENT_MSG VARCHAR(500), COMMENT_TIME TIMESTAMP, "
                    + "WARN_LEVEL VARCHAR(32), CREATE_TIME TIMESTAMP, UPDATE_TIME TIMESTAMP, "
                    + "_sign INT DEFAULT 1)");
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize five-level ClickHouse test database", ex);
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
