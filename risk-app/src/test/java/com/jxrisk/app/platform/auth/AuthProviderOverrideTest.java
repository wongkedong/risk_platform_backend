package com.jxrisk.app.platform.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxrisk.ext.api.AuthProviderExt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AuthProviderOverrideTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String JDBC_URL = "jdbc:h2:mem:auth_ext_"
            + UUID.randomUUID().toString().replace("-", "") + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final AtomicInteger CUSTOM_CALLS = new AtomicInteger();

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

    @MockitoSpyBean
    private DefaultDbAuthProvider defaultDbAuthProvider;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3)).build();

    @BeforeEach
    void setUp() {
        CUSTOM_CALLS.set(0);
    }

    @Test
    void t2_1_05_primaryCustomAuthProviderOverridesDefaultDbProvider() throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("username", "any-user");
        body.put("password", "any-password");
        body.put("captchaId", "ignored");
        body.put("captchaCode", "ignored");
        HttpResponse<String> login = postJson("/api/v1/auth/login", body, null);
        assertThat(login.statusCode()).isEqualTo(200);
        JsonNode loginJson = MAPPER.readTree(login.body());
        assertThat(loginJson.get("code").asText()).isEqualTo("0");
        String accessToken = loginJson.get("data").get("accessToken").asText();
        assertThat(accessToken).isNotBlank();
        assertThat(CUSTOM_CALLS.get()).isEqualTo(1);
        Mockito.verifyNoInteractions(defaultDbAuthProvider);

        HttpResponse<String> profile = get("/api/v1/platform/profile", accessToken);
        assertThat(profile.statusCode()).isEqualTo(200);
        JsonNode data = MAPPER.readTree(profile.body()).get("data");
        assertThat(data.get("user").get("userId").asText()).isEqualTo("sso-user");
        assertThat(data.get("roles").size()).isEqualTo(0);
        assertThat(data.get("permissions").toString()).contains("custom:perm:view");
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

    @TestConfiguration
    static class CustomAuthConfig {

        @Bean
        @Primary
        AuthProviderExt customAuthProvider() {
            return new AuthProviderExt() {
                @Override
                public String providerId() {
                    return "custom-sso";
                }

                @Override
                public AuthenticatedUser authenticate(AuthCredentials credentials) {
                    CUSTOM_CALLS.incrementAndGet();
                    return new AuthenticatedUser("sso-user", "ORG-SSO",
                            List.of("SSO_ROLE"), List.of("custom:perm:view"));
                }
            };
        }
    }
}
