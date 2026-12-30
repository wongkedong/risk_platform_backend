package com.jxrisk.ext.api;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Standard domain event model published by the platform and consumed by cache invalidation.
 */
public record DomainEvent(
        String eventId,
        String eventType,
        String source,
        String state,
        String tenantId,
        String bizDate,
        List<String> affectedTables,
        List<String> affectedModels,
        List<String> tags,
        Instant occurredAt,
        Map<String, Object> payload) {

    public DomainEvent {
        if (eventId == null || eventId.isBlank()) {
            throw new IllegalArgumentException("eventId must not be blank");
        }
        if (eventType == null || eventType.isBlank()) {
            throw new IllegalArgumentException("eventType must not be blank");
        }
        affectedTables = affectedTables == null ? List.of() : List.copyOf(affectedTables);
        affectedModels = affectedModels == null ? List.of() : List.copyOf(affectedModels);
        tags = tags == null ? List.of() : List.copyOf(tags);
        occurredAt = occurredAt == null ? Instant.now() : occurredAt;
        payload = payload == null ? Map.of() : Map.copyOf(payload);
    }

    public static final String STATE_SUCCEEDED = "SUCCEEDED";
    public static final String STATE_FAILED = "FAILED";
    public static final String STATE_TIMED_OUT = "TIMED_OUT";
    public static final String STATE_CANCELLED = "CANCELLED";
    public static final String STATE_PARTIAL = "PARTIAL";

    public static final String EVENT_ETL_PLUGIN_LOAD = "ETL_PLUGIN_LOAD";
    public static final String EVENT_BATCH_PLATFORM_DATE = "BATCH_PLATFORM_DATE";
    public static final String EVENT_MONITORING_RULE_CHANGED = "MONITORING_RULE_CHANGED";
    public static final String EVENT_SPECIFIC_ASSET_CHANGED = "SPECIFIC_ASSET_CHANGED";
    public static final String EVENT_FIVELEVEL_CHANGED = "FIVELEVEL_CHANGED";
    public static final String EVENT_THREELIST_CHANGED = "THREELIST_CHANGED";
    public static final String EVENT_PERFORMANCE_CONFIG_CHANGED = "PERFORMANCE_CONFIG_CHANGED";
    public static final String EVENT_REPORT_CHANGED = "REPORT_CHANGED";
    public static final String EVENT_STRESSTEST_CONFIG_CHANGED = "STRESSTEST_CONFIG_CHANGED";
    public static final String EVENT_STRESSTEST_COMPLETED = "STRESSTEST_COMPLETED";
}
