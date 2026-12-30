package com.jxrisk.app.features.performance;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxdatamid.plugin.dialect.clickhouse.ClickHouseCollapseWriter;
import com.jxdatamid.spi.dialect.DataSourceDialectSpi;
import com.jxrisk.app.features.performance.attribution.AttributionController;
import com.jxrisk.app.features.performance.attribution.AttributionRepository;
import com.jxrisk.app.features.performance.attribution.AttributionService;
import com.jxrisk.app.features.performance.attribution.CampisiMappingRepository;
import com.jxrisk.app.features.performance.group.CompetitionGroupController;
import com.jxrisk.app.features.performance.group.CompetitionGroupRepository;
import com.jxrisk.app.features.performance.group.CompetitionGroupService;
import com.jxrisk.app.features.performance.guard.PerformanceDashboardWidget;
import com.jxrisk.app.features.performance.guard.PerformanceDeleteGuard;
import com.jxrisk.app.features.performance.report.ReportCardRepository;
import com.jxrisk.app.features.performance.report.ReportController;
import com.jxrisk.app.features.performance.report.ReportHistoryRepository;
import com.jxrisk.app.features.performance.report.ReportPanelRepository;
import com.jxrisk.app.features.performance.report.ReportService;
import com.jxrisk.app.features.performance.report.ReportTemplateRepository;
import com.jxrisk.app.features.performance.scale.ScaleConfigController;
import com.jxrisk.app.features.performance.scale.ScaleConfigRepository;
import com.jxrisk.app.features.performance.scale.ScaleConfigService;
import com.jxrisk.app.features.performance.winrate.WinRateController;
import com.jxrisk.app.features.performance.winrate.WinRateRepository;
import com.jxrisk.app.features.performance.winrate.WinRateService;
import com.jxrisk.app.platform.auth.JwtTokenProvider;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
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
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Phase 3C slice toggle verification: when {@code features.performance.enabled=false},
 * every performance bean (module descriptor, controllers, services, repositories,
 * delete guard and dashboard widget) and route must be absent, and the capabilities
 * endpoint must not expose the {@code performance} module.
 */
class PerformanceToggleTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String RANDOM = UUID.randomUUID().toString().replace("-", "");
    private static final String JDBC_URL =
            "jdbc:h2:mem:performance_toggle_" + RANDOM + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final String CK_JDBC_URL =
            "jdbc:h2:mem:performance_toggle_ck_" + RANDOM + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final String API_SECRET = "performance-toggle-test-secret";
    private static final List<String> PERMISSIONS = List.of("performance:report:view",
            "performance:winrate:view", "performance:attribution:view", "performance:group:view");

    static {
        initializeMySqlDatabase();
    }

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

    @Nested
    @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
            properties = "features.performance.enabled=false")
    @Import(ClickHouseTestConfig.class)
    class PerformanceDisabledContextTest {

        @DynamicPropertySource
        static void registerDisabledProperties(DynamicPropertyRegistry registry) {
            applyBaseProperties(registry);
            registry.add("features.performance.enabled", () -> "false");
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
        void t3c_4_02_disabledContextDoesNotRegisterPerformanceBeansRoutesGuardOrWidget() throws Exception {
            assertThat(applicationContext.getBeansOfType(PerformanceModuleConfiguration.class)).isEmpty();

            assertThat(applicationContext.getBeansOfType(ScaleConfigRepository.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(ScaleConfigService.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(ScaleConfigController.class)).isEmpty();

            assertThat(applicationContext.getBeansOfType(CompetitionGroupRepository.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(CompetitionGroupService.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(CompetitionGroupController.class)).isEmpty();

            assertThat(applicationContext.getBeansOfType(WinRateRepository.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(WinRateService.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(WinRateController.class)).isEmpty();

            assertThat(applicationContext.getBeansOfType(AttributionRepository.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(AttributionService.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(AttributionController.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(CampisiMappingRepository.class)).isEmpty();

            assertThat(applicationContext.getBeansOfType(ReportPanelRepository.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(ReportHistoryRepository.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(ReportCardRepository.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(ReportTemplateRepository.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(ReportService.class)).isEmpty();
            assertThat(applicationContext.getBeanNamesForType(ReportController.class)).isEmpty();

            assertThat(applicationContext.getBeansOfType(PerformanceDeleteGuard.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(PerformanceDashboardWidget.class)).isEmpty();

            List<String> patterns = handlerMapping.getHandlerMethods().keySet().stream()
                    .flatMap(info -> info.getPatternValues().stream())
                    .toList();
            assertThat(patterns).noneMatch(pattern -> pattern.startsWith("/api/v1/performance"));

            String disabledToken = jwtTokenProvider.generateAccessToken(
                    "alice", "ORG-ROOT", "N", PERMISSIONS);
            HttpRequest request = HttpRequest.newBuilder(
                            URI.create("http://localhost:" + disabledPort + "/api/v1/platform/capabilities"))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + disabledToken)
                    .GET().build();
            HttpResponse<String> response = HttpClient.newHttpClient()
                    .send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            assertThat(response.statusCode()).isEqualTo(200);
            JsonNode modules = MAPPER.readTree(response.body()).get("data").get("modules");
            assertThat(modules.isArray()).isTrue();
            assertThat(modules.size()).isPositive();
            boolean hasPerformance = false;
            for (JsonNode module : modules) {
                if ("performance".equals(module.get("moduleId").asText())) {
                    hasPerformance = true;
                }
            }
            assertThat(hasPerformance).isFalse();
        }
    }

    // ------------------------------------------------------------------ helpers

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
        registry.add("jxdatamid.plugin-dir", () -> "./target/performance-toggle-test-empty-plugins");
    }

    private static void initializeMySqlDatabase() {
        try (Connection conn = DriverManager.getConnection(JDBC_URL, "sa", "");
             Statement st = conn.createStatement()) {
            for (String ddl : migrationStatements()) {
                st.execute(ddl);
            }
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize performance toggle MySQL test database", ex);
        }
    }

    private static List<String> migrationStatements() throws Exception {
        String script;
        try (var in = PerformanceToggleTest.class.getResourceAsStream(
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
}
