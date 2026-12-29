package com.jxrisk.app.platform.event;

import com.jxrisk.app.platform.cache.CacheInvalidationService;
import com.jxrisk.ext.api.DomainEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Bridges committed {@link DomainEvent}s to {@link CacheInvalidationService}, triggering
 * precise L1 eviction by affected business dates and resources. Audit rows are appended to
 * {@code jx_acl_cache_invalidation_log} by the cache invalidation service.
 */
@Component
public class CacheInvalidationEventListener {

    private final CacheInvalidationService cacheInvalidationService;

    public CacheInvalidationEventListener(CacheInvalidationService cacheInvalidationService) {
        if (cacheInvalidationService == null) {
            throw new IllegalArgumentException("cacheInvalidationService must not be null");
        }
        this.cacheInvalidationService = cacheInvalidationService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public CacheInvalidationService.InvalidationRecord onDomainEvent(DomainEvent event) {
        if (event == null) {
            return null;
        }
        List<String> affectedBizDates = affectedBizDates(event);
        List<String> affectedResources = affectedResources(event);
        DomainEvent normalized = normalize(event, affectedBizDates, affectedResources);
        return cacheInvalidationService.handleEvent(normalized);
    }

    private static List<String> affectedBizDates(DomainEvent event) {
        Set<String> dates = new LinkedHashSet<>();
        addNonBlank(dates, event.bizDate());
        collectFromPayload(event.payload(), dates,
                "affectedBizDates", "affectedBusinessDates", "bizDates");
        return List.copyOf(dates);
    }

    private static List<String> affectedResources(DomainEvent event) {
        Set<String> resources = new LinkedHashSet<>();
        addAll(resources, event.affectedTables());
        addAll(resources, event.affectedModels());
        addAll(resources, event.tags());
        collectFromPayload(event.payload(), resources,
                "affectedResources", "affectedApiResources", "resources");
        return List.copyOf(resources);
    }

    private static DomainEvent normalize(DomainEvent event,
                                         List<String> affectedBizDates,
                                         List<String> affectedResources) {
        Set<String> originalTables = new LinkedHashSet<>();
        addAll(originalTables, event.affectedTables());
        Set<String> tables = new LinkedHashSet<>(originalTables);
        for (String resource : affectedResources) {
            if (resource != null && !resource.isBlank()) {
                tables.add(resource.trim());
            }
        }
        boolean hasExtraDates = affectedBizDates.stream()
                .anyMatch(date -> event.bizDate() == null || !date.equals(event.bizDate().trim()));
        if (!hasExtraDates && tables.equals(originalTables)) {
            return event;
        }
        Map<String, Object> payload = new java.util.LinkedHashMap<>(event.payload());
        if (hasExtraDates) {
            payload.put("affectedBizDates", List.copyOf(affectedBizDates));
            payload.put("bizDates", List.copyOf(affectedBizDates));
        }
        return new DomainEvent(
                event.eventId(),
                event.eventType(),
                event.source(),
                event.state(),
                event.tenantId(),
                event.bizDate(),
                new ArrayList<>(tables),
                event.affectedModels(),
                event.tags(),
                event.occurredAt(),
                payload);
    }

    private static void collectFromPayload(Map<String, Object> payload,
                                           Set<String> target,
                                           String... keys) {
        if (payload == null || payload.isEmpty()) {
            return;
        }
        for (String key : keys) {
            Object value = payload.get(key);
            if (value instanceof Collection<?> collection) {
                for (Object item : collection) {
                    if (item != null) {
                        addNonBlank(target, String.valueOf(item));
                    }
                }
            } else if (value instanceof String text && !text.isBlank()) {
                for (String part : text.split(",")) {
                    addNonBlank(target, part);
                }
            }
        }
    }

    private static void addAll(Set<String> target, Collection<String> values) {
        if (values == null) {
            return;
        }
        for (String value : values) {
            addNonBlank(target, value);
        }
    }

    private static void addNonBlank(Set<String> target, String value) {
        if (value != null && !value.isBlank()) {
            target.add(value.trim());
        }
    }
}
