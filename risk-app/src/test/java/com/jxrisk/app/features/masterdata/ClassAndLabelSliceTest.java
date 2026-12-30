package com.jxrisk.app.features.masterdata;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxdatamid.plugin.dialect.clickhouse.ClickHouseCollapseWriter;
import com.jxrisk.app.platform.auth.JwtTokenProvider;
import com.jxrisk.app.platform.cache.CacheInvalidationService;
import com.jxrisk.app.platform.cache.CaffeineResultCache;
import com.jxrisk.app.features.masterdata.classinfo.ClassInfoService;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;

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
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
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
@Import(ClassAndLabelSliceTest.ClickHouseTestConfig.class)
class ClassAndLabelSliceTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String JDBC_URL = "jdbc:h2:mem:md_class_label_"
            + UUID.randomUUID().toString().replace("-", "") + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final List<String> PERMISSIONS = List.of(
            "md:class:view", "md:class:write", "md:label:view", "md:label:write");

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
        registry.add("platform.clickhouse.enabled", () -> "false");
        registry.add("jxdatamid.plugin-dir", () -> "./target/md-class-label-empty-plugins");
    }

    @LocalServerPort
    private int port;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private CaffeineResultCache resultCache;

    @Autowired
    private CacheInvalidationService cacheInvalidationService;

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
        for (String table : List.of("cjc_class_info", "cjc_class_astrule", "cjc_class_astrule_logic",
                "cjc_class_astrule_sql", "cjc_class_info_map", "cjc_class_data_role",
                "cjc_class_data_user", "cjc_class_report_map", "sys_field_mapper",
                "cjc_label_info", "cjc_label_attr_cfg", "cjc_label_params",
                "cjc_label_params_ctrl", "cjc_label_sat_field", "jx_acl_cache_invalidation_log")) {
            exec("DELETE FROM " + table);
        }
    }

    @Test
    void t3a_2_01_classNodeCreateTreeQueryAndRuleUpdateWithMappedLogic() throws Exception {
        HttpResponse<String> warm = get("/api/v1/md/classes/tree");
        assertThat(warm.statusCode()).isEqualTo(200);
        assertThat(MAPPER.readTree(warm.body()).get("code").asText()).isEqualTo("0");
        String cacheKey = ClassInfoService.cacheKey(null);
        assertThat(resultCache.get(cacheKey)).isPresent();
        cacheInvalidationService.clearHistory();

        Map<String, Object> rootBody = new LinkedHashMap<>();
        rootBody.put("code", "CLASS_EQ");
        rootBody.put("parentCode", "0");
        rootBody.put("name", "权益类");
        rootBody.put("typeCode", 1);
        rootBody.put("orderNo", 1);
        HttpResponse<String> created = postJson("/api/v1/md/classes", rootBody);
        assertThat(created.statusCode()).isEqualTo(200);
        JsonNode createdData = MAPPER.readTree(created.body()).get("data");
        assertThat(createdData.get("code").asText()).isEqualTo("CLASS_EQ");
        assertThat(createdData.get("active").asBoolean()).isTrue();
        assertThat(queryInt("SELECT ACTIVE_FLAG FROM cjc_class_info WHERE CODE = 'CLASS_EQ'")).isEqualTo(1);

        assertThat(cacheInvalidationService.getHistory())
                .anyMatch(r -> "MASTERDATA_CLASS_CHANGED".equals(r.eventType())
                        && "L1".equals(r.level())
                        && r.evictedCount() >= 1L);
        assertThat(resultCache.get(cacheKey)).isEmpty();

        Map<String, Object> childBody = new LinkedHashMap<>();
        childBody.put("code", "CLASS_EQ_CHILD");
        childBody.put("parentCode", "CLASS_EQ");
        childBody.put("name", "银行优先股");
        childBody.put("typeCode", 1);
        childBody.put("orderNo", 1);
        HttpResponse<String> childCreated = postJson("/api/v1/md/classes", childBody);
        assertThat(childCreated.statusCode()).isEqualTo(200);
        assertThat(MAPPER.readTree(childCreated.body()).get("data").get("level").asInt()).isEqualTo(1);

        HttpResponse<String> tree = get("/api/v1/md/classes/tree?rootCode=CLASS_EQ");
        assertThat(tree.statusCode()).isEqualTo(200);
        JsonNode treeData = MAPPER.readTree(tree.body()).get("data");
        assertThat(treeData.size()).isEqualTo(1);
        assertThat(treeData.get(0).get("code").asText()).isEqualTo("CLASS_EQ");
        assertThat(treeData.get(0).get("children").size()).isEqualTo(1);
        assertThat(treeData.get(0).get("children").get(0).get("code").asText()).isEqualTo("CLASS_EQ_CHILD");

        Map<String, Object> rule = new LinkedHashMap<>();
        rule.put("ruleType", "01");
        rule.put("fieldCode", "CLASS_CODE");
        rule.put("mtdCode", "EQ");
        rule.put("mtdParams", "EQ");
        rule.put("ruleOrder", 0);
        rule.put("ruleTitle", "权益规则");
        Map<String, Object> rulesBody = new LinkedHashMap<>();
        rulesBody.put("rules", List.of(rule));
        rulesBody.put("ruleLogic", "CLASS_CODE = 'EQ'");
        rulesBody.put("ruleMapedLogic", "CLASS_CODE -> EQ");
        rulesBody.put("sqlText", "SELECT SEC_ID FROM dwd_ast_info WHERE CLASS_CODE = 'EQ'");
        rulesBody.put("typeNames", "权益");
        HttpResponse<String> savedRules = putJson("/api/v1/md/classes/CLASS_EQ_CHILD/rules", rulesBody);
        assertThat(savedRules.statusCode()).isEqualTo(200);
        JsonNode rulesData = MAPPER.readTree(savedRules.body()).get("data");
        assertThat(rulesData.get("rules").size()).isEqualTo(1);
        assertThat(rulesData.get("ruleLogic").asText()).isEqualTo("CLASS_CODE = 'EQ'");
        assertThat(rulesData.get("ruleMapedLogic").asText()).isEqualTo("CLASS_CODE -> EQ");
        assertThat(rulesData.get("sqlText").asText()).contains("dwd_ast_info");

        assertThat(queryString("SELECT rule_maped_logic FROM cjc_class_astrule_logic "
                + "WHERE CLASS_CODE = 'CLASS_EQ_CHILD'")).isEqualTo("CLASS_CODE -> EQ");
        assertThat(queryInt("SELECT COUNT(*) FROM cjc_class_astrule WHERE CLASS_CODE = 'CLASS_EQ_CHILD'"))
                .isEqualTo(1);
        assertThat(queryString("SELECT SQL_TEXT FROM cjc_class_astrule_sql "
                + "WHERE BTN_CLASS_CODE = 'CLASS_EQ_CHILD'")).contains("dwd_ast_info");

        HttpResponse<String> fetchedRules = get("/api/v1/md/classes/CLASS_EQ_CHILD/rules");
        assertThat(fetchedRules.statusCode()).isEqualTo(200);
        JsonNode fetchedData = MAPPER.readTree(fetchedRules.body()).get("data");
        assertThat(fetchedData.get("ruleMapedLogic").asText()).isEqualTo("CLASS_CODE -> EQ");
        assertThat(fetchedData.get("rules").get(0).get("fieldCode").asText()).isEqualTo("CLASS_CODE");

        assertThat(resultCache.get(cacheKey)).isEmpty();
        assertThat(cacheInvalidationService.getHistory())
                .anyMatch(r -> "MASTERDATA_CLASS_CHANGED".equals(r.eventType()) && "L1".equals(r.level()));
    }

    @Test
    void t3a_2_02_deleteGuardBlocksClassAndLabelWith409And61001() throws Exception {
        when(deleteGuardExt.beforeDelete(any())).thenReturn(
                EntityDeleteGuardExt.GuardDecision.deny("被下游监控任务引用"));

        Map<String, Object> classBody = new LinkedHashMap<>();
        classBody.put("code", "CLASS_GUARD");
        classBody.put("parentCode", "0");
        classBody.put("name", "受保护分类");
        assertThat(postJson("/api/v1/md/classes", classBody).statusCode()).isEqualTo(200);

        Map<String, Object> labelBody = new LinkedHashMap<>();
        labelBody.put("labelId", "LBL_GUARD");
        labelBody.put("labelName", "受保护标签");
        labelBody.put("labelType", "PORT");
        assertThat(postJson("/api/v1/md/labels", labelBody).statusCode()).isEqualTo(200);

        HttpResponse<String> classDelete = delete("/api/v1/md/classes/CLASS_GUARD");
        assertThat(classDelete.statusCode()).isEqualTo(409);
        assertThat(MAPPER.readTree(classDelete.body()).get("code").asText()).isEqualTo("61001");
        assertThat(queryInt("SELECT ACTIVE_FLAG FROM cjc_class_info WHERE CODE = 'CLASS_GUARD'")).isEqualTo(1);

        HttpResponse<String> labelDelete = delete("/api/v1/md/labels/LBL_GUARD");
        assertThat(labelDelete.statusCode()).isEqualTo(409);
        assertThat(MAPPER.readTree(labelDelete.body()).get("code").asText()).isEqualTo("61001");
        assertThat(queryInt("SELECT COUNT(*) FROM cjc_label_info WHERE LABEL_ID = 'LBL_GUARD'")).isEqualTo(1);

        verify(deleteGuardExt, atLeast(2)).beforeDelete(any());
    }

    @Test
    void t3a_2_03_labelPaginationBatchAssignAtomicAndAttributes() throws Exception {
        Map<String, Object> a = new LinkedHashMap<>();
        a.put("labelId", "LBL_A");
        a.put("labelName", "净资产");
        a.put("labelDesc", "组合净资产指标");
        a.put("labelType", "PORT");
        a.put("labelSourceTable", "dwd_ptl_info");
        a.put("dynamic", true);
        a.put("sortOrder", 2);
        a.put("dateDim", "DAY");
        assertThat(postJson("/api/v1/md/labels", a).statusCode()).isEqualTo(200);

        Map<String, Object> b = new LinkedHashMap<>();
        b.put("labelId", "LBL_B");
        b.put("labelName", "流动性资产");
        b.put("labelType", "PORT");
        b.put("dynamic", false);
        b.put("sortOrder", 1);
        assertThat(postJson("/api/v1/md/labels", b).statusCode()).isEqualTo(200);

        Map<String, Object> c = new LinkedHashMap<>();
        c.put("labelId", "LBL_C");
        c.put("labelName", "杠杆率");
        c.put("labelType", "SEC");
        c.put("sortOrder", 3);
        assertThat(postJson("/api/v1/md/labels", c).statusCode()).isEqualTo(200);

        HttpResponse<String> page = get("/api/v1/md/labels?page=1&pageSize=2");
        assertThat(page.statusCode()).isEqualTo(200);
        JsonNode pageData = MAPPER.readTree(page.body()).get("data");
        assertThat(pageData.get("total").asLong()).isEqualTo(3L);
        assertThat(pageData.get("pageNo").asInt()).isEqualTo(1);
        assertThat(pageData.get("pageSize").asInt()).isEqualTo(2);
        assertThat(pageData.get("hasMore").asBoolean()).isTrue();
        assertThat(pageData.get("items").size()).isEqualTo(2);
        assertThat(pageData.get("items").get(0).get("labelId").asText()).isEqualTo("LBL_B");

        HttpResponse<String> searched = get("/api/v1/md/labels?keyword=流动");
        JsonNode searchedData = MAPPER.readTree(searched.body()).get("data");
        assertThat(searchedData.get("total").asLong()).isEqualTo(1L);
        assertThat(searchedData.get("items").get(0).get("labelId").asText()).isEqualTo("LBL_B");

        cacheInvalidationService.clearHistory();
        Map<String, Object> assign = new LinkedHashMap<>();
        assign.put("labelIds", List.of("LBL_A", "LBL_B"));
        assign.put("labelGroupNo", "GRP-1");
        assign.put("labelType", "PORT_LABEL");
        HttpResponse<String> assigned = postJson("/api/v1/md/labels/batch-assign", assign);
        assertThat(assigned.statusCode()).isEqualTo(200);
        JsonNode assignedData = MAPPER.readTree(assigned.body()).get("data");
        assertThat(assignedData.size()).isEqualTo(2);
        assertThat(queryString("SELECT LABEL_GROUP_NO FROM cjc_label_info WHERE LABEL_ID = 'LBL_A'"))
                .isEqualTo("GRP-1");
        assertThat(queryString("SELECT LABEL_GROUP_NO FROM cjc_label_info WHERE LABEL_ID = 'LBL_B'"))
                .isEqualTo("GRP-1");
        assertThat(queryString("SELECT LABEL_TYPE FROM cjc_label_info WHERE LABEL_ID = 'LBL_A'"))
                .isEqualTo("PORT_LABEL");
        assertThat(cacheInvalidationService.getHistory())
                .anyMatch(r -> "MASTERDATA_LABEL_CHANGED".equals(r.eventType()) && "L1".equals(r.level()));

        Map<String, Object> invalidAssign = new LinkedHashMap<>();
        invalidAssign.put("labelIds", List.of("LBL_C", "LBL_MISSING"));
        invalidAssign.put("labelGroupNo", "GRP-X");
        HttpResponse<String> invalid = postJson("/api/v1/md/labels/batch-assign", invalidAssign);
        assertThat(invalid.statusCode()).isEqualTo(400);
        assertThat(MAPPER.readTree(invalid.body()).get("code").asText()).isEqualTo("10001");
        assertThat(queryString("SELECT LABEL_GROUP_NO FROM cjc_label_info WHERE LABEL_ID = 'LBL_C'")).isNull();

        exec("INSERT INTO cjc_label_attr_cfg (seq_no, related_label_id, label_decimal, label_desc) "
                + "VALUES ('ATTR-1', 'LBL_A', '4', '净资产')");
        exec("INSERT INTO cjc_label_params_ctrl (SEQ_NO, PARAM_NAME, PARAM_DESC, PARAM_TYPE, PARAM_CODE) "
                + "VALUES ('CTRL-1', 'DATA_DATE', '业务日期', 'date', 'DATE')");
        exec("INSERT INTO cjc_label_params (SEQ_NO, PARAM_CTRL, IND_ID, FIELD_NAME, PARAM_DESC, PARAM) "
                + "VALUES ('P-1', 'CTRL-1', 'LBL_A', 'DATA_DATE', '业务日期', 'date')");
        exec("INSERT INTO cjc_label_sat_field (SEQ_NO, BUS_TYPE, FIELD, ALGO, ALGO_TYPE, "
                + "CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME) "
                + "VALUES ('SAT-1', 'PORT', 'NET_ASSET', 'SUM', '01', 'alice', CURRENT_TIMESTAMP, "
                + "'alice', CURRENT_TIMESTAMP)");

        HttpResponse<String> attributes = get("/api/v1/md/labels/LBL_A/attributes?busType=PORT");
        assertThat(attributes.statusCode()).isEqualTo(200);
        JsonNode attrData = MAPPER.readTree(attributes.body()).get("data");
        assertThat(attrData.get("attrConfigs").size()).isEqualTo(1);
        assertThat(attrData.get("attrConfigs").get(0).get("labelDecimal").asText()).isEqualTo("4");
        assertThat(attrData.get("params").size()).isEqualTo(1);
        assertThat(attrData.get("paramControls").size()).isEqualTo(1);
        assertThat(attrData.get("satFields").size()).isEqualTo(1);
    }

    // ------------------------------------------------------------------ helpers

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + token)
                .GET().build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> postJson(String path, Object body) throws Exception {
        return sendJson("POST", path, body);
    }

    private HttpResponse<String> putJson(String path, Object body) throws Exception {
        return sendJson("PUT", path, body);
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

    private static void initializeDatabase() {
        try (Connection conn = DriverManager.getConnection(JDBC_URL, "sa", "");
             Statement st = conn.createStatement()) {
            for (String ddl : ddl()) {
                st.execute(ddl);
            }
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize masterdata class/label test database", ex);
        }
    }

    private static List<String> ddl() {
        return List.of(
                "CREATE TABLE cjc_class_info (CODE VARCHAR(32) PRIMARY KEY, FATHERNODE VARCHAR(32), "
                        + "GROUPLEVEL TINYINT, class_code SMALLINT, ORDER_NO INT, TYPE_NAME VARCHAR(50), "
                        + "CREATE_USER VARCHAR(20), CREATE_DEPT VARCHAR(32), CREATE_TIME TIMESTAMP, "
                        + "UPDATE_USER VARCHAR(20), UPDATE_TIME TIMESTAMP, TYPE_CODE INT DEFAULT 1, "
                        + "ACTIVE_FLAG DECIMAL(1,0) DEFAULT 1, SORT_ORDER SMALLINT DEFAULT 0, "
                        + "LABEL_DYNAMIC VARCHAR(2) DEFAULT '0')",
                "CREATE TABLE cjc_class_astrule (RULE_CODE VARCHAR(32) PRIMARY KEY, "
                        + "CLASS_CODE VARCHAR(32) NOT NULL, RULE_TYPE VARCHAR(3), FIELD_CODE VARCHAR(50), "
                        + "MTD_CODE VARCHAR(200), MTD_PARAMS VARCHAR(200), CREATE_USER VARCHAR(50) NOT NULL, "
                        + "CREATE_DEPT VARCHAR(50), CREATE_TIME TIMESTAMP NOT NULL, "
                        + "UPDATE_USER VARCHAR(50) NOT NULL, UPDATE_TIME TIMESTAMP NOT NULL, "
                        + "RULE_ORDER INT DEFAULT 0, RULE_TITLE VARCHAR(2000), GROUP_ID VARCHAR(32))",
                "CREATE TABLE cjc_class_astrule_logic (CLASS_CODE VARCHAR(50) PRIMARY KEY, "
                        + "RULE_LOGIC VARCHAR(10000), CREATE_USER VARCHAR(50) NOT NULL, "
                        + "CREATE_DEPT VARCHAR(50), CREATE_TIME TIMESTAMP NOT NULL, "
                        + "UPDATE_USER VARCHAR(50) NOT NULL, UPDATE_TIME TIMESTAMP NOT NULL, "
                        + "rule_maped_logic VARCHAR(4000))",
                "CREATE TABLE cjc_class_astrule_sql (TOP_CLASS_CODE VARCHAR(32) NOT NULL, "
                        + "BTN_CLASS_CODE VARCHAR(32) NOT NULL, TYPE_NAMES VARCHAR(500), SQL_TEXT CLOB, "
                        + "PRIMARY KEY (TOP_CLASS_CODE, BTN_CLASS_CODE))",
                "CREATE TABLE cjc_class_info_map (SEQ_NO VARCHAR(32) PRIMARY KEY, "
                        + "CLASS_INFO_ID VARCHAR(50) NOT NULL, RELATED_ID VARCHAR(50) NOT NULL, "
                        + "RELATED_TYPE TINYINT NOT NULL, CREATE_USER VARCHAR(20), CREATE_TIME TIMESTAMP)",
                "CREATE TABLE cjc_class_data_role (SEQ_NO VARCHAR(32) PRIMARY KEY, "
                        + "DATA_ROLE_ID VARCHAR(32) NOT NULL, CLASS_CODE VARCHAR(32) NOT NULL, "
                        + "CLASS_TYPE INT NOT NULL, CREATE_USER VARCHAR(20), CREATE_TIME TIMESTAMP)",
                "CREATE TABLE cjc_class_data_user (SEQ_NO VARCHAR(32) PRIMARY KEY, "
                        + "USER_ID VARCHAR(32) NOT NULL, PORT_ID VARCHAR(32) NOT NULL, "
                        + "CREATE_USER VARCHAR(20), CREATE_TIME TIMESTAMP)",
                "CREATE TABLE cjc_class_report_map (REPORT_ID VARCHAR(32) PRIMARY KEY, "
                        + "CLASS_CODE VARCHAR(32) NOT NULL, REPORT_NAME VARCHAR(32) NOT NULL, "
                        + "REPORT_PARAMS CLOB NOT NULL, ORDER_NO TINYINT DEFAULT 1)",
                "CREATE TABLE sys_field_mapper (TABLE_CODE VARCHAR(50) NOT NULL, "
                        + "TABLE_CODE_ALIAS VARCHAR(50) NOT NULL, FIELD_CODE VARCHAR(50) NOT NULL, "
                        + "FIELD_NAME VARCHAR(50) NOT NULL, RULE_TYPE VARCHAR(2) NOT NULL DEFAULT '01', "
                        + "TEXT_TYPE VARCHAR(2), TEXT_TYPE_LENGTH INT, VALUE_MAPPER VARCHAR(500), "
                        + "URL_METHOD VARCHAR(4) DEFAULT 'GET', CALC_METHOD VARCHAR(50) NOT NULL, "
                        + "PRIMARY KEY (TABLE_CODE, RULE_TYPE, FIELD_CODE))",
                "CREATE TABLE cjc_label_info (LABEL_ID VARCHAR(32) PRIMARY KEY, LABEL_NAME VARCHAR(200), "
                        + "LABEL_DESC VARCHAR(200), LABEL_TYPE VARCHAR(50), LABEL_SOURCE_TABLE VARCHAR(50), "
                        + "LABEL_DYNAMIC VARCHAR(2) DEFAULT '0', DATE_DIM VARCHAR(20), "
                        + "SORT_ORDER SMALLINT DEFAULT 0, LABEL_GROUP_NO VARCHAR(200))",
                "CREATE TABLE cjc_label_attr_cfg (seq_no VARCHAR(32) PRIMARY KEY, "
                        + "related_label_id VARCHAR(32) NOT NULL, label_decimal VARCHAR(50), "
                        + "label_numdate_type VARCHAR(50), label_width VARCHAR(50), "
                        + "label_num_type VARCHAR(20), label_desc VARCHAR(256))",
                "CREATE TABLE cjc_label_params (SEQ_NO VARCHAR(32) PRIMARY KEY, PARAM_CTRL VARCHAR(32), "
                        + "IND_ID VARCHAR(32) NOT NULL, FIELD_NAME VARCHAR(32), PARAM_DESC VARCHAR(100), "
                        + "PARAM VARCHAR(32), SOURCE_TABLE VARCHAR(120), REQUIRE VARCHAR(32), "
                        + "CALC_METHOD VARCHAR(32), LABEL_DYNAMIC VARCHAR(2) DEFAULT '0')",
                "CREATE TABLE cjc_label_params_ctrl (SEQ_NO VARCHAR(32) PRIMARY KEY, "
                        + "PARAM_NAME VARCHAR(32) NOT NULL, PARAM_DESC VARCHAR(100), "
                        + "PARAM_TYPE VARCHAR(10), PARAM_CODE VARCHAR(50))",
                "CREATE TABLE cjc_label_sat_field (SEQ_NO VARCHAR(32) PRIMARY KEY, "
                        + "BUS_TYPE VARCHAR(50) NOT NULL, FIELD VARCHAR(50) NOT NULL, "
                        + "ALGO VARCHAR(50) NOT NULL, ALGO_PARAMS CLOB, "
                        + "CREATE_USER VARCHAR(20) NOT NULL, CREATE_TIME TIMESTAMP NOT NULL, "
                        + "UPDATE_USER VARCHAR(20) NOT NULL, UPDATE_TIME TIMESTAMP NOT NULL, "
                        + "ALGO_TYPE VARCHAR(2) DEFAULT '01')",
                "CREATE TABLE jx_acl_cache_invalidation_log (id BIGINT NOT NULL AUTO_INCREMENT, "
                        + "event_id VARCHAR(128), event_type VARCHAR(64), namespace VARCHAR(128), "
                        + "invalidation_level VARCHAR(16), affected_tables CLOB, affected_dates CLOB, "
                        + "model_refs CLOB, tags CLOB, evicted_count BIGINT NOT NULL DEFAULT 0, "
                        + "forced_epoch BIGINT, reason VARCHAR(512), "
                        + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, PRIMARY KEY (id))");
    }

    @TestConfiguration
    static class ClickHouseTestConfig {

        @Bean(name = "clickHouseJdbcTemplate")
        JdbcTemplate clickHouseJdbcTemplate() {
            return new JdbcTemplate(new DriverManagerDataSource(JDBC_URL, "sa", ""));
        }

        @Bean(name = "clickHouseCollapseWriter")
        ClickHouseCollapseWriter clickHouseCollapseWriter() {
            return new ClickHouseCollapseWriter(null, null);
        }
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

    private static int queryInt(String sql) throws Exception {
        try (Connection conn = DriverManager.getConnection(JDBC_URL, "sa", "");
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            assertThat(rs.next()).isTrue();
            return rs.getInt(1);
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
