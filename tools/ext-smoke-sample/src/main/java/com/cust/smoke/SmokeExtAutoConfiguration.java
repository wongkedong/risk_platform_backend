package com.cust.smoke;

import com.jxrisk.ext.api.DashboardWidgetExt;
import com.jxrisk.ext.api.FeatureModuleDescriptor;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

import java.util.List;
import java.util.Map;

/**
 * Customer extension auto-configuration discovered through
 * {@code META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports}.
 * It contributes the customer feature module descriptor, overrides the dashboard widget
 * extension point and mounts the customer-specific smoke ping endpoint without touching
 * the main application code.
 */
@AutoConfiguration
public class SmokeExtAutoConfiguration {

    public static final String MODULE_ID = "cust-smoke";

    @Bean
    public FeatureModuleDescriptor custSmokeFeatureModuleDescriptor() {
        return new FeatureModuleDescriptor(
                MODULE_ID,
                "Customer Smoke Extension",
                "1.0.0",
                List.of("platform-core", "risk-ext-api"),
                true);
    }

    @Bean
    public DashboardWidgetExt custSmokeDashboardWidgetExt() {
        return new DashboardWidgetExt() {
            @Override
            public String widgetId() {
                return "cust-smoke-overview";
            }

            @Override
            public String title() {
                return "客户外挂冒烟看板";
            }

            @Override
            public int order() {
                return 1;
            }

            @Override
            public Map<String, Object> dataBinding() {
                return Map.of("moduleId", MODULE_ID, "endpoint", "/api/v1/ext/smoke/ping");
            }
        };
    }

    @Bean
    public SmokePingController custSmokePingController() {
        return new SmokePingController();
    }
}
