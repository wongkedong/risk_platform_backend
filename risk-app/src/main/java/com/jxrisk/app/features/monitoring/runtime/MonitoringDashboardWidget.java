package com.jxrisk.app.features.monitoring.runtime;

import com.jxrisk.ext.api.DashboardWidgetExt;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Dashboard widget contribution exposing the monitoring overview card.
 */
@Component
@ConditionalOnProperty(name = "features.monitoring.enabled", havingValue = "true", matchIfMissing = true)
public class MonitoringDashboardWidget implements DashboardWidgetExt {

    public static final String WIDGET_ID = "monitoring-overview";

    @Override
    public String widgetId() {
        return WIDGET_ID;
    }

    @Override
    public String title() {
        return "风险监控概览";
    }

    @Override
    public int order() {
        return 10;
    }

    @Override
    public Map<String, Object> dataBinding() {
        Map<String, Object> binding = new LinkedHashMap<>();
        binding.put("module", "monitoring");
        binding.put("endpoint", "/api/v1/monitoring/runtime/overview/summary");
        binding.put("trendEndpoint", "/api/v1/monitoring/runtime/overview/trend");
        return binding;
    }

    @Override
    public boolean enabled() {
        return true;
    }
}
