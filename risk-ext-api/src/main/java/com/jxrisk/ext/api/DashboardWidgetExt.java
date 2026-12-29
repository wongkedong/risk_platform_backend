package com.jxrisk.ext.api;

import java.util.Map;

/**
 * Dashboard widget extension point. Customers can override or add widgets.
 */
public interface DashboardWidgetExt {

    String widgetId();

    String title();

    default int order() {
        return 100;
    }

    default Map<String, Object> dataBinding() {
        return Map.of();
    }

    default boolean enabled() {
        return true;
    }
}
