package com.jxrisk.app.features.threelist;

import com.jxrisk.ext.api.DashboardWidgetExt;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Dashboard widget contribution exposing the three-list summary card.
 */
@Component
@ConditionalOnProperty(name = "features.threelist.enabled", havingValue = "true", matchIfMissing = true)
public class ThreeListDashboardWidget implements DashboardWidgetExt {

    public static final String WIDGET_ID = "threelist-summary";

    @Override
    public String widgetId() {
        return WIDGET_ID;
    }

    @Override
    public String title() {
        return "三单汇总";
    }

    @Override
    public int order() {
        return 30;
    }

    @Override
    public Map<String, Object> dataBinding() {
        Map<String, Object> binding = new LinkedHashMap<>();
        binding.put("module", "threelist");
        binding.put("endpoint", "/api/v1/threelist/summary");
        return binding;
    }

    @Override
    public boolean enabled() {
        return true;
    }
}
