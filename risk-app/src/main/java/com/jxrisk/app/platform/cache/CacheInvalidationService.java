package com.jxrisk.app.platform.cache;

import com.jxdatamid.spi.infra.CacheEnvelope;
import com.jxdatamid.spi.infra.ResultCacheSpi;
import com.jxrisk.ext.api.DomainEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.LongSupplier;

/**
 * Cache invalidation coordinator implementing the L1/L2/L3 degradation ladder:
 * <ul>
 *     <li>L1: precise eviction by {@code bizDates} + {@code tags}/{@code modelRefs};</li>
 *     <li>L2: namespace-wide eviction with a 5-minute per-namespace rate limit;</li>
 *     <li>L3: namespace epoch increment as the final consistency fallback.</li>
 * </ul>
 */
@Component
public class CacheInvalidationService {

    private static final Logger log = LoggerFactory.getLogger(CacheInvalidationService.class);
    private static final long L2_RATE_LIMIT_NANOS = 5L * 60L * 1_000_000_000L;

    private final ResultCacheSpi cache;
    private final DataSource auditDataSource;
    private final LongSupplier nanoClock;
    private final ConcurrentMap<String, Long> lastL2Nanos = new ConcurrentHashMap<>();
    private final List<InvalidationRecord> history = new CopyOnWriteArrayList<>();
    private volatile CacheInvalidationBroadcaster broadcaster;

    public CacheInvalidationService(ResultCacheSpi cache) {
        this(cache, null, System::nanoTime);
    }

    @Autowired
    public CacheInvalidationService(ResultCacheSpi cache, org.springframework.beans.factory.ObjectProvider<DataSource> dataSourceProvider) {
        this(cache, dataSourceProvider == null ? null : dataSourceProvider.getIfAvailable(), System::nanoTime);
    }

    public CacheInvalidationService(ResultCacheSpi cache, DataSource auditDataSource) {
        this(cache, auditDataSource, System::nanoTime);
    }

    public CacheInvalidationService(ResultCacheSpi cache, DataSource auditDataSource, LongSupplier nanoClock) {
        this.cache = cache;
        this.auditDataSource = auditDataSource;
        this.nanoClock = nanoClock == null ? System::nanoTime : nanoClock;
    }

    @Autowired(required = false)
    public void setBroadcaster(CacheInvalidationBroadcaster broadcaster) {
        this.broadcaster = broadcaster;
    }

    /**
     * Handles a domain event. Only successful events invalidate cached data.
     */
    public InvalidationRecord handleEvent(DomainEvent event) {
        if (event == null) {
            return null;
        }
        InvalidationRecord result = handleEventInternal(event);
        if (result != null && !"SKIPPED".equals(result.level())) {
            CacheInvalidationBroadcaster current = broadcaster;
            if (current != null) {
                current.broadcast(event, result.tags(), result.affectedTables(), result.bizDates());
            }
        }
        return result;
    }

    private InvalidationRecord handleEventInternal(DomainEvent event) {
        String state = event.state() == null ? "" : event.state().trim().toUpperCase(Locale.ROOT);
        if (!DomainEvent.STATE_SUCCEEDED.equals(state) && !DomainEvent.STATE_PARTIAL.equals(state)) {
            return record(new InvalidationRecord(
                    event.eventId(), event.eventType(), namespaceOf(event),
                    "SKIPPED", List.of(), List.of(), List.of(), List.of(), 0L, null,
                    "state=" + state, Instant.now()));
        }
        List<String> bizDates = extractBizDates(event);
        List<String> modelRefs = new ArrayList<>();
        addAll(modelRefs, event.affectedModels());
        addAll(modelRefs, event.affectedTables());
        List<String> tags = new ArrayList<>();
        addAll(tags, event.tags());
        addAll(tags, event.affectedTables());
        String namespace = namespaceOf(event);
        List<String> tables = new ArrayList<>(event.affectedTables());
        boolean wildcard = tables.stream().anyMatch("*"::equals);
        if (wildcard) {
            long epoch = cache.incrementEpoch(namespace);
            InvalidationRecord l3 = new InvalidationRecord(
                    event.eventId(), event.eventType(), normalizeNamespace(namespace), "L3",
                    bizDates, modelRefs, tags, tables, 0L, epoch,
                    "wildcard event " + event.eventType(), Instant.now());
            return record(l3);
        }
        return invalidateEvent(event.eventId(), event.eventType(), namespace, bizDates, modelRefs, tags, tables);
    }

    public InvalidationRecord onEvent(DomainEvent event) {
        return handleEvent(event);
    }

    public InvalidationRecord processEvent(DomainEvent event) {
        return handleEvent(event);
    }

    public InvalidationRecord invalidateEvent(String eventId,
                                              String eventType,
                                              String namespace,
                                              Collection<String> bizDates,
                                              Collection<String> modelRefs,
                                              Collection<String> tags,
                                              Collection<String> affectedTables) {
        List<String> dates = clean(bizDates);
        List<String> models = clean(modelRefs);
        List<String> tagList = clean(tags);
        List<String> tables = clean(affectedTables);
        if (dates.isEmpty() && models.isEmpty() && tagList.isEmpty() && tables.isEmpty()) {
            return evictByNamespaceWithRateLimit(eventId, eventType, namespace, "no locatable scope");
        }
        Set<String> effectiveTags = new LinkedHashSet<>(tagList);
        effectiveTags.addAll(models);
        effectiveTags.addAll(tables);
        long evicted = cache.evictByTags(effectiveTags, dates);
        InvalidationRecord record = new InvalidationRecord(
                eventId, eventType, namespace, "L1", dates, models, tagList, tables,
                evicted, null, "precise eviction by bizDates+tags/modelRefs", Instant.now());
        return record(record);
    }

    public InvalidationRecord invalidate(String namespace,
                                         Collection<String> bizDates,
                                         Collection<String> modelRefs,
                                         Collection<String> tags) {
        return invalidateEvent(null, null, namespace, bizDates, modelRefs, tags, List.of());
    }

    public InvalidationRecord invalidateForTables(String namespace,
                                                  String bizDate,
                                                  Collection<String> tables) {
        List<String> dates = bizDate == null || bizDate.isBlank() ? List.of() : List.of(bizDate);
        return invalidateEvent(null, DomainEvent.EVENT_ETL_PLUGIN_LOAD, namespace,
                dates, tables, List.of(), tables);
    }

    public InvalidationRecord evictByNamespaceWithRateLimit(String eventId,
                                                            String eventType,
                                                            String namespace,
                                                            String reason) {
        String normalized = normalizeNamespace(namespace);
        long now = nanoClock.getAsLong();
        Long last = lastL2Nanos.get(normalized);
        if (last != null && now - last < L2_RATE_LIMIT_NANOS) {
            InvalidationRecord limited = new InvalidationRecord(
                    eventId, eventType, normalized, "L2", List.of(), List.of(), List.of(), List.of(),
                    0L, null, "rate-limited: " + reason, Instant.now());
            return record(limited);
        }
        lastL2Nanos.put(normalized, now);
        long evicted = cache.evictByNamespace(normalized);
        InvalidationRecord record = new InvalidationRecord(
                eventId, eventType, normalized, "L2", List.of(), List.of(), List.of(), List.of(),
                evicted, null, "namespace eviction: " + reason, Instant.now());
        return record(record);
    }

    public InvalidationRecord incrementEpoch(String namespace, String reason) {
        String normalized = normalizeNamespace(namespace);
        long epoch = cache.incrementEpoch(normalized);
        InvalidationRecord record = new InvalidationRecord(
                null, null, normalized, "L3", List.of(), List.of(), List.of(), List.of(),
                0L, epoch, reason == null ? "epoch fallback" : reason, Instant.now());
        return record(record);
    }

    public InvalidationRecord incrementEpoch(String namespace) {
        return incrementEpoch(namespace, "epoch fallback");
    }

    /**
     * Increments the global (default namespace) cache epoch after platform-wide events such as
     * platform business date advances.
     */
    public InvalidationRecord incrementGlobalEpoch(String reason) {
        return incrementEpoch("default", reason);
    }

    /**
     * Manual, unconditional namespace eviction used by operations endpoints (no L2 rate limit).
     */
    public InvalidationRecord evictNamespace(String namespace, String reason) {
        String normalized = normalizeNamespace(namespace);
        long evicted = cache.evictByNamespace(normalized);
        InvalidationRecord record = new InvalidationRecord(
                null, "MANUAL_EVICT", normalized, "L2", List.of(), List.of(), List.of(), List.of(),
                evicted, null, reason == null ? "manual namespace eviction" : reason, Instant.now());
        return record(record);
    }

    public InvalidationRecord onUpstreamFailure(String namespace, DomainEvent event) {
        return handleUpstreamFailure(namespace, event);
    }

    public InvalidationRecord handleUpstreamFailure(String namespace, DomainEvent event) {
        String namespaceValue = event != null && event.tenantId() != null && !event.tenantId().isBlank()
                ? event.tenantId() : namespace;
        long epoch = cache.incrementEpoch(namespaceValue);
        InvalidationRecord record = new InvalidationRecord(
                event == null ? null : event.eventId(),
                event == null ? null : event.eventType(),
                normalizeNamespace(namespaceValue), "L3",
                event == null ? List.of() : extractBizDates(event),
                event == null ? List.of() : clean(event.affectedModels()),
                event == null ? List.of() : clean(event.tags()),
                event == null ? List.of() : clean(event.affectedTables()),
                0L, epoch, "upstream failure, epoch incremented", Instant.now());
        return record(record);
    }

    public long currentEpoch(String namespace) {
        return cache.currentEpoch(namespace);
    }

    public List<InvalidationRecord> getHistory() {
        return List.copyOf(history);
    }

    public List<InvalidationRecord> history() {
        return getHistory();
    }

    public List<InvalidationRecord> auditLog() {
        return getHistory();
    }

    public void clearHistory() {
        history.clear();
    }

    private InvalidationRecord record(InvalidationRecord record) {
        history.add(record);
        persistAudit(record);
        return record;
    }

    private void persistAudit(InvalidationRecord record) {
        if (auditDataSource == null) {
            return;
        }
        String sql = "INSERT INTO jx_acl_cache_invalidation_log "
                + "(event_id, event_type, namespace, invalidation_level, affected_tables, affected_dates, "
                + "model_refs, tags, evicted_count, forced_epoch, reason, created_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = auditDataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, record.eventId());
            ps.setString(2, record.eventType());
            ps.setString(3, record.namespace());
            ps.setString(4, record.level());
            ps.setString(5, join(record.affectedTables()));
            ps.setString(6, join(record.bizDates()));
            ps.setString(7, join(record.modelRefs()));
            ps.setString(8, join(record.tags()));
            ps.setLong(9, record.evictedCount());
            if (record.forcedEpoch() == null) {
                ps.setNull(10, java.sql.Types.BIGINT);
            } else {
                ps.setLong(10, record.forcedEpoch());
            }
            ps.setString(11, record.reason());
            ps.setTimestamp(12, Timestamp.from(record.occurredAt()));
            ps.executeUpdate();
        } catch (SQLException ex) {
            log.warn("Cache invalidation audit persistence failed: {}", ex.getMessage());
        }
    }

    private static String namespaceOf(DomainEvent event) {
        if (event.tenantId() != null && !event.tenantId().isBlank()) {
            return event.tenantId();
        }
        return "default";
    }

    private static List<String> extractBizDates(DomainEvent event) {
        Set<String> dates = new LinkedHashSet<>();
        if (event.bizDate() != null && !event.bizDate().isBlank()) {
            dates.add(event.bizDate().trim());
        }
        Map<String, Object> payload = event.payload();
        Object payloadDates = payload.get("affectedBusinessDates");
        if (payloadDates == null) {
            payloadDates = payload.get("bizDates");
        }
        if (payloadDates instanceof Collection<?> collection) {
            for (Object value : collection) {
                if (value != null && !String.valueOf(value).isBlank()) {
                    dates.add(String.valueOf(value).trim());
                }
            }
        } else if (payloadDates instanceof String csv && !csv.isBlank()) {
            for (String part : csv.split(",")) {
                if (!part.isBlank()) {
                    dates.add(part.trim());
                }
            }
        }
        return List.copyOf(dates);
    }

    private static void addAll(List<String> target, Collection<String> source) {
        if (source == null) {
            return;
        }
        for (String value : source) {
            if (value != null && !value.isBlank()) {
                target.add(value);
            }
        }
    }

    private static List<String> clean(Collection<String> values) {
        if (values == null || values.isEmpty()) {
            return List.of();
        }
        Set<String> result = new LinkedHashSet<>();
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                result.add(value.trim());
            }
        }
        return List.copyOf(result);
    }

    private static String join(Collection<String> values) {
        return values == null || values.isEmpty() ? null : String.join(",", values);
    }

    private static String normalizeNamespace(String namespace) {
        return namespace == null || namespace.isBlank() ? "default" : namespace;
    }

    public record InvalidationRecord(
            String eventId,
            String eventType,
            String namespace,
            String level,
            List<String> bizDates,
            List<String> modelRefs,
            List<String> tags,
            List<String> affectedTables,
            long evictedCount,
            Long forcedEpoch,
            String reason,
            Instant occurredAt) {

        public InvalidationRecord {
            bizDates = bizDates == null ? List.of() : List.copyOf(bizDates);
            modelRefs = modelRefs == null ? List.of() : List.copyOf(modelRefs);
            tags = tags == null ? List.of() : List.copyOf(tags);
            affectedTables = affectedTables == null ? List.of() : List.copyOf(affectedTables);
            occurredAt = occurredAt == null ? Instant.now() : occurredAt;
        }
    }
}
