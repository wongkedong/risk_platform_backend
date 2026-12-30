package com.jxrisk.app.platform.cache;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Expiry;
import com.jxdatamid.spi.infra.CacheEnvelope;
import com.jxdatamid.spi.infra.ResultCacheSpi;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/**
 * Lightweight in-process Caffeine implementation of {@link ResultCacheSpi}.
 * Supports eight-segment keys, TTL, single-flight loading, 30s negative caching,
 * L1 precise eviction, L2 namespace eviction and L3 epoch fallback.
 */
@Component
@ConditionalOnProperty(prefix = "platform.cache", name = "provider", havingValue = "caffeine", matchIfMissing = true)
public class CaffeineResultCache implements ResultCacheSpi {

    public static final long DEFAULT_MAX_SIZE = 100_000L;
    public static final long DEFAULT_NEGATIVE_TTL_SECONDS = 30L;

    private static final int LOCK_STRIPES = 256;

    private final Cache<String, CacheEnvelope> cache;
    private final ConcurrentMap<String, AtomicLong> epochs = new ConcurrentHashMap<>();
    private final Object[] locks = new Object[LOCK_STRIPES];
    private final long negativeTtlSeconds;

    public CaffeineResultCache() {
        this(DEFAULT_MAX_SIZE, DEFAULT_NEGATIVE_TTL_SECONDS);
    }

    public CaffeineResultCache(long maximumSize, long negativeTtlSeconds) {
        long max = maximumSize > 0 ? maximumSize : DEFAULT_MAX_SIZE;
        this.negativeTtlSeconds = Math.max(1L, negativeTtlSeconds);
        this.cache = Caffeine.newBuilder()
                .maximumSize(max)
                .expireAfter(new Expiry<String, CacheEnvelope>() {
                    @Override
                    public long expireAfterCreate(String key, CacheEnvelope value, long currentTime) {
                        return TimeUnit.SECONDS.toNanos(effectiveTtl(value));
                    }

                    @Override
                    public long expireAfterUpdate(String key, CacheEnvelope value,
                                                  long currentTime, long currentDuration) {
                        return TimeUnit.SECONDS.toNanos(effectiveTtl(value));
                    }

                    @Override
                    public long expireAfterRead(String key, CacheEnvelope value,
                                                long currentTime, long currentDuration) {
                        return currentDuration;
                    }
                })
                .build();
        for (int i = 0; i < LOCK_STRIPES; i++) {
            locks[i] = new Object();
        }
    }

    private long effectiveTtl(CacheEnvelope value) {
        if (value == null) {
            return 1L;
        }
        long ttl = value.ttlSec();
        return ttl > 0 ? ttl : 1L;
    }

    @Override
    public Optional<CacheEnvelope> get(String cacheKey) {
        if (cacheKey == null || cacheKey.isBlank()) {
            return Optional.empty();
        }
        CacheEnvelope envelope = cache.getIfPresent(cacheKey);
        if (envelope == null) {
            return Optional.empty();
        }
        if (isStaleEpoch(envelope)) {
            cache.invalidate(cacheKey);
            return Optional.empty();
        }
        return Optional.of(envelope);
    }

    @Override
    public void put(CacheEnvelope envelope) {
        if (envelope == null) {
            return;
        }
        cache.put(envelope.cacheKey(), envelope);
    }

    @Override
    public CacheEnvelope getOrCompute(String cacheKey, CacheEnvelope template, long ttlSec, Supplier<Object> loader) {
        if (cacheKey == null || cacheKey.isBlank()) {
            throw new IllegalArgumentException("cacheKey must not be blank");
        }
        Optional<CacheEnvelope> hit = get(cacheKey);
        if (hit.isPresent()) {
            return hit.get();
        }
        Object lock = lockFor(cacheKey);
        synchronized (lock) {
            hit = get(cacheKey);
            if (hit.isPresent()) {
                return hit.get();
            }
            Object loaded;
            try {
                loaded = loader == null ? null : loader.get();
            } catch (RuntimeException ex) {
                CacheEnvelope negative = buildEnvelope(
                        cacheKey, template, null, negativeTtlSeconds, "negative");
                cache.put(cacheKey, negative);
                throw ex;
            }
            boolean negative = loaded == null;
            long effectiveTtl = negative
                    ? negativeTtlSeconds
                    : (ttlSec > 0 ? ttlSec : (template != null ? template.ttlSec() : negativeTtlSeconds));
            CacheEnvelope envelope = buildEnvelope(
                    cacheKey, template, loaded, effectiveTtl, negative ? "negative" : null);
            cache.put(cacheKey, envelope);
            return envelope;
        }
    }

    private boolean isStaleEpoch(CacheEnvelope envelope) {
        if (envelope == null) {
            return true;
        }
        String namespace = envelope.namespace();
        return envelope.epoch() < currentEpoch(namespace);
    }

    private CacheEnvelope buildEnvelope(String cacheKey,
                                       CacheEnvelope template,
                                       Object payload,
                                       long ttlSeconds,
                                       String sourceVersionOverride) {
        String namespace = template != null && template.namespace() != null
                ? template.namespace() : "default";
        long currentEpoch = currentEpoch(namespace);
        long ttl = Math.max(1L, ttlSeconds);
        if (template == null) {
            List<String> keyParts = CacheKeyBuilder.split(cacheKey);
            String tenantId = keyParts.size() == 8 ? keyParts.get(1) : "default";
            String domain = keyParts.size() == 8 ? keyParts.get(2) : "default";
            String cacheName = keyParts.size() == 8 ? keyParts.get(3) : "default";
            String scope = keyParts.size() == 8 ? keyParts.get(4) : "default";
            String bizDate = keyParts.size() == 8 ? keyParts.get(5) : CacheKeyBuilder.LATEST;
            String primaryKey = keyParts.size() == 8 ? keyParts.get(6) : "_";
            String paramsDigest = keyParts.size() == 8 ? keyParts.get(7) : CacheKeyBuilder.paramDigest(Map.of());
            return new CacheEnvelope(
                    cacheKey, namespace, CacheKeyBuilder.DEFAULT_NAMESPACE_VERSION,
                    tenantId, domain, cacheName, scope, bizDate, primaryKey,
                    List.of(bizDate), List.of(), List.of(), paramsDigest,
                    Instant.now(), ttl, sourceVersionOverride != null ? sourceVersionOverride : "1",
                    currentEpoch, payload);
        }
        String sourceVersion = sourceVersionOverride != null
                ? sourceVersionOverride
                : (template.sourceVersion() == null ? "1" : template.sourceVersion());
        return new CacheEnvelope(
                cacheKey,
                template.namespace(),
                template.namespaceVersion(),
                template.tenantId(),
                template.domain(),
                template.cacheName(),
                template.scope(),
                template.bizDateOrLatest(),
                template.primaryKey(),
                template.bizDates(),
                template.tags(),
                template.modelRefs(),
                template.paramsDigest(),
                Instant.now(),
                ttl,
                sourceVersion,
                currentEpoch,
                payload);
    }

    private Object lockFor(String cacheKey) {
        int hash = cacheKey.hashCode();
        return locks[Math.floorMod(hash, LOCK_STRIPES)];
    }

    @Override
    public boolean evictByKey(String cacheKey) {
        if (cacheKey == null || cacheKey.isBlank()) {
            return false;
        }
        boolean present = cache.getIfPresent(cacheKey) != null;
        cache.invalidate(cacheKey);
        return present;
    }

    @Override
    public long evictByPrefix(String keyPrefix) {
        if (keyPrefix == null || keyPrefix.isEmpty()) {
            return 0L;
        }
        long evicted = 0L;
        for (String key : new ArrayList<>(cache.asMap().keySet())) {
            if (key.startsWith(keyPrefix) && cache.getIfPresent(key) != null) {
                cache.invalidate(key);
                evicted++;
            }
        }
        return evicted;
    }

    @Override
    public long evictByTags(Collection<String> tags, Collection<String> bizDates) {
        Set<String> tagFilter = normalizeFilter(tags);
        Set<String> dateFilter = normalizeFilter(bizDates);
        if (tagFilter.isEmpty() && dateFilter.isEmpty()) {
            return 0L;
        }
        long evicted = 0L;
        for (Map.Entry<String, CacheEnvelope> entry : new ArrayList<>(cache.asMap().entrySet())) {
            CacheEnvelope envelope = entry.getValue();
            if (envelope == null) {
                continue;
            }
            if (!matchesTags(envelope, tagFilter) || !matchesDates(envelope, dateFilter)) {
                continue;
            }
            if (cache.getIfPresent(entry.getKey()) != null) {
                cache.invalidate(entry.getKey());
                evicted++;
            }
        }
        return evicted;
    }

    private static boolean matchesTags(CacheEnvelope envelope, Set<String> tagFilter) {
        if (tagFilter.isEmpty()) {
            return true;
        }
        for (String tag : envelope.tags()) {
            if (tag != null && tagFilter.contains(tag.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        for (String modelRef : envelope.modelRefs()) {
            if (modelRef != null && tagFilter.contains(modelRef.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private static boolean matchesDates(CacheEnvelope envelope, Set<String> dateFilter) {
        if (dateFilter.isEmpty()) {
            return true;
        }
        if (envelope.bizDateOrLatest() != null
                && dateFilter.contains(envelope.bizDateOrLatest().toLowerCase(Locale.ROOT))) {
            return true;
        }
        for (String bizDate : envelope.bizDates()) {
            if (bizDate != null && dateFilter.contains(bizDate.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private static Set<String> normalizeFilter(Collection<String> values) {
        Set<String> result = new LinkedHashSet<>();
        if (values != null) {
            for (String value : values) {
                if (value != null && !value.isBlank()) {
                    result.add(value.trim().toLowerCase(Locale.ROOT));
                }
            }
        }
        return result;
    }

    @Override
    public long evictByNamespace(String namespace) {
        if (namespace == null || namespace.isBlank()) {
            return 0L;
        }
        long evicted = 0L;
        for (Map.Entry<String, CacheEnvelope> entry : new ArrayList<>(cache.asMap().entrySet())) {
            CacheEnvelope envelope = entry.getValue();
            if (envelope == null) {
                continue;
            }
            if (namespace.equals(envelope.namespace()) && cache.getIfPresent(entry.getKey()) != null) {
                cache.invalidate(entry.getKey());
                evicted++;
            }
        }
        return evicted;
    }

    @Override
    public long incrementEpoch(String namespace) {
        String key = normalizeNamespace(namespace);
        return epochs.computeIfAbsent(key, k -> new AtomicLong(0L)).incrementAndGet();
    }

    @Override
    public long currentEpoch(String namespace) {
        String key = normalizeNamespace(namespace);
        AtomicLong epoch = epochs.get(key);
        return epoch == null ? 0L : epoch.get();
    }

    private static String normalizeNamespace(String namespace) {
        return namespace == null || namespace.isBlank() ? "default" : namespace;
    }

    public long size() {
        cache.cleanUp();
        return cache.estimatedSize();
    }

    public long getNegativeTtlSeconds() {
        return negativeTtlSeconds;
    }
}
