package com.jxrisk.app.features.performance.guard;

import com.jxrisk.ext.api.DashboardWidgetExt;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Dashboard widget contribution exposing the performance overview card. Registered only
 * while {@code features.performance.enabled} is active.
 */
@Component
@ConditionalOnProperty(name = "features.performance.enabled", havingValue = "true", matchIfMissing = true)
public class PerformanceDashboardWidget implements DashboardWidgetExt {

    public static final String WIDGET_ID = "performance-summary";

    @Override
    public String widgetId() {
        return WIDGET_ID;
    }

    @Override
    public String title() {
        return "绩效概览";
    }

    @Override
    public int order() {
        return 20;
    }

    @Override
    public Map<String, Object> dataBinding() {
        Map<String, Object> binding = new LinkedHashMap<>();
        binding.put("module", "performance");
        binding.put("endpoint", "/api/v1/performance/reports/panels");
        binding.put("summaryEndpoint", "/api/v1/performance/winrate/summary");
        return binding;
    }

    @Override
    public boolean enabled() {
        return true;
    }
}
