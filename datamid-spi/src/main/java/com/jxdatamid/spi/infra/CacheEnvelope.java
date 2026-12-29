package com.jxdatamid.spi.infra;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Cache envelope carrying metadata used for L1/L2/L3 invalidation
 * and the unified 8-segment cache key components.
 */
public record CacheEnvelope(
        String cacheKey,
        String namespace,
        String namespaceVersion,
        String tenantId,
        String domain,
        String cacheName,
        String scope,
        String bizDateOrLatest,
        String primaryKey,
        List<String> bizDates,
        List<String> tags,
        List<String> modelRefs,
        String paramsDigest,
        Instant createdAt,
        long ttlSec,
        String sourceVersion,
        long epoch,
        Object payload) {

    public CacheEnvelope {
        if (cacheKey == null || cacheKey.isBlank()) {
            throw new IllegalArgumentException("cacheKey must not be blank");
        }
        if (namespace == null || namespace.isBlank()) {
            throw new IllegalArgumentException("namespace must not be blank");
        }
        bizDates = bizDates == null ? List.of() : List.copyOf(bizDates);
        tags = tags == null ? List.of() : List.copyOf(tags);
        modelRefs = modelRefs == null ? List.of() : List.copyOf(modelRefs);
        createdAt = createdAt == null ? Instant.now() : createdAt;
        if (ttlSec < 0) {
            ttlSec = 0L;
        }
    }

    public Map<String, Object> attributes() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("cacheKey", cacheKey);
        map.put("namespace", namespace);
        map.put("namespaceVersion", namespaceVersion);
        map.put("tenantId", tenantId);
        map.put("domain", domain);
        map.put("cacheName", cacheName);
        map.put("scope", scope);
        map.put("bizDateOrLatest", bizDateOrLatest);
        map.put("primaryKey", primaryKey);
        map.put("bizDates", bizDates);
        map.put("tags", tags);
        map.put("modelRefs", modelRefs);
        map.put("paramsDigest", paramsDigest);
        map.put("createdAt", createdAt);
        map.put("ttlSec", ttlSec);
        map.put("sourceVersion", sourceVersion);
        map.put("epoch", epoch);
        return Collections.unmodifiableMap(map);
    }
}
