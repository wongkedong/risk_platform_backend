package com.jxrisk.app.features.stresstest;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxdatamid.plugin.dialect.clickhouse.ClickHouseCollapseWriter;
import com.jxdatamid.spi.dialect.DataSourceDialectSpi;
import com.jxrisk.app.features.stresstest.config.FactorPresetRepository;
import com.jxrisk.app.features.stresstest.config.LiquidityCoeffRepository;
import com.jxrisk.app.features.stresstest.config.ScenarioRepository;
import com.jxrisk.app.features.stresstest.config.StressConfigController;
import com.jxrisk.app.features.stresstest.config.StressConfigService;
import com.jxrisk.app.features.stresstest.config.TemplateRepository;
import com.jxrisk.app.features.stresstest.engine.FinRemoteStressEngine;
import com.jxrisk.app.features.stresstest.engine.LocalDeterministicStressEngine;
import com.jxrisk.app.features.stresstest.engine.RiskFactorCalcService;
import com.jxrisk.app.features.stresstest.engine.StressEngineRouter;
import com.jxrisk.app.features.stresstest.engine.StressExecutionEngine;
import com.jxrisk.app.features.stresstest.guard.StressTestDashboardWidget;
import com.jxrisk.app.features.stresstest.guard.StressTestDeleteGuard;
import com.jxrisk.app.features.stresstest.result.LiquidityRiskRepository;
import com.jxrisk.app.features.stresstest.result.StressResultController;
import com.jxrisk.app.features.stresstest.result.StressResultRepository;
import com.jxrisk.app.features.stresstest.result.StressResultService;
import com.jxrisk.app.features.stresstest.task.StressTaskController;
import com.jxrisk.app.features.stresstest.task.StressTaskRepository;
import com.jxrisk.app.features.stresstest.task.StressTaskService;
import com.jxrisk.app.platform.auth.JwtTokenProvider;
import com.jxrisk.ext.api.DashboardWidgetExt;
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
 * Phase 3D Task 4 slice toggle verification: with {@code features.stresstest.enabled=false}
 * every stress-test bean (module descriptor, config/engine/task/result services,
 * repositories and controllers, delete guard and dashboard widget) and route must be
 * absent, and the capabilities endpoint must not expose the {@code stresstest} module.
 */
class StressTestToggleTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String RANDOM = UUID.randomUUID().toString().replace("-", "");
    private static final String JDBC_URL =
            "jdbc:h2:mem:stresstest_toggle_" + RANDOM + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final String CK_JDBC_URL =
            "jdbc:h2:mem:stresstest_toggle_ck_" + RANDOM + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final String API_SECRET = "stresstest-toggle-test-secret";
    private static final List<String> PERMISSIONS = List.of(
            "stresstest:config:view", "stresstest:task:view", "stresstest:result:view");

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
            properties = "features.stresstest.enabled=false")
    @Import(ClickHouseTestConfig.class)
    class StressTestDisabledContextTest {

        @DynamicPropertySource
        static void registerDisabledProperties(DynamicPropertyRegistry registry) {
            applyBaseProperties(registry);
            registry.add("features.stresstest.enabled", () -> "false");
        }

        @LocalServerPort
        private int port;

        @Autowired
        private ApplicationContext applicationContext;

        @Autowired
        private JwtTokenProvider jwtTokenProvider;

        @Autowired
        private List<DashboardWidgetExt> dashboardWidgets;

        @Autowired
        @Qualifier("requestMappingHandlerMapping")
        private RequestMappingHandlerMapping handlerMapping;

        @Test
        void t3d_4_02_disabledContextDoesNotRegisterStresstestBeansRoutesGuardOrWidget() throws Exception {
            assertThat(applicationContext.getBeansOfType(StressTestModuleConfiguration.class)).isEmpty();

            assertThat(applicationContext.getBeansOfType(ScenarioRepository.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(TemplateRepository.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(LiquidityCoeffRepository.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(FactorPresetRepository.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(StressConfigService.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(StressConfigController.class)).isEmpty();

            assertThat(applicationContext.getBeansOfType(StressExecutionEngine.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(StressEngineRouter.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(LocalDeterministicStressEngine.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(FinRemoteStressEngine.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(RiskFactorCalcService.class)).isEmpty();

            assertThat(applicationContext.getBeansOfType(StressTaskRepository.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(StressTaskService.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(StressTaskController.class)).isEmpty();

            assertThat(applicationContext.getBeansOfType(StressResultRepository.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(LiquidityRiskRepository.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(StressResultService.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(StressResultController.class)).isEmpty();

            assertThat(applicationContext.getBeansOfType(StressTestDeleteGuard.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(StressTestDashboardWidget.class)).isEmpty();
            assertThat(dashboardWidgets)
                    .noneMatch(widget -> widget instanceof StressTestDashboardWidget
                            || StressTestDashboardWidget.WIDGET_ID.equals(widget.widgetId()));

            List<String> patterns = handlerMapping.getHandlerMethods().keySet().stream()
                    .flatMap(info -> info.getPatternValues().stream())
                    .toList();
            assertThat(patterns).noneMatch(pattern -> pattern.startsWith("/api/v1/stresstest"));

            String token = jwtTokenProvider.generateAccessToken(
                    "alice", "ORG-ROOT", "N", PERMISSIONS);
            HttpRequest request = HttpRequest.newBuilder(
                            URI.create("http://localhost:" + port + "/api/v1/platform/capabilities"))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + token)
                    .GET().build();
            HttpResponse<String> response = HttpClient.newHttpClient()
                    .send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
            JsonNode modules = MAPPER.readTree(response.body()).get("data").get("modules");
            assertThat(modules.isArray()).isTrue();
            assertThat(modules.size()).isPositive();
            boolean hasStressTest = false;
            for (JsonNode module : modules) {
                if ("stresstest".equals(module.get("moduleId").asText())) {
                    hasStressTest = true;
                }
            }
            assertThat(hasStressTest).isFalse();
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
        registry.add("jxdatamid.plugin-dir", () -> "./target/stresstest-toggle-test-empty-plugins");
    }

    private static void initializeMySqlDatabase() {
        try (Connection conn = DriverManager.getConnection(JDBC_URL, "sa", "");
             Statement st = conn.createStatement()) {
            for (String ddl : migrationStatements("/db/migration/V1_0_0__init_jx_acl_tables.sql")) {
                st.execute(ddl);
            }
            for (String ddl : migrationStatements("/db/migration/V3_4_0__init_stresstest_tables.sql")) {
                st.execute(ddl);
            }
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize stress-test toggle MySQL test database", ex);
        }
    }

    private static List<String> migrationStatements(String resource) throws Exception {
        String script;
        try (var in = StressTestToggleTest.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("migration script missing: " + resource);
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
