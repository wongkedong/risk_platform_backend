package com.jxrisk.app.platform.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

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
class RbacMenuIntegrationTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String JDBC_URL = "jdbc:h2:mem:rbac_it_"
            + UUID.randomUUID().toString().replace("-", "") + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final String PASSWORD = "RbacTest123";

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

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3)).build();

    @BeforeEach
    void setUp() throws Exception {
        for (String table : List.of("sys_users", "sys_captcha_code", "tm_user_lock", "sys_users_pwd_his",
                "tm_sys_role", "tm_sys_userrole", "tm_module", "tm_module_btn",
                "tm_role_module_permit", "tm_role_btn_permit")) {
            exec("DELETE FROM " + table);
        }
        String hash = passwordEncoder.encode(PASSWORD);
        exec("INSERT INTO sys_users (USERID, ORGID, USERNAME, PASSWORD, STATUS, ADMINFLAG, ERRORTIMES, EFFECTFLAG) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)", "padmin", "ROOT", "超级管理员", hash, 1, "N", 0, "E");
        exec("INSERT INTO sys_users (USERID, ORGID, USERNAME, PASSWORD, STATUS, ADMINFLAG, ERRORTIMES, EFFECTFLAG) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)", "dmuser", "ORG-1", "中台用户", hash, 1, "N", 0, "E");

        insertModule("g1", "数据中台", null, "GD-ZHFX", "directory", 1, null, "E", "E");
        insertModule("g2", "模型调试", "g1", "GD-ZHFX", "module", 2, "datamid:model:execute", "E", "E");
        insertModule("t1", "平台日期", null, "TICM-ZT", "module", 1, "platform:bizdate:update", "E", "E");
        insertModule("off", "已删除菜单", null, "GD-ZHFX", "module", 9, "hidden:menu:view", "E", "D");
        exec("INSERT INTO tm_module_btn (MODULEID, BTNKEY, BTNNM, PERMITTAG, TM_FLAG, EFFECTFLAG) "
                + "VALUES (?, ?, ?, ?, ?, ?)", "g2", "run", "执行", "datamid:model:run", "E", "E");
        exec("INSERT INTO tm_sys_role (ROLEID, ROLENAME, TMFLAG, EFFECTFLAG) VALUES (?, ?, ?, ?)",
                "R_DM", "中台角色", "E", "E");
        exec("INSERT INTO tm_sys_userrole (USERID, ROLEID, EFFECTFLAG) VALUES (?, ?, ?)",
                "dmuser", "R_DM", "E");
        exec("INSERT INTO tm_role_module_permit (ROLEID, MODULEID) VALUES (?, ?)", "R_DM", "g1");
        exec("INSERT INTO tm_role_module_permit (ROLEID, MODULEID) VALUES (?, ?)", "R_DM", "g2");
        exec("INSERT INTO tm_role_btn_permit (ROLEID, MODULEID, BTNKEY) VALUES (?, ?, ?)", "R_DM", "g2", "run");
    }

    @Test
    void rbac_mergedMenusForSuperAdminByUserIdAndForNormalRole() throws Exception {
        String padminToken = loginToken("padmin");
        JsonNode padminProfile = MAPPER.readTree(
                get("/api/v1/platform/profile", padminToken).body()).get("data");
        assertThat(padminProfile.get("user").get("admin").asBoolean()).isTrue();
        List<String> padminPerms = textValues(padminProfile.get("permissions"));
        assertThat(padminPerms).contains("datamid:model:execute", "datamid:model:run",
                "platform:bizdate:update");
        assertThat(padminPerms).doesNotContain("hidden:menu:view");
        JsonNode padminMenus = padminProfile.get("menus");
        assertThat(padminMenus.size()).isEqualTo(2);
        assertThat(findMenu(padminMenus, "g1")).isNotNull();
        assertThat(findMenu(padminMenus, "g1").get("children").get(0).get("moduleId").asText()).isEqualTo("g2");
        assertThat(findMenu(padminMenus, "t1")).isNotNull();
        assertThat(findMenu(padminMenus, "off")).isNull();

        String dmToken = loginToken("dmuser");
        JsonNode dmProfile = MAPPER.readTree(get("/api/v1/platform/profile", dmToken).body()).get("data");
        assertThat(dmProfile.get("user").get("admin").asBoolean()).isFalse();
        List<String> dmPerms = textValues(dmProfile.get("permissions"));
        assertThat(dmPerms).contains("datamid:model:execute", "datamid:model:run")
                .doesNotContain("platform:bizdate:update");
        JsonNode dmMenus = dmProfile.get("menus");
        assertThat(dmMenus.size()).isEqualTo(1);
        assertThat(dmMenus.get(0).get("moduleId").asText()).isEqualTo("g1");
        assertThat(dmMenus.get(0).get("children").size()).isEqualTo(1);
        assertThat(dmMenus.get(0).get("children").get(0).get("moduleId").asText()).isEqualTo("g2");
        assertThat(dmProfile.get("roles").get(0).get("roleId").asText()).isEqualTo("R_DM");

        // Method-level @PreAuthorize via RBAC service and via authorities from JWT
        assertThat(get("/api/v1/test/rbac-permission", dmToken).statusCode()).isEqualTo(200);
        assertThat(get("/api/v1/test/authority-permission", dmToken).statusCode()).isEqualTo(200);
        HttpResponse<String> denied = get("/api/v1/test/platform-permission", dmToken);
        assertThat(denied.statusCode()).isEqualTo(403);
        assertThat(MAPPER.readTree(denied.body()).get("code").asText()).isEqualTo("70003");
        assertThat(get("/api/v1/test/platform-permission", padminToken).statusCode()).isEqualTo(200);
    }

    private String loginToken(String username) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("username", username);
        body.put("password", PASSWORD);
        body.put("captchaId", "ignored");
        body.put("captchaCode", "ignored");
        HttpResponse<String> login = post("/api/v1/auth/login", body);
        assertThat(login.statusCode()).isEqualTo(200);
        return MAPPER.readTree(login.body()).get("data").get("accessToken").asText();
    }

    private HttpResponse<String> post(String path, Object body) throws Exception {
        String json = MAPPER.writeValueAsString(body == null ? Map.of() : body);
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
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

    private void insertModule(String moduleId, String name, String parentId, String sysId,
                              String moduleType, int order, String permissionTag,
                              String tmFlag, String effectFlag) throws Exception {
        exec("INSERT INTO tm_module (MODULEID, MODULENAME, FUMODULEID, SYSID, MODULETYPE, ORDE, PERMITTAG, "
                        + "TM_FLAG, EFFECTFLAG, SHOWFLAG) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                moduleId, name, parentId, sysId, moduleType, order, permissionTag, tmFlag, effectFlag, "Y");
    }

    private static List<String> textValues(JsonNode array) {
        List<String> values = new ArrayList<>();
        if (array != null && array.isArray()) {
            array.forEach(node -> values.add(node.asText()));
        }
        return values;
    }

    private static JsonNode findMenu(JsonNode menus, String moduleId) {
        for (JsonNode menu : menus) {
            if (moduleId.equals(menu.get("moduleId").asText())) {
                return menu;
            }
            JsonNode children = menu.get("children");
            if (children != null && children.isArray()) {
                JsonNode found = findMenu(children, moduleId);
                if (found != null) {
                    return found;
                }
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

    @TestConfiguration
    static class RbacEndpointConfig {

        @Bean
        PermissionCheckController permissionCheckController() {
            return new PermissionCheckController();
        }
    }

    @RestController
    static class PermissionCheckController {

        @GetMapping("/api/v1/test/rbac-permission")
        @PreAuthorize("@rbacMenuService.hasPermission('datamid:model:run')")
        public ResponseEntity<Map<String, Object>> rbacPermission() {
            return ResponseEntity.ok(Map.of("code", "0"));
        }

        @GetMapping("/api/v1/test/authority-permission")
        @PreAuthorize("hasAuthority('datamid:model:execute')")
        public ResponseEntity<Map<String, Object>> authorityPermission() {
            return ResponseEntity.ok(Map.of("code", "0"));
        }

        @GetMapping("/api/v1/test/platform-permission")
        @PreAuthorize("@rbacMenuService.hasPermission('platform:bizdate:update')")
        public ResponseEntity<Map<String, Object>> platformPermission() {
            return ResponseEntity.ok(Map.of("code", "0"));
        }
    }
}
