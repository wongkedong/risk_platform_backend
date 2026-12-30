package com.jxrisk.app.platform.dq;

import com.jxrisk.ext.api.DashboardWidgetExt;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Home dashboard widget exposing the latest data quality health summary. The frontend
 * highlights the card in red when the latest run status is {@code FAILED}.
 */
@Component
public class DataQualityDashboardWidget implements DashboardWidgetExt {

    public static final String WIDGET_ID = "dq-health";

    @Override
    public String widgetId() {
        return WIDGET_ID;
    }

    @Override
    public String title() {
        return "数据质量健康度";
    }

    @Override
    public int order() {
        return 5;
    }

    @Override
    public Map<String, Object> dataBinding() {
        Map<String, Object> binding = new LinkedHashMap<>();
        binding.put("module", "dq");
        binding.put("endpoint", "/api/v1/platform/dq/runs/latest");
        binding.put("rulesEndpoint", "/api/v1/platform/dq/rules");
        binding.put("runEndpoint", "/api/v1/platform/dq/run");
        binding.put("alertOnStatus", DataQualityProbeService.STATUS_FAILED);
        binding.put("alertColor", "red");
        return binding;
    }

    @Override
    public boolean enabled() {
        return true;
    }
}
