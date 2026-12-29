package com.jxrisk.app.platform.cache;

import com.jxdatamid.spi.infra.CacheEnvelope;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CaffeineResultCacheTest {

    private static final String NAMESPACE = "tenantA-domain";
    private static final String BIZ_DATE = "2026-12-29";

    @Test
    void buildsEightSegmentKeyAndCanonicalDigest() {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("b", new BigDecimal("1.50"));
        params.put("a", LocalDate.of(2026, 12, 29));
        params.put("ignoredNull", null);
        params.put("ignoredEmpty", "");

        String key = CacheKeyBuilder.build("tenant1", "master", "asset", "list", BIZ_DATE, "p1", params);
        List<String> segments = CacheKeyBuilder.split(key);

        assertThat(segments).hasSize(8);
        assertThat(segments.get(0)).isEqualTo("v1");
        assertThat(segments.get(1)).isEqualTo("tenant1");
        assertThat(segments.get(2)).isEqualTo("master");
        assertThat(segments.get(3)).isEqualTo("asset");
        assertThat(segments.get(4)).isEqualTo("list");
        assertThat(segments.get(5)).isEqualTo(BIZ_DATE);
        assertThat(segments.get(6)).isEqualTo("p1");
        assertThat(segments.get(7)).hasSize(16);

        Map<String, Object> reordered = new LinkedHashMap<>();
        reordered.put("a", "2026-12-29");
        reordered.put("b", 1.5);
        assertThat(CacheKeyBuilder.paramDigest(params)).isEqualTo(CacheKeyBuilder.paramDigest(reordered));
        assertThat(CacheKeyBuilder.paramDigest(Map.of("onlyNull", "", "n", "ignored")))
                .isNotEqualTo(CacheKeyBuilder.paramDigest(Map.of()));
        Map<String, Object> ignored = new LinkedHashMap<>();
        ignored.put("x", null);
        ignored.put("y", "");
        assertThat(CacheKeyBuilder.paramDigest(ignored)).isEqualTo(CacheKeyBuilder.paramDigest(Map.of()));
        assertThat(CacheKeyBuilder.canonicalJson(params)).contains("\"a\":\"2026-12-29\"").contains("\"b\":1.5");
    }

    @Test
    void singleFlightLoaderRunsOnceAndL1EvictionTriggersReload() throws Exception {
        CaffeineResultCache cache = new CaffeineResultCache();
        String key = CacheKeyBuilder.build("t1", "master", "asset", "list", BIZ_DATE, "p1", Map.of("p", 1));
        CacheEnvelope template = envelope(key, List.of(BIZ_DATE), List.of("dwd_ast_info"), 120);
        AtomicInteger loaderCalls = new AtomicInteger();
        int threads = 50;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Object>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(() -> {
                    start.await(5, TimeUnit.SECONDS);
                    return cache.getOrCompute(key, template, 120, () -> {
                        loaderCalls.incrementAndGet();
                        try {
                            Thread.sleep(25);
                        } catch (InterruptedException ex) {
                            Thread.currentThread().interrupt();
                        }
                        return "value-v1";
                    }).payload();
                }));
            }
            start.countDown();
            for (Future<Object> future : futures) {
                assertThat(future.get(10, TimeUnit.SECONDS)).isEqualTo("value-v1");
            }
        } finally {
            pool.shutdownNow();
        }
        assertThat(loaderCalls.get()).isEqualTo(1);
        assertThat(cache.size()).isEqualTo(1);

        long evicted = cache.evictByTags(List.of("dwd_ast_info"), List.of(BIZ_DATE));
        assertThat(evicted).isEqualTo(1);
        assertThat(cache.get(key)).isEmpty();

        CacheEnvelope reloaded = cache.getOrCompute(key, template, 120, () -> {
            loaderCalls.incrementAndGet();
            return "value-v2";
        });
        assertThat(loaderCalls.get()).isEqualTo(2);
        assertThat(reloaded.payload()).isEqualTo("value-v2");
    }

    @Test
    void l1EvictionOnlyRemovesMatchingBizDateAndTag() {
        CaffeineResultCache cache = new CaffeineResultCache();
        String keyDate1 = CacheKeyBuilder.build("t1", "master", "asset", "list", "2026-12-29", "p1", Map.of());
        String keyDate2 = CacheKeyBuilder.build("t1", "master", "asset", "list", "2026-12-28", "p1", Map.of());
        cache.put(envelope(keyDate1, List.of("2026-12-29"), List.of("dwd_ast_info"), 120));
        cache.put(envelope(keyDate2, List.of("2026-12-28"), List.of("dwd_ast_info"), 120));

        assertThat(cache.evictByTags(List.of("other_table"), List.of("2026-12-29"))).isZero();
        assertThat(cache.get(keyDate1)).isPresent();
        assertThat(cache.evictByTags(List.of("dwd_ast_info"), List.of("2026-12-29"))).isEqualTo(1);
        assertThat(cache.get(keyDate1)).isEmpty();
        assertThat(cache.get(keyDate2)).isPresent();
    }

    @Test
    void l3EpochIncrementMakesOldEnvelopeStale() {
        CaffeineResultCache cache = new CaffeineResultCache();
        String key = CacheKeyBuilder.build("t1", "master", "asset", "list", BIZ_DATE, "p1", Map.of());
        cache.put(envelope(key, List.of(BIZ_DATE), List.of("dwd_ast_info"), 120));
        assertThat(cache.get(key)).isPresent();

        long newEpoch = cache.incrementEpoch(NAMESPACE);
        assertThat(newEpoch).isEqualTo(1L);
        assertThat(cache.currentEpoch(NAMESPACE)).isEqualTo(1L);
        Optional<CacheEnvelope> stale = cache.get(key);
        assertThat(stale).isEmpty();

        CacheEnvelope recomputed = cache.getOrCompute(
                key, envelope(key, List.of(BIZ_DATE), List.of("dwd_ast_info"), 120), 120, () -> "fresh");
        assertThat(recomputed.epoch()).isEqualTo(1L);
        assertThat(recomputed.payload()).isEqualTo("fresh");
    }

    @Test
    void negativeCacheUsesShortTtlAndRepeatedNullDoesNotCallLoader() {
        CaffeineResultCache cache = new CaffeineResultCache();
        String key = CacheKeyBuilder.build("t1", "master", "asset", "list", BIZ_DATE, "p-neg", Map.of());
        CacheEnvelope template = envelope(key, List.of(BIZ_DATE), List.of("dwd_ast_info"), 120);
        AtomicInteger calls = new AtomicInteger();

        CacheEnvelope first = cache.getOrCompute(key, template, 120, () -> {
            calls.incrementAndGet();
            return null;
        });
        assertThat(first.payload()).isNull();
        assertThat(first.ttlSec()).isEqualTo(30L);
        assertThat(first.sourceVersion()).isEqualTo("negative");

        CacheEnvelope second = cache.getOrCompute(key, template, 120, () -> {
            calls.incrementAndGet();
            return "not-called";
        });
        assertThat(calls.get()).isEqualTo(1);
        assertThat(second.payload()).isNull();
    }

    @Test
    void failedLoaderIsNegativeCachedBriefly() {
        CaffeineResultCache cache = new CaffeineResultCache();
        String key = CacheKeyBuilder.build("t1", "master", "asset", "list", BIZ_DATE, "p-fail", Map.of());
        CacheEnvelope template = envelope(key, List.of(BIZ_DATE), List.of("dwd_ast_info"), 120);
        AtomicInteger calls = new AtomicInteger();

        assertThatThrownBy(() -> cache.getOrCompute(key, template, 120, () -> {
            calls.incrementAndGet();
            throw new IllegalStateException("upstream down");
        })).isInstanceOf(IllegalStateException.class);

        CacheEnvelope negative = cache.getOrCompute(key, template, 120, () -> {
            calls.incrementAndGet();
            return "value";
        });
        assertThat(calls.get()).isEqualTo(1);
        assertThat(negative.payload()).isNull();
        assertThat(negative.ttlSec()).isEqualTo(30L);
    }

    @Test
    void prefixNamespaceEvictionAndLocalLockWork() {
        CaffeineResultCache cache = new CaffeineResultCache();
        String k1 = CacheKeyBuilder.build("t1", "d1", "c1", "s1", BIZ_DATE, "p1", Map.of());
        String k2 = CacheKeyBuilder.build("t2", "d1", "c1", "s1", BIZ_DATE, "p1", Map.of());
        cache.put(envelope(k1, List.of(BIZ_DATE), List.of(), 120));
        cache.put(envelope(k2, List.of(BIZ_DATE), List.of(), 120));
        assertThat(cache.evictByPrefix("v1:t1:")).isEqualTo(1);
        assertThat(cache.get(k1)).isEmpty();
        assertThat(cache.get(k2)).isPresent();
        assertThat(cache.evictByNamespace(NAMESPACE)).isEqualTo(1);
        assertThat(cache.get(k2)).isEmpty();

        LocalDistributedLock lock = new LocalDistributedLock();
        try (var handle = lock.acquire("k", Duration.ofMillis(100), Duration.ofSeconds(2))) {
            assertThat(handle.isHeld()).isTrue();
            assertThat(lock.tryAcquire("k", Duration.ofSeconds(1))).isEmpty();
        }
        assertThat(lock.tryAcquire("k", Duration.ofSeconds(1))).isPresent();
    }

    private static CacheEnvelope envelope(String key, List<String> bizDates, List<String> tags, long ttlSec) {
        return new CacheEnvelope(
                key,
                NAMESPACE,
                "v1",
                "t1",
                "master",
                "asset",
                "list",
                bizDates.isEmpty() ? "latest" : bizDates.get(0),
                "p1",
                bizDates,
                tags,
                tags,
                CacheKeyBuilder.paramDigest(Map.of()),
                Instant.now(),
                ttlSec,
                "1",
                0L,
                null);
    }
}
