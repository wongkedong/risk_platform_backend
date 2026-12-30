package com.jxrisk.app;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxdatamid.plugin.dialect.clickhouse.ClickHouseCollapseWriter;
import com.jxdatamid.spi.dialect.DataSourceDialectSpi;
import com.jxrisk.app.features.fivelevel.FiveLevelController;
import com.jxrisk.app.features.fivelevel.FiveLevelDeleteGuard;
import com.jxrisk.app.features.fivelevel.FiveLevelModuleConfiguration;
import com.jxrisk.app.features.integration.IntegrationModuleConfiguration;
import com.jxrisk.app.features.masterdata.MasterDataModuleConfiguration;
import com.jxrisk.app.features.monitoring.MonitoringModuleConfiguration;
import com.jxrisk.app.features.performance.PerformanceModuleConfiguration;
import com.jxrisk.app.features.performance.attribution.AttributionController;
import com.jxrisk.app.features.performance.group.CompetitionGroupController;
import com.jxrisk.app.features.performance.guard.PerformanceDeleteGuard;
import com.jxrisk.app.features.performance.report.ReportController;
import com.jxrisk.app.features.performance.scale.ScaleConfigController;
import com.jxrisk.app.features.performance.winrate.WinRateController;
import com.jxrisk.app.features.stresstest.StressTestModuleConfiguration;
import com.jxrisk.app.features.stresstest.config.StressConfigController;
import com.jxrisk.app.features.stresstest.guard.StressTestDeleteGuard;
import com.jxrisk.app.features.stresstest.result.StressResultController;
import com.jxrisk.app.features.stresstest.task.StressTaskController;
import com.jxrisk.app.features.threelist.ThreeListController;
import com.jxrisk.app.features.threelist.ThreeListDeleteGuard;
import com.jxrisk.app.features.threelist.ThreeListModuleConfiguration;
import com.jxrisk.app.platform.auth.JwtTokenProvider;
import com.jxrisk.ext.api.DashboardWidgetExt;
import com.jxrisk.ext.api.EntityDeleteGuardExt;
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
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Phase 4A Task 4 dual-edition assembly verification. Starts the real Spring context
 * under lite (3 slices) and full (7 slices) presets and asserts disabled slices leave
 * zero controllers, delete guards, dashboard widgets, routes or capability entries.
 */
class DualEditionAssemblyTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String RANDOM = UUID.randomUUID().toString().replace("-", "");
    private static final String JDBC_URL =
            "jdbc:h2:mem:dual_edition_" + RANDOM + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final String CK_JDBC_URL =
            "jdbc:h2:mem:dual_edition_ck_" + RANDOM + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
    private static final String API_SECRET = "dual-edition-test-secret-0123456789";
    private static final List<String> PERMISSIONS = List.of("platform:capabilities:view");

    private static final Set<String> ENABLED_SLICES = Set.of("masterdata", "monitoring", "integration");
    private static final Set<String> DISABLED_SLICES = Set.of("fivelevel", "threelist", "performance", "stresstest");
    private static final Set<String> DISABLED_PREFIXES = Set.of(
            "/api/v1/fivelevel", "/api/v1/threelist", "/api/v1/performance", "/api/v1/stresstest");
    private static final Set<String> DISABLED_WIDGET_IDS = Set.of(
            "fivelevel-summary", "threelist-summary", "performance-summary", "stresstest-summary");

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
                    return DataSourceDialectSpi.BatchWriteResult.success(1L, 0L, 0L);
                }
            };
        }
    }

    @Nested
    @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
            properties = {
                    "features.masterdata.enabled=true",
                    "features.monitoring.enabled=true",
                    "features.integration.enabled=true",
                    "features.fivelevel.enabled=false",
                    "features.threelist.enabled=false",
                    "features.performance.enabled=false",
                    "features.stresstest.enabled=false"
            })
    @Import(ClickHouseTestConfig.class)
    class LiteEditionContextTest {

        @DynamicPropertySource
        static void registerProperties(DynamicPropertyRegistry registry) {
            applyBaseProperties(registry);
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
        void t4a_4_02_liteEditionOnlyAssemblesThreeSlicesAndLeavesNoResiduals() throws Exception {
            assertThat(applicationContext.getBeansOfType(MasterDataModuleConfiguration.class)).isNotEmpty();
            assertThat(applicationContext.getBeansOfType(MonitoringModuleConfiguration.class)).isNotEmpty();
            assertThat(applicationContext.getBeansOfType(IntegrationModuleConfiguration.class)).isNotEmpty();

            assertThat(applicationContext.getBeansOfType(FiveLevelModuleConfiguration.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(ThreeListModuleConfiguration.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(PerformanceModuleConfiguration.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(StressTestModuleConfiguration.class)).isEmpty();

            assertDisabledControllersAbsent();
            assertDisabledGuardsAbsent();
            assertDisabledWidgetsAbsent();
            assertDisabledRoutesAbsent();
            assertEnabledRoutesPresent();

            List<String> moduleIds = fetchCapabilityModuleIds();
            assertThat(moduleIds).containsAll(ENABLED_SLICES);
            assertThat(moduleIds).doesNotContainAnyElementsOf(DISABLED_SLICES);
        }

        private void assertDisabledControllersAbsent() {
            assertThat(applicationContext.getBeansOfType(FiveLevelController.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(ThreeListController.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(ScaleConfigController.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(CompetitionGroupController.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(WinRateController.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(AttributionController.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(ReportController.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(StressConfigController.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(StressTaskController.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(StressResultController.class)).isEmpty();
        }

        private void assertDisabledGuardsAbsent() {
            assertThat(applicationContext.getBeansOfType(FiveLevelDeleteGuard.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(ThreeListDeleteGuard.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(PerformanceDeleteGuard.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(StressTestDeleteGuard.class)).isEmpty();
            assertThat(applicationContext.getBeansOfType(EntityDeleteGuardExt.class).keySet())
                    .noneMatch(name -> name.toLowerCase().contains("fivelevel")
                            || name.toLowerCase().contains("threelist")
                            || name.toLowerCase().contains("performance")
                            || name.toLowerCase().contains("stresstest"));
        }

        private void assertDisabledWidgetsAbsent() {
            Set<String> widgetIds = dashboardWidgets.stream()
                    .map(DashboardWidgetExt::widgetId)
                    .collect(Collectors.toSet());
            assertThat(widgetIds).doesNotContainAnyElementsOf(DISABLED_WIDGET_IDS);
            assertThat(widgetIds).contains("monitoring-overview", "dq-health");
        }

        private void assertDisabledRoutesAbsent() {
            List<String> patterns = routePatterns();
            assertThat(patterns).noneMatch(pattern -> DISABLED_PREFIXES.stream()
                    .anyMatch(pattern::startsWith));
        }

        private void assertEnabledRoutesPresent() {
            List<String> patterns = routePatterns();
            assertThat(patterns).anyMatch(pattern -> pattern.startsWith("/api/v1/md"));
            assertThat(patterns).anyMatch(pattern -> pattern.startsWith("/api/v1/monitoring"));
            assertThat(patterns).anyMatch(pattern -> pattern.startsWith("/api/v1/integration"));
        }

        private List<String> routePatterns() {
            return handlerMapping.getHandlerMethods().keySet().stream()
                    .flatMap(info -> info.getPatternValues().stream())
                    .toList();
        }

        private List<String> fetchCapabilityModuleIds() throws Exception {
            String token = jwtTokenProvider.generateAccessToken("alice", "ORG-ROOT", "N", PERMISSIONS);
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
            List<String> ids = new java.util.ArrayList<>();
            modules.forEach(module -> ids.add(module.get("moduleId").asText()));
            return ids;
        }
    }

    @Nested
    @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
            properties = {
                    "features.masterdata.enabled=true",
                    "features.monitoring.enabled=true",
                    "features.integration.enabled=true",
                    "features.fivelevel.enabled=true",
                    "features.threelist.enabled=true",
                    "features.performance.enabled=true",
                    "features.stresstest.enabled=true"
            })
    @Import(ClickHouseTestConfig.class)
    class FullEditionContextTest {

        @DynamicPropertySource
        static void registerProperties(DynamicPropertyRegistry registry) {
            applyBaseProperties(registry);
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
        void t4a_4_02_fullEditionAssemblesAllSevenSlices() throws Exception {
            assertThat(applicationContext.getBeansOfType(MasterDataModuleConfiguration.class)).isNotEmpty();
            assertThat(applicationContext.getBeansOfType(MonitoringModuleConfiguration.class)).isNotEmpty();
            assertThat(applicationContext.getBeansOfType(IntegrationModuleConfiguration.class)).isNotEmpty();
            assertThat(applicationContext.getBeansOfType(FiveLevelModuleConfiguration.class)).isNotEmpty();
            assertThat(applicationContext.getBeansOfType(ThreeListModuleConfiguration.class)).isNotEmpty();
            assertThat(applicationContext.getBeansOfType(PerformanceModuleConfiguration.class)).isNotEmpty();
            assertThat(applicationContext.getBeansOfType(StressTestModuleConfiguration.class)).isNotEmpty();

            assertThat(applicationContext.getBeansOfType(FiveLevelController.class)).isNotEmpty();
            assertThat(applicationContext.getBeansOfType(ThreeListController.class)).isNotEmpty();
            assertThat(applicationContext.getBeansOfType(ScaleConfigController.class)).isNotEmpty();
            assertThat(applicationContext.getBeansOfType(CompetitionGroupController.class)).isNotEmpty();
            assertThat(applicationContext.getBeansOfType(WinRateController.class)).isNotEmpty();
            assertThat(applicationContext.getBeansOfType(AttributionController.class)).isNotEmpty();
            assertThat(applicationContext.getBeansOfType(ReportController.class)).isNotEmpty();
            assertThat(applicationContext.getBeansOfType(StressConfigController.class)).isNotEmpty();
            assertThat(applicationContext.getBeansOfType(StressTaskController.class)).isNotEmpty();
            assertThat(applicationContext.getBeansOfType(StressResultController.class)).isNotEmpty();

            assertThat(applicationContext.getBeansOfType(FiveLevelDeleteGuard.class)).isNotEmpty();
            assertThat(applicationContext.getBeansOfType(ThreeListDeleteGuard.class)).isNotEmpty();
            assertThat(applicationContext.getBeansOfType(PerformanceDeleteGuard.class)).isNotEmpty();
            assertThat(applicationContext.getBeansOfType(StressTestDeleteGuard.class)).isNotEmpty();

            Set<String> widgetIds = dashboardWidgets.stream()
                    .map(DashboardWidgetExt::widgetId)
                    .collect(Collectors.toSet());
            assertThat(widgetIds).containsAll(DISABLED_WIDGET_IDS);
            assertThat(widgetIds).contains("monitoring-overview", "dq-health");

            List<String> patterns = handlerMapping.getHandlerMethods().keySet().stream()
                    .flatMap(info -> info.getPatternValues().stream())
                    .toList();
            for (String prefix : DISABLED_PREFIXES) {
                assertThat(patterns).anyMatch(pattern -> pattern.startsWith(prefix));
            }

            String token = jwtTokenProvider.generateAccessToken("alice", "ORG-ROOT", "N", PERMISSIONS);
            HttpRequest request = HttpRequest.newBuilder(
                            URI.create("http://localhost:" + port + "/api/v1/platform/capabilities"))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + token)
                    .GET().build();
            HttpResponse<String> response = HttpClient.newHttpClient()
                    .send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
            JsonNode modules = MAPPER.readTree(response.body()).get("data").get("modules");
            List<String> ids = new java.util.ArrayList<>();
            modules.forEach(module -> ids.add(module.get("moduleId").asText()));
            assertThat(ids).containsAll(ENABLED_SLICES);
            assertThat(ids).containsAll(DISABLED_SLICES);
        }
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
        registry.add("jxdatamid.plugin-dir", () -> "./target/dual-edition-test-empty-plugins");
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
            throw new IllegalStateException("Failed to initialize dual edition test database", ex);
        }
    }

    private static List<String> migrationStatements(String resource) throws Exception {
        String script;
        try (var in = DualEditionAssemblyTest.class.getResourceAsStream(resource)) {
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
