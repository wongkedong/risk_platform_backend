package com.jxrisk.app.features.fivelevel;

import com.jxrisk.ext.api.DashboardWidgetExt;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Dashboard widget contribution exposing the five-level classification summary card.
 */
@Component
@ConditionalOnProperty(name = "features.fivelevel.enabled", havingValue = "true", matchIfMissing = true)
public class FiveLevelDashboardWidget implements DashboardWidgetExt {

    public static final String WIDGET_ID = "fivelevel-summary";

    @Override
    public String widgetId() {
        return WIDGET_ID;
    }

    @Override
    public String title() {
        return "五级分类汇总";
    }

    @Override
    public int order() {
        return 20;
    }

    @Override
    public Map<String, Object> dataBinding() {
        Map<String, Object> binding = new LinkedHashMap<>();
        binding.put("module", "fivelevel");
        binding.put("endpoint", "/api/v1/fivelevel/classifications");
        return binding;
    }

    @Override
    public boolean enabled() {
        return true;
    }
}
