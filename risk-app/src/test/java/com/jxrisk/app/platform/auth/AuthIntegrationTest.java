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
import org.springframework.http.HttpStatus;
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
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AuthIntegrationTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String JDBC_URL = "jdbc:h2:mem:auth_it_"
            + UUID.randomUUID().toString().replace("-", "") + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final String ADMIN_PASSWORD = "Admin@12345";
    private static final String USER_PASSWORD = "Passw0rd!";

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
        registry.add("platform.security.jwt.access-token-ttl", () -> "30m");
        registry.add("platform.security.jwt.refresh-token-ttl", () -> "7d");
        registry.add("platform.security.captcha.enabled", () -> "true");
        registry.add("platform.security.captcha.ttl", () -> "2m");
        registry.add("platform.security.lock.max-failures", () -> "5");
        registry.add("platform.security.lock.lock-duration", () -> "30m");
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
        seedUsers();
        seedMenus();
    }

    @Test
    void t2_1_01_loginAndProfileReturnsMergedMenusAndPermissions() throws Exception {
        CaptchaPair captcha = fetchCaptcha();
        HttpResponse<String> login = login("admin", ADMIN_PASSWORD, captcha.id(), captcha.code());
        assertThat(login.statusCode()).isEqualTo(200);
        JsonNode loginJson = MAPPER.readTree(login.body());
        assertThat(loginJson.get("code").asText()).isEqualTo("0");
        String accessToken = loginJson.get("data").get("accessToken").asText();
        assertThat(accessToken).isNotBlank();
        assertThat(loginJson.get("data").get("refreshToken").asText()).isNotBlank();
        assertThat(loginJson.get("data").get("expiresIn").asLong()).isEqualTo(1800L);

        HttpResponse<String> profile = getWithToken("/api/v1/platform/profile", accessToken);
        assertThat(profile.statusCode()).isEqualTo(200);
        JsonNode profileJson = MAPPER.readTree(profile.body()).get("data");
        assertThat(profileJson.get("user").get("userId").asText()).isEqualTo("admin");
        assertThat(profileJson.get("user").get("adminFlag").asText()).isEqualTo("S");
        List<String> permissions = textValues(profileJson.get("permissions"));
        assertThat(permissions).contains(
                "risk:menu:m1", "datamid:datasource:view", "platform:bizdate:update",
                "datamid:datasource:create", "platform:bizdate:advance");
        assertThat(permissions).doesNotContain("stale:inactive:view");

        JsonNode menus = profileJson.get("menus");
        assertThat(menus.size()).isEqualTo(2);
        List<String> rootSysIds = List.of(menus.get(0).get("sysId").asText(), menus.get(1).get("sysId").asText());
        assertThat(rootSysIds).contains("GD-ZHFX", "TICM-ZT");
        JsonNode gdRoot = findMenu(menus, "m1");
        assertThat(gdRoot).isNotNull();
        assertThat(gdRoot.get("children").size()).isEqualTo(1);
        assertThat(gdRoot.get("children").get(0).get("moduleId").asText()).isEqualTo("m2");
        assertThat(findMenu(menus, "m5")).isNull();

        // Normal user only sees permitted modules/buttons
        CaptchaPair userCaptcha = fetchCaptcha();
        HttpResponse<String> userLogin = login("alice", USER_PASSWORD, userCaptcha.id(), userCaptcha.code());
        assertThat(userLogin.statusCode()).isEqualTo(200);
        String userToken = MAPPER.readTree(userLogin.body()).get("data").get("accessToken").asText();
        JsonNode userProfile = MAPPER.readTree(
                getWithToken("/api/v1/platform/profile", userToken).body()).get("data");
        assertThat(textValues(userProfile.get("permissions")))
                .contains("risk:menu:m1", "datamid:datasource:view", "datamid:datasource:create")
                .doesNotContain("platform:bizdate:update", "platform:bizdate:advance");
        JsonNode userMenus = userProfile.get("menus");
        assertThat(userMenus.size()).isEqualTo(1);
        assertThat(userMenus.get(0).get("moduleId").asText()).isEqualTo("m1");
        assertThat(userMenus.get(0).get("children").size()).isEqualTo(1);
        assertThat(userMenus.get(0).get("children").get(0).get("moduleId").asText()).isEqualTo("m2");
    }

    @Test
    void t2_1_02_captchaWrongExpiredAndReplayRejected() throws Exception {
        CaptchaPair captcha = fetchCaptcha();
        HttpResponse<String> wrong = login("admin", ADMIN_PASSWORD, captcha.id(), "ZZZZ");
        assertThat(wrong.statusCode()).isEqualTo(400);
        assertThat(MAPPER.readTree(wrong.body()).get("code").asText()).isEqualTo("10001");

        CaptchaPair valid = fetchCaptcha();
        HttpResponse<String> ok = login("admin", ADMIN_PASSWORD, valid.id(), valid.code());
        assertThat(ok.statusCode()).isEqualTo(200);
        HttpResponse<String> replay = login("admin", ADMIN_PASSWORD, valid.id(), valid.code());
        assertThat(replay.statusCode()).isEqualTo(400);
        assertThat(MAPPER.readTree(replay.body()).get("code").asText()).isEqualTo("10001");

        String expiredId = "expired-captcha-id";
        exec("INSERT INTO sys_captcha_code (id, captcha_value, expiration_time) VALUES (?, ?, ?)",
                expiredId, "ABCD", Timestamp.from(Instant.now().minus(Duration.ofMinutes(5))));
        HttpResponse<String> expired = login("admin", ADMIN_PASSWORD, expiredId, "ABCD");
        assertThat(expired.statusCode()).isEqualTo(400);
        assertThat(MAPPER.readTree(expired.body()).get("code").asText()).isEqualTo("10001");

        HttpResponse<String> missing = login("admin", ADMIN_PASSWORD, "missing-id", "ABCD");
        assertThat(missing.statusCode()).isEqualTo(400);
        assertThat(MAPPER.readTree(missing.body()).get("code").asText()).isEqualTo("10001");
    }

    @Test
    void t2_1_03_fiveConsecutiveFailuresLockAccount() throws Exception {
        for (int i = 1; i <= 5; i++) {
            CaptchaPair captcha = fetchCaptcha();
            HttpResponse<String> failure = login("bob", "WrongPwd123!", captcha.id(), captcha.code());
            if (i < 5) {
                assertThat(failure.statusCode()).isEqualTo(401);
                assertThat(MAPPER.readTree(failure.body()).get("code").asText()).isEqualTo("70001");
            } else {
                assertThat(failure.statusCode()).isEqualTo(423);
                assertThat(MAPPER.readTree(failure.body()).get("code").asText()).isEqualTo("70004");
            }
        }
        Map<String, Object> lockRow = querySingleRow(
                "SELECT USER_STATUS, ERROR_COUNT, LOCK_END_TIME FROM tm_user_lock WHERE USER_ID = ?", "bob");
        assertThat(lockRow).isNotNull();
        assertThat(((Number) lockRow.get("user_status")).intValue()).isEqualTo(1);
        assertThat(((Number) lockRow.get("error_count")).intValue()).isGreaterThanOrEqualTo(5);
        assertThat(lockRow.get("lock_end_time")).isNotNull();
        Map<String, Object> userRow = querySingleRow("SELECT ERRORTIMES FROM sys_users WHERE USERID = ?", "bob");
        assertThat(((Number) userRow.get("errortimes")).intValue()).isEqualTo(5);

        CaptchaPair captcha = fetchCaptcha();
        HttpResponse<String> locked = login("bob", "BobPass123!", captcha.id(), captcha.code());
        assertThat(locked.statusCode()).isEqualTo(423);
        assertThat(MAPPER.readTree(locked.body()).get("code").asText()).isEqualTo("70004");
    }

    @Test
    void t2_1_04_missingTokenInvalidTokenAndForbiddenReturnCorrectStatus() throws Exception {
        HttpResponse<String> noToken = get("/api/v1/platform/profile", null);
        assertThat(noToken.statusCode()).isEqualTo(401);
        assertThat(MAPPER.readTree(noToken.body()).get("code").asText()).isEqualTo("70001");

        HttpResponse<String> badToken = get("/api/v1/platform/profile", "not-a-jwt");
        assertThat(badToken.statusCode()).isEqualTo(401);
        assertThat(MAPPER.readTree(badToken.body()).get("code").asText()).isEqualTo("70002");

        CaptchaPair userCaptcha = fetchCaptcha();
        String userToken = MAPPER.readTree(login("alice", USER_PASSWORD, userCaptcha.id(), userCaptcha.code()).body())
                .get("data").get("accessToken").asText();
        HttpResponse<String> forbidden = getWithToken("/api/v1/test/admin-only", userToken);
        assertThat(forbidden.statusCode()).isEqualTo(403);
        assertThat(MAPPER.readTree(forbidden.body()).get("code").asText()).isEqualTo("70003");

        CaptchaPair adminCaptcha = fetchCaptcha();
        String adminToken = MAPPER.readTree(login("admin", ADMIN_PASSWORD, adminCaptcha.id(), adminCaptcha.code()).body())
                .get("data").get("accessToken").asText();
        HttpResponse<String> allowed = getWithToken("/api/v1/test/admin-only", adminToken);
        assertThat(allowed.statusCode()).isEqualTo(200);
        assertThat(MAPPER.readTree(allowed.body()).get("code").asText()).isEqualTo("0");
    }

    @Test
    void tokenRefreshLogoutAndPasswordHistoryAreEnforced() throws Exception {
        CaptchaPair captcha = fetchCaptcha();
        JsonNode loginData = MAPPER.readTree(login("alice", USER_PASSWORD, captcha.id(), captcha.code()).body())
                .get("data");
        String accessToken = loginData.get("accessToken").asText();
        String refreshToken = loginData.get("refreshToken").asText();

        HttpResponse<String> refreshed = postJson("/api/v1/auth/refresh",
                Map.of("refreshToken", refreshToken), null);
        assertThat(refreshed.statusCode()).isEqualTo(200);
        JsonNode refreshJson = MAPPER.readTree(refreshed.body());
        assertThat(refreshJson.get("code").asText()).isEqualTo("0");
        assertThat(refreshJson.get("data").get("accessToken").asText()).isNotBlank();

        HttpResponse<String> wrongType = postJson("/api/v1/auth/refresh",
                Map.of("refreshToken", accessToken), null);
        assertThat(wrongType.statusCode()).isEqualTo(401);
        assertThat(MAPPER.readTree(wrongType.body()).get("code").asText()).isEqualTo("70002");

        HttpResponse<String> logout = postJson("/api/v1/auth/logout", Map.of(), accessToken);
        assertThat(logout.statusCode()).isEqualTo(200);
        HttpResponse<String> afterLogout = getWithToken("/api/v1/platform/profile", accessToken);
        assertThat(afterLogout.statusCode()).isEqualTo(401);
        assertThat(MAPPER.readTree(afterLogout.body()).get("code").asText()).isEqualTo("70002");

        // Password change: fresh token
        CaptchaPair c2 = fetchCaptcha();
        String freshToken = MAPPER.readTree(login("alice", USER_PASSWORD, c2.id(), c2.code()).body())
                .get("data").get("accessToken").asText();
        HttpResponse<String> wrongOld = postJson("/api/v1/auth/password",
                Map.of("oldPassword", "WrongOld123", "newPassword", "NewPassw0rd!"), freshToken);
        assertThat(wrongOld.statusCode()).isEqualTo(401);

        HttpResponse<String> weakNew = postJson("/api/v1/auth/password",
                Map.of("oldPassword", USER_PASSWORD, "newPassword", "weak"), freshToken);
        assertThat(weakNew.statusCode()).isEqualTo(400);
        assertThat(MAPPER.readTree(weakNew.body()).get("code").asText()).isEqualTo("10001");

        HttpResponse<String> changed = postJson("/api/v1/auth/password",
                Map.of("oldPassword", USER_PASSWORD, "newPassword", "NewPassw0rd!"), freshToken);
        assertThat(changed.statusCode()).isEqualTo(200);

        CaptchaPair c3 = fetchCaptcha();
        HttpResponse<String> oldLogin = login("alice", USER_PASSWORD, c3.id(), c3.code());
        assertThat(oldLogin.statusCode()).isEqualTo(401);
        CaptchaPair c4 = fetchCaptcha();
        HttpResponse<String> newLogin = login("alice", "NewPassw0rd!", c4.id(), c4.code());
        assertThat(newLogin.statusCode()).isEqualTo(200);

        String newToken = MAPPER.readTree(newLogin.body()).get("data").get("accessToken").asText();
        HttpResponse<String> reuse = postJson("/api/v1/auth/password",
                Map.of("oldPassword", "NewPassw0rd!", "newPassword", USER_PASSWORD), newToken);
        assertThat(reuse.statusCode()).isEqualTo(400);
        assertThat(MAPPER.readTree(reuse.body()).get("code").asText()).isEqualTo("70005");
    }

    private void seedUsers() throws Exception {
        String adminHash = passwordEncoder.encode(ADMIN_PASSWORD);
        String userHash = passwordEncoder.encode(USER_PASSWORD);
        String bobHash = passwordEncoder.encode("BobPass123!");
        exec("INSERT INTO sys_users (USERID, ORGID, USERNAME, PASSWORD, STATUS, ADMINFLAG, ERRORTIMES, EFFECTFLAG) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)", "admin", "ORG-ROOT", "Admin", adminHash, 1, "S", 0, "E");
        exec("INSERT INTO sys_users (USERID, ORGID, USERNAME, PASSWORD, STATUS, ADMINFLAG, ERRORTIMES, EFFECTFLAG) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)", "alice", "ORG-1", "Alice", userHash, 1, "N", 0, "E");
        exec("INSERT INTO sys_users (USERID, ORGID, USERNAME, PASSWORD, STATUS, ADMINFLAG, ERRORTIMES, EFFECTFLAG) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)", "bob", "ORG-2", "Bob", bobHash, 1, "N", 0, "E");
    }

    private void seedMenus() throws Exception {
        insertModule("m1", "风险管理", null, "GD-ZHFX", "directory", 1, "risk:menu:m1", "E", "E");
        insertModule("m2", "数据源管理", "m1", "GD-ZHFX", "module", 2, "datamid:datasource:view", "E", "E");
        insertModule("m3", "平台日期", null, "TICM-ZT", "module", 1, "platform:bizdate:update", "E", "E");
        insertModule("m4", "平台日期子页", "m3", "TICM-ZT", "module", 2, null, "E", "E");
        insertModule("m5", "停用菜单", null, "GD-ZHFX", "module", 3, "stale:inactive:view", "D", "E");
        exec("INSERT INTO tm_module_btn (MODULEID, BTNKEY, BTNNM, PERMITTAG, TM_FLAG, EFFECTFLAG) "
                + "VALUES (?, ?, ?, ?, ?, ?)", "m2", "add", "新增", "datamid:datasource:create", "E", "E");
        exec("INSERT INTO tm_module_btn (MODULEID, BTNKEY, BTNNM, PERMITTAG, TM_FLAG, EFFECTFLAG) "
                + "VALUES (?, ?, ?, ?, ?, ?)", "m3", "run", "跑批", "platform:bizdate:advance", "E", "E");

        exec("INSERT INTO tm_sys_role (ROLEID, ROLENAME, TMFLAG, EFFECTFLAG) VALUES (?, ?, ?, ?)",
                "R_VIEW", "只读角色", "E", "E");
        exec("INSERT INTO tm_sys_userrole (USERID, ROLEID, EFFECTFLAG) VALUES (?, ?, ?)",
                "alice", "R_VIEW", "E");
        exec("INSERT INTO tm_role_module_permit (ROLEID, MODULEID) VALUES (?, ?)", "R_VIEW", "m1");
        exec("INSERT INTO tm_role_module_permit (ROLEID, MODULEID) VALUES (?, ?)", "R_VIEW", "m2");
        exec("INSERT INTO tm_role_btn_permit (ROLEID, MODULEID, BTNKEY) VALUES (?, ?, ?)",
                "R_VIEW", "m2", "add");
    }

    private void insertModule(String moduleId, String name, String parentId, String sysId,
                              String moduleType, int order, String permissionTag,
                              String tmFlag, String effectFlag) throws Exception {
        exec("INSERT INTO tm_module (MODULEID, MODULENAME, FUMODULEID, SYSID, MODULETYPE, ORDE, PERMITTAG, "
                        + "TM_FLAG, EFFECTFLAG, SHOWFLAG) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                moduleId, name, parentId, sysId, moduleType, order, permissionTag, tmFlag, effectFlag, "Y");
    }

    private CaptchaPair fetchCaptcha() throws Exception {
        HttpResponse<String> response = get("/api/v1/auth/captcha", null);
        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode data = MAPPER.readTree(response.body()).get("data");
        String id = data.get("captchaId").asText();
        assertThat(id).isNotBlank();
        assertThat(data.get("imageBase64").asText()).startsWith("data:image/png;base64,");
        assertThat(data.get("expiresInSeconds").asLong()).isEqualTo(120L);
        Map<String, Object> row = querySingleRow(
                "SELECT captcha_value FROM sys_captcha_code WHERE id = ?", id);
        assertThat(row).isNotNull();
        return new CaptchaPair(id, String.valueOf(row.get("captcha_value")));
    }

    private HttpResponse<String> login(String username, String password, String captchaId,
                                       String captchaCode) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("username", username);
        body.put("password", password);
        body.put("captchaId", captchaId);
        body.put("captchaCode", captchaCode);
        return postJson("/api/v1/auth/login", body, null);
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

    private HttpResponse<String> getWithToken(String path, String token) throws Exception {
        return get(path, token);
    }

    private String baseUrl() {
        return "http://localhost:" + port;
    }

    private static List<String> textValues(JsonNode array) {
        java.util.ArrayList<String> values = new java.util.ArrayList<>();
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

    private static Map<String, Object> querySingleRow(String sql, Object... params) throws Exception {
        try (Connection conn = DriverManager.getConnection(JDBC_URL, "sa", "");
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                Map<String, Object> row = new LinkedHashMap<>();
                int count = rs.getMetaData().getColumnCount();
                for (int i = 1; i <= count; i++) {
                    row.put(rs.getMetaData().getColumnLabel(i).toLowerCase(), rs.getObject(i));
                }
                return row;
            }
        }
    }

    private record CaptchaPair(String id, String code) {
    }

    @TestConfiguration
    static class AdminEndpointConfig {

        @Bean
        AdminOnlyController adminOnlyController() {
            return new AdminOnlyController();
        }
    }

    @RestController
    static class AdminOnlyController {

        @GetMapping("/api/v1/test/admin-only")
        @PreAuthorize("hasRole('ADMIN')")
        public ResponseEntity<Map<String, Object>> adminOnly() {
            return ResponseEntity.status(HttpStatus.OK).body(Map.of("code", "0", "message", "OK"));
        }
    }
}
