package com.jxrisk.app.platform.cache;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxdatamid.spi.infra.CacheEnvelope;
import com.jxdatamid.spi.infra.ResultCacheSpi;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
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
import java.util.function.Supplier;

/**
 * Redis-backed implementation of {@link ResultCacheSpi} used when
 * {@code platform.cache.provider=redis}. Keys keep the unified eight-segment format; each
 * entry stores the full {@link CacheEnvelope} as JSON and namespace epochs live under
 * {@code risk:cache:epoch:<namespace>} so all nodes observe the same L3 fallback.
 */
public class RedisResultCache implements ResultCacheSpi {

    private static final Logger log = LoggerFactory.getLogger(RedisResultCache.class);
    public static final String KEY_PREFIX = "risk:cache:";
    public static final String EPOCH_PREFIX = KEY_PREFIX + "epoch:";
    public static final long DEFAULT_NEGATIVE_TTL_SECONDS = 30L;

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final ConcurrentMap<String, Object> locks = new ConcurrentHashMap<>();

    public RedisResultCache(StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        if (redisTemplate == null) {
            throw new IllegalArgumentException("redisTemplate must not be null");
        }
        this.redisTemplate = redisTemplate;
        ObjectMapper mapper = objectMapper == null ? new ObjectMapper() : objectMapper.copy();
        this.objectMapper = mapper.findAndRegisterModules()
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    }

    @Override
    public Optional<CacheEnvelope> get(String cacheKey) {
        if (cacheKey == null || cacheKey.isBlank()) {
            return Optional.empty();
        }
        String raw = valueOps().get(fullKey(cacheKey));
        if (raw == null) {
            return Optional.empty();
        }
        CacheEnvelope envelope = deserialize(raw);
        if (envelope == null) {
            redisTemplate.delete(fullKey(cacheKey));
            return Optional.empty();
        }
        if (envelope.epoch() < currentEpoch(envelope.namespace())) {
            redisTemplate.delete(fullKey(cacheKey));
            return Optional.empty();
        }
        return Optional.of(envelope);
    }

    @Override
    public void put(CacheEnvelope envelope) {
        if (envelope == null) {
            return;
        }
        long ttl = Math.max(1L, envelope.ttlSec());
        try {
            valueOps().set(fullKey(envelope.cacheKey()), serialize(envelope), Duration.ofSeconds(ttl));
        } catch (RuntimeException ex) {
            log.warn("Redis cache put failed for {}: {}", envelope.cacheKey(), ex.getMessage());
        }
    }

    @Override
    public CacheEnvelope getOrCompute(String cacheKey, CacheEnvelope template, long ttlSec,
                                      Supplier<Object> loader) {
        if (cacheKey == null || cacheKey.isBlank()) {
            throw new IllegalArgumentException("cacheKey must not be blank");
        }
        Optional<CacheEnvelope> hit = get(cacheKey);
        if (hit.isPresent()) {
            return hit.get();
        }
        Object lock = locks.computeIfAbsent(cacheKey, key -> new Object());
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
                        cacheKey, template, null, DEFAULT_NEGATIVE_TTL_SECONDS, "negative");
                put(negative);
                throw ex;
            }
            boolean negative = loaded == null;
            long effectiveTtl = negative
                    ? DEFAULT_NEGATIVE_TTL_SECONDS
                    : (ttlSec > 0 ? ttlSec : (template != null && template.ttlSec() > 0
                    ? template.ttlSec() : DEFAULT_NEGATIVE_TTL_SECONDS));
            CacheEnvelope envelope = buildEnvelope(
                    cacheKey, template, loaded, effectiveTtl, negative ? "negative" : null);
            put(envelope);
            return envelope;
        }
    }

    @Override
    public boolean evictByKey(String cacheKey) {
        if (cacheKey == null || cacheKey.isBlank()) {
            return false;
        }
        Boolean deleted = redisTemplate.delete(fullKey(cacheKey));
        return Boolean.TRUE.equals(deleted);
    }

    @Override
    public long evictByPrefix(String keyPrefix) {
        if (keyPrefix == null || keyPrefix.isEmpty()) {
            return 0L;
        }
        return deleteMatchingKeys(fullKey(keyPrefix) + "*", null, null, null);
    }

    @Override
    public long evictByTags(Collection<String> tags, Collection<String> bizDates) {
        Set<String> tagFilter = normalizeFilter(tags);
        Set<String> dateFilter = normalizeFilter(bizDates);
        if (tagFilter.isEmpty() && dateFilter.isEmpty()) {
            return 0L;
        }
        return deleteMatchingKeys(KEY_PREFIX + "*", tagFilter, dateFilter, null);
    }

    @Override
    public long evictByNamespace(String namespace) {
        if (namespace == null || namespace.isBlank()) {
            return 0L;
        }
        return deleteMatchingKeys(KEY_PREFIX + "*", null, null, namespace);
    }

    @Override
    public long incrementEpoch(String namespace) {
        String key = EPOCH_PREFIX + normalizeNamespace(namespace);
        try {
            Long value = valueOps().increment(key);
            return value == null ? 1L : value;
        } catch (RuntimeException ex) {
            log.warn("Redis epoch increment failed for {}: {}", namespace, ex.getMessage());
            return 1L;
        }
    }

    @Override
    public long currentEpoch(String namespace) {
        String value = valueOps().get(EPOCH_PREFIX + normalizeNamespace(namespace));
        if (value == null || value.isBlank()) {
            return 0L;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException ex) {
            return 0L;
        }
    }

    private long deleteMatchingKeys(String pattern,
                                    Set<String> tagFilter,
                                    Set<String> dateFilter,
                                    String namespace) {
        Set<String> keys = safeKeys(pattern);
        if (keys.isEmpty()) {
            return 0L;
        }
        long evicted = 0L;
        List<String> toDelete = new ArrayList<>();
        for (String key : keys) {
            if (key == null || key.startsWith(EPOCH_PREFIX)) {
                continue;
            }
            String raw = valueOps().get(key);
            CacheEnvelope envelope = raw == null ? null : deserialize(raw);
            if (envelope == null) {
                continue;
            }
            if (namespace != null && !namespace.equals(envelope.namespace())) {
                continue;
            }
            if (tagFilter != null && !tagFilter.isEmpty() && !matchesTags(envelope, tagFilter)) {
                continue;
            }
            if (dateFilter != null && !dateFilter.isEmpty() && !matchesDates(envelope, dateFilter)) {
                continue;
            }
            toDelete.add(key);
        }
        if (!toDelete.isEmpty()) {
            Long deleted = redisTemplate.delete(toDelete);
            evicted = deleted == null ? 0L : deleted;
        }
        return evicted;
    }

    private Set<String> safeKeys(String pattern) {
        Set<String> keys = redisTemplate.keys(pattern);
        return keys == null ? Set.of() : keys;
    }

    private ValueOperations<String, String> valueOps() {
        return redisTemplate.opsForValue();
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

    private String serialize(CacheEnvelope envelope) {
        try {
            return objectMapper.writeValueAsString(envelope);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to serialize cache envelope", ex);
        }
    }

    private CacheEnvelope deserialize(String raw) {
        try {
            return objectMapper.readValue(raw, CacheEnvelope.class);
        } catch (Exception ex) {
            log.warn("Failed to deserialize redis cache envelope: {}", ex.getMessage());
            return null;
        }
    }

    private static boolean matchesTags(CacheEnvelope envelope, Set<String> tagFilter) {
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

    private static String fullKey(String cacheKey) {
        return KEY_PREFIX + cacheKey;
    }

    private static String normalizeNamespace(String namespace) {
        return namespace == null || namespace.isBlank() ? "default" : namespace;
    }
}
