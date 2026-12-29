package com.jxdatamid.spi.infra;

import java.util.Collection;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Result cache SPI supporting the unified 8-segment key, {@link CacheEnvelope},
 * L1 precise eviction (by prefix / tags / bizDates), L2 namespace eviction,
 * and L3 epoch increment fallback.
 */
public interface ResultCacheSpi {

    Optional<CacheEnvelope> get(String cacheKey);

    void put(CacheEnvelope envelope);

    CacheEnvelope getOrCompute(String cacheKey, CacheEnvelope template, long ttlSec, Supplier<Object> loader);

    boolean evictByKey(String cacheKey);

    long evictByPrefix(String keyPrefix);

    long evictByTags(Collection<String> tags, Collection<String> bizDates);

    long evictByNamespace(String namespace);

    long incrementEpoch(String namespace);

    long currentEpoch(String namespace);
}
