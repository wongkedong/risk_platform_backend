package com.jxrisk.app.features.stresstest.guard;

import com.jxrisk.ext.api.DashboardWidgetExt;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Dashboard widget contribution exposing the stress-test overview card (latest task state
 * and worst-shocked portfolio). Registered only while {@code features.stresstest.enabled}
 * is active.
 */
@Component
@ConditionalOnProperty(name = "features.stresstest.enabled", havingValue = "true", matchIfMissing = true)
public class StressTestDashboardWidget implements DashboardWidgetExt {

    public static final String WIDGET_ID = "stresstest-summary";

    @Override
    public String widgetId() {
        return WIDGET_ID;
    }

    @Override
    public String title() {
        return "压测概览";
    }

    @Override
    public int order() {
        return 30;
    }

    @Override
    public Map<String, Object> dataBinding() {
        Map<String, Object> binding = new LinkedHashMap<>();
        binding.put("module", "stresstest");
        binding.put("endpoint", "/api/v1/stresstest/tasks");
        binding.put("latestTaskEndpoint", "/api/v1/stresstest/tasks?page=1&pageSize=1");
        binding.put("summaryEndpoint", "/api/v1/stresstest/tasks");
        binding.put("resultsEndpoint", "/api/v1/stresstest/results");
        return binding;
    }

    @Override
    public boolean enabled() {
        return true;
    }
}
