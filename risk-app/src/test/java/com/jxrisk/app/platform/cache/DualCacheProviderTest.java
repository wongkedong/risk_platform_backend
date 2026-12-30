package com.jxrisk.app.platform.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxdatamid.spi.infra.CacheEnvelope;
import com.jxdatamid.spi.infra.ResultCacheSpi;
import com.jxrisk.ext.api.DomainEvent;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DualCacheProviderTest {

    private static final String BIZ_DATE = "2026-12-29";

    @Test
    void t4a_1_03_caffeineProviderEvictsPreciseEightSegmentKeyOnDomainEvent() {
        CaffeineResultCache cache = new CaffeineResultCache();
        CacheInvalidationService invalidationService = new CacheInvalidationService(cache);

        String keyToEvict = putEnvelope(cache, "t1", "masterdata", "portfolio", "detail",
                BIZ_DATE, "ptl-1", List.of(BIZ_DATE), List.of("dwd_ptl_info"), "row-1");
        String untouchedKey = putEnvelope(cache, "t1", "masterdata", "portfolio", "detail",
                "2026-12-28", "ptl-2", List.of("2026-12-28"), List.of("dwd_ptl_info"), "row-2");
        assertThat(CacheKeyBuilder.split(keyToEvict)).hasSize(8);
        assertThat(cache.get(keyToEvict)).isPresent();

        CacheInvalidationService.InvalidationRecord record =
                invalidationService.handleEvent(event("evt-caffeine-1"));

        assertThat(record.level()).isEqualTo("L1");
        assertThat(cache.get(keyToEvict)).isEmpty();
        assertThat(cache.get(untouchedKey)).isPresent();
    }

    @Test
    void t4a_1_03_redisProviderEvictsPreciseKeyAndBroadcastsInvalidation() {
        Map<String, String> store = new ConcurrentHashMap<>();
        List<String> published = new ArrayList<>();
        StringRedisTemplate template = fakeRedisTemplate(store, published);
        RedisResultCache cache = new RedisResultCache(template, new ObjectMapper().findAndRegisterModules());
        CacheInvalidationBroadcaster broadcaster = new CacheInvalidationBroadcaster(template, cache);
        CacheInvalidationService invalidationService = new CacheInvalidationService(cache);
        invalidationService.setBroadcaster(broadcaster);

        String keyToEvict = putEnvelope(cache, "t1", "masterdata", "portfolio", "detail",
                BIZ_DATE, "ptl-1", List.of(BIZ_DATE), List.of("dwd_ptl_info"), "row-1");
        String untouchedKey = putEnvelope(cache, "t1", "masterdata", "portfolio", "detail",
                "2026-12-28", "ptl-2", List.of("2026-12-28"), List.of("dwd_ptl_info"), "row-2");
        assertThat(CacheKeyBuilder.split(keyToEvict)).hasSize(8);
        assertThat(cache.get(keyToEvict)).isPresent();

        CacheInvalidationService.InvalidationRecord record =
                invalidationService.handleEvent(event("evt-redis-1"));

        assertThat(record.level()).isEqualTo("L1");
        assertThat(cache.get(keyToEvict)).isEmpty();
        assertThat(cache.get(untouchedKey)).isPresent();
        assertThat(published).hasSize(1);

        String remoteKey = putEnvelope(cache, "t1", "masterdata", "portfolio", "detail",
                BIZ_DATE, "ptl-3", List.of(BIZ_DATE), List.of("dwd_ptl_info"), "row-3");
        assertThat(cache.get(remoteKey)).isPresent();
        broadcaster.onMessage(published.get(0));
        assertThat(cache.get(remoteKey)).isEmpty();
        assertThat(cache.get(untouchedKey)).isPresent();
    }

    @Test
    void t4a_1_03_redisProviderWildcardEventIncrementsSharedEpoch() {
        Map<String, String> store = new ConcurrentHashMap<>();
        List<String> published = new ArrayList<>();
        StringRedisTemplate template = fakeRedisTemplate(store, published);
        RedisResultCache cache = new RedisResultCache(template, new ObjectMapper().findAndRegisterModules());
        CacheInvalidationBroadcaster broadcaster = new CacheInvalidationBroadcaster(template, cache);
        CacheInvalidationService invalidationService = new CacheInvalidationService(cache);
        invalidationService.setBroadcaster(broadcaster);

        String key = putEnvelope(cache, "t1", "monitoring", "overview", "summary",
                BIZ_DATE, "summary", List.of(BIZ_DATE), List.of("li_isup_point_val"), "row");
        assertThat(cache.get(key)).isPresent();

        DomainEvent wildcard = new DomainEvent(
                "evt-redis-wildcard", "BATCH_PLATFORM_DATE", "PLATFORM",
                DomainEvent.STATE_SUCCEEDED, "default", BIZ_DATE,
                List.of("*"), List.of(), List.of(), Instant.now(), Map.of());
        invalidationService.handleEvent(wildcard);

        assertThat(cache.currentEpoch("default")).isEqualTo(1L);
        assertThat(cache.get(key)).isEmpty();
        assertThat(published).hasSize(1);
    }

    private static String putEnvelope(ResultCacheSpi cache,
                                      String tenantId,
                                      String domain,
                                      String cacheName,
                                      String scope,
                                      String bizDate,
                                      String primaryKey,
                                      List<String> bizDates,
                                      List<String> tags,
                                      Object payload) {
        String key = CacheKeyBuilder.build(tenantId, domain, cacheName, scope, bizDate, primaryKey, Map.of());
        CacheEnvelope envelope = new CacheEnvelope(
                key, "default", CacheKeyBuilder.DEFAULT_NAMESPACE_VERSION,
                tenantId, domain, cacheName, scope, bizDate, primaryKey,
                bizDates, tags, tags, CacheKeyBuilder.paramDigest(Map.of()),
                Instant.now(), 300L, "1", cache.currentEpoch("default"), payload);
        cache.put(envelope);
        return key;
    }

    private static DomainEvent event(String eventId) {
        return new DomainEvent(
                eventId,
                "MASTERDATA_PORTFOLIO_CHANGED",
                "MASTERDATA",
                DomainEvent.STATE_SUCCEEDED,
                "default",
                BIZ_DATE,
                List.of("dwd_ptl_info"),
                List.of("ptl"),
                List.of("dwd_ptl_info"),
                Instant.now(),
                Map.of("affectedBizDates", List.of(BIZ_DATE), "affectedResources", List.of("dwd_ptl_info")));
    }

    @SuppressWarnings("unchecked")
    private static StringRedisTemplate fakeRedisTemplate(Map<String, String> store, List<String> published) {
        StringRedisTemplate template = mock(StringRedisTemplate.class);
        ValueOperations<String, String> valueOps = mock(ValueOperations.class);
        when(template.opsForValue()).thenReturn(valueOps);
        doAnswer(invocation -> {
            store.put(invocation.getArgument(0), invocation.getArgument(1));
            return null;
        }).when(valueOps).set(anyString(), anyString(), any(Duration.class));
        when(valueOps.get(anyString())).thenAnswer(invocation -> store.get(invocation.getArgument(0)));
        when(valueOps.increment(anyString())).thenAnswer(invocation -> {
            String key = invocation.getArgument(0);
            long next = Long.parseLong(store.getOrDefault(key, "0")) + 1L;
            store.put(key, String.valueOf(next));
            return next;
        });
        when(template.keys(anyString())).thenAnswer(invocation -> {
            String pattern = invocation.getArgument(0);
            String prefix = pattern.endsWith("*") ? pattern.substring(0, pattern.length() - 1) : pattern;
            Set<String> matched = new HashSet<>();
            for (String key : store.keySet()) {
                if (key.startsWith(prefix)) {
                    matched.add(key);
                }
            }
            return matched;
        });
        when(template.delete(anyString())).thenAnswer(invocation ->
                store.remove(invocation.getArgument(0)) != null);
        doAnswer(invocation -> {
            Collection<String> keys = invocation.getArgument(0);
            long removed = 0L;
            for (String key : keys) {
                if (store.remove(key) != null) {
                    removed++;
                }
            }
            return removed;
        }).when(template).delete(anyCollection());
        doAnswer(invocation -> {
            published.add(String.valueOf(invocation.<Object>getArgument(1)));
            return 1L;
        }).when(template).convertAndSend(anyString(), any(Object.class));
        return template;
    }
}
