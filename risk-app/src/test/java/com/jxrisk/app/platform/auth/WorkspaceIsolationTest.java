package com.jxrisk.app.platform.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class WorkspaceIsolationTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String JDBC_URL = "jdbc:h2:mem:workspace_it_"
            + UUID.randomUUID().toString().replace("-", "") + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final String PASSWORD = "Workspace123";

    static {
        TestSecurityDatabase.initialize(JDBC_URL);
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
    }

    @LocalServerPort
    private int port;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private WorkspaceSecurityProperties workspaceSecurityProperties;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3)).build();

    @BeforeEach
    void setUp() throws Exception {
        workspaceSecurityProperties.setStrictBizAdminSeparation(false);
        for (String table : List.of("sys_users", "sys_captcha_code", "tm_user_lock", "sys_users_pwd_his",
                "tm_sys_role", "tm_sys_userrole", "tm_module", "tm_module_btn",
                "tm_role_module_permit", "tm_role_btn_permit")) {
            exec("DELETE FROM " + table);
        }
        String hash = passwordEncoder.encode(PASSWORD);
        insertUser("admin", "ROOT", "双空间管理员", hash, "S");
        insertUser("analyst", "ORG-1", "业务分析员", hash, "N");
        insertUser("sysadmin", "ROOT", "系统管理员", hash, "Y");

        insertModule("g_biz", "业务工作台", null, "GD-ZHFX", "directory", 1, "biz:group", "B");
        insertModule("biz_page", "组合主数据", "g_biz", "GD-ZHFX", "module", 2, "md:portfolio:view", "B");
        insertModule("common_page", "个人设置", null, "TICM-ZT", "module", 3, "personal:settings:view", "C");
        insertModule("g_admin", "管理控制台", null, "TICM-ZT", "directory", 4, "admin:group", "A");
        insertModule("admin_page", "数据源管理", "g_admin", "TICM-ZT", "module", 5, "datamid:datasource:view", "A");

        exec("INSERT INTO tm_sys_role (ROLEID, ROLENAME, TMFLAG, EFFECTFLAG) VALUES (?, ?, ?, ?)",
                "ROLE_ANALYST", "业务分析员角色", "E", "E");
        exec("INSERT INTO tm_sys_role (ROLEID, ROLENAME, TMFLAG, EFFECTFLAG) VALUES (?, ?, ?, ?)",
                "ROLE_SYSADMIN", "系统管理员角色", "E", "E");
        exec("INSERT INTO tm_sys_userrole (USERID, ROLEID, EFFECTFLAG) VALUES (?, ?, ?)",
                "analyst", "ROLE_ANALYST", "E");
        exec("INSERT INTO tm_sys_userrole (USERID, ROLEID, EFFECTFLAG) VALUES (?, ?, ?)",
                "sysadmin", "ROLE_SYSADMIN", "E");

        grantModule("ROLE_ANALYST", "g_biz");
        grantModule("ROLE_ANALYST", "biz_page");
        grantModule("ROLE_ANALYST", "common_page");
        grantModule("ROLE_SYSADMIN", "g_admin");
        grantModule("ROLE_SYSADMIN", "admin_page");
        grantModule("ROLE_SYSADMIN", "common_page");
    }

    @AfterEach
    void tearDown() {
        workspaceSecurityProperties.setStrictBizAdminSeparation(false);
    }

    @Test
    void t4c_1_01_analystGetsBusinessWorkspaceOnlyAndForbiddenOnAdminApis() throws Exception {
        String token = loginToken("analyst");
        JsonNode profile = MAPPER.readTree(get("/api/v1/platform/profile", token).body()).get("data");

        assertThat(textValues(profile.get("workspaces"))).containsExactly("BUSINESS");
        JsonNode menus = profile.get("menus");
        assertThat(findMenu(menus, "g_biz")).isNotNull();
        assertThat(findMenu(menus, "biz_page")).isNotNull();
        assertThat(findMenu(menus, "common_page")).isNotNull();
        assertThat(findMenu(menus, "admin_page")).isNull();
        assertThat(findMenu(menus, "biz_page").get("workspace").asText()).isEqualTo("BUSINESS");
        assertThat(findMenu(menus, "common_page").get("workspace").asText()).isEqualTo("COMMON");

        JsonNode menusByWorkspace = profile.get("menusByWorkspace");
        assertThat(menusByWorkspace.has("BUSINESS")).isTrue();
        assertThat(menusByWorkspace.has("ADMIN")).isFalse();
        assertThat(findMenu(menusByWorkspace.get("BUSINESS"), "biz_page")).isNotNull();
        assertThat(findMenu(menusByWorkspace.get("BUSINESS"), "admin_page")).isNull();

        assertForbidden(get("/api/v1/platform/dq/rules", token));
        assertForbidden(postJson("/api/v1/platform/config-packs/export", Map.of(), token));
        assertForbidden(get("/api/v1/datamid/semantic/views", token));
        assertForbidden(postJson("/api/v1/acl/fin/getPyResult", Map.of(), token));
        assertForbidden(get("/api/v1/admin/datasources", token));

        // Own ACL task SSE/receipt queries are exempt from the management-domain block.
        HttpResponse<String> taskEvents = get("/api/v1/acl/tasks/any-task/events", token);
        assertThat(taskEvents.statusCode()).isNotEqualTo(403);
    }

    @Test
    void t4c_1_02_sysadminGetsAdminWorkspaceOnly() throws Exception {
        String token = loginToken("sysadmin");
        JsonNode profile = MAPPER.readTree(get("/api/v1/platform/profile", token).body()).get("data");

        assertThat(textValues(profile.get("workspaces"))).containsExactly("ADMIN");
        JsonNode menus = profile.get("menus");
        assertThat(findMenu(menus, "g_admin")).isNotNull();
        assertThat(findMenu(menus, "admin_page")).isNotNull();
        assertThat(findMenu(menus, "common_page")).isNotNull();
        assertThat(findMenu(menus, "biz_page")).isNull();
        assertThat(findMenu(menus, "admin_page").get("workspace").asText()).isEqualTo("ADMIN");
        assertThat(findMenu(menus, "common_page").get("workspace").asText()).isEqualTo("COMMON");

        JsonNode menusByWorkspace = profile.get("menusByWorkspace");
        assertThat(menusByWorkspace.has("ADMIN")).isTrue();
        assertThat(menusByWorkspace.has("BUSINESS")).isFalse();
        assertThat(findMenu(menusByWorkspace.get("ADMIN"), "admin_page")).isNotNull();
        assertThat(findMenu(menusByWorkspace.get("ADMIN"), "biz_page")).isNull();
        assertThat(textValues(profile.get("permissions"))).contains("datamid:datasource:view");
    }

    @Test
    void t4c_1_03_strictSeparationRejectsAdminBusinessWrite() throws Exception {
        String token = loginToken("admin");
        JsonNode profile = MAPPER.readTree(get("/api/v1/platform/profile", token).body()).get("data");
        assertThat(textValues(profile.get("workspaces"))).containsExactly("BUSINESS", "ADMIN");
        assertThat(findMenu(profile.get("menus"), "biz_page")).isNotNull();
        assertThat(findMenu(profile.get("menus"), "admin_page")).isNotNull();

        workspaceSecurityProperties.setStrictBizAdminSeparation(true);
        try {
            assertForbidden(postJson("/api/v1/md/portfolios", Map.of(), token));
            assertThat(get("/api/v1/platform/profile", token).statusCode()).isEqualTo(200);
        } finally {
            workspaceSecurityProperties.setStrictBizAdminSeparation(false);
        }
    }

    private void assertForbidden(HttpResponse<String> response) throws Exception {
        assertThat(response.statusCode()).isEqualTo(403);
        assertThat(MAPPER.readTree(response.body()).get("code").asText()).isEqualTo("70003");
    }

    private void insertUser(String userId, String orgId, String username, String hash, String adminFlag)
            throws Exception {
        exec("INSERT INTO sys_users (USERID, ORGID, USERNAME, PASSWORD, STATUS, ADMINFLAG, ERRORTIMES, EFFECTFLAG) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)", userId, orgId, username, hash, 1, adminFlag, 0, "E");
    }

    private void insertModule(String moduleId, String name, String parentId, String sysId,
                              String moduleType, int order, String permissionTag, String permitFlag)
            throws Exception {
        exec("INSERT INTO tm_module (MODULEID, MODULENAME, FUMODULEID, SYSID, MODULETYPE, ORDE, PERMITTAG, "
                        + "PERMITFLAG, TM_FLAG, EFFECTFLAG, SHOWFLAG) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                moduleId, name, parentId, sysId, moduleType, order, permissionTag, permitFlag, "E", "E", "Y");
    }

    private void grantModule(String roleId, String moduleId) throws Exception {
        exec("INSERT INTO tm_role_module_permit (ROLEID, MODULEID) VALUES (?, ?)", roleId, moduleId);
    }

    private String loginToken(String username) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("username", username);
        body.put("password", PASSWORD);
        body.put("captchaId", "ignored");
        body.put("captchaCode", "ignored");
        HttpResponse<String> login = postJson("/api/v1/auth/login", body, null);
        assertThat(login.statusCode()).isEqualTo(200);
        return MAPPER.readTree(login.body()).get("data").get("accessToken").asText();
    }

    private HttpResponse<String> postJson(String path, Object body, String token) throws Exception {
        String json = MAPPER.writeValueAsString(body == null ? Map.of() : body);
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8));
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> get(String path, String token) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .timeout(Duration.ofSeconds(5)).GET();
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private String baseUrl() {
        return "http://localhost:" + port;
    }

    private static List<String> textValues(JsonNode array) {
        List<String> values = new ArrayList<>();
        if (array != null && array.isArray()) {
            array.forEach(node -> values.add(node.asText()));
        }
        return values;
    }

    private static JsonNode findMenu(JsonNode menus, String moduleId) {
        if (menus == null || !menus.isArray()) {
            return null;
        }
        for (JsonNode menu : menus) {
            if (moduleId.equals(menu.get("moduleId").asText())) {
                return menu;
            }
            JsonNode found = findMenu(menu.get("children"), moduleId);
            if (found != null) {
                return found;
            }
        }
        return null;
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
}
