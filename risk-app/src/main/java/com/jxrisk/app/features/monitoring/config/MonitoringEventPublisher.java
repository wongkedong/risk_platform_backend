package com.jxrisk.app.features.monitoring.config;

import com.jxrisk.app.platform.event.DomainEventPublisher;
import com.jxrisk.ext.api.DomainEvent;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Publishes monitoring domain events after transaction commit. The platform
 * {@code CacheInvalidationEventListener} turns each event into a precise L1 eviction.
 */
@Component
@ConditionalOnProperty(name = "features.monitoring.enabled", havingValue = "true", matchIfMissing = true)
public class MonitoringEventPublisher {

    private static final String TENANT_ID = "default";
    private static final String SOURCE = "MONITORING";

    private final DomainEventPublisher domainEventPublisher;

    public MonitoringEventPublisher(DomainEventPublisher domainEventPublisher) {
        this.domainEventPublisher = domainEventPublisher;
    }

    public void publishRuleChanged(String operation, String operator, List<String> tables) {
        publish(DomainEvent.EVENT_MONITORING_RULE_CHANGED, operation, operator, tables, Map.of());
    }

    public void publishSpecificAssetChanged(String operation, String specificId, String operator) {
        Map<String, Object> extra = new LinkedHashMap<>();
        extra.put("specificId", specificId);
        publish(DomainEvent.EVENT_SPECIFIC_ASSET_CHANGED, operation, operator,
                List.of("li_specific_asset_type"), extra);
    }

    private void publish(String eventType, String operation, String operator,
                         List<String> tables, Map<String, Object> extra) {
        List<String> effectiveTables = tables == null || tables.isEmpty()
                ? List.of("li_isup_indicator") : List.copyOf(tables);
        String bizDate = LocalDate.now().toString();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("operation", operation);
        payload.put("operatorId", operator);
        payload.put("affectedResources", effectiveTables);
        payload.put("affectedBizDates", List.of(bizDate));
        if (extra != null) {
            payload.putAll(extra);
        }
        domainEventPublisher.publishAfterCommit(new DomainEvent(
                UUID.randomUUID().toString().replace("-", ""),
                eventType,
                SOURCE,
                DomainEvent.STATE_SUCCEEDED,
                TENANT_ID,
                bizDate,
                effectiveTables,
                effectiveTables,
                effectiveTables,
                Instant.now(),
                payload));
    }
}
