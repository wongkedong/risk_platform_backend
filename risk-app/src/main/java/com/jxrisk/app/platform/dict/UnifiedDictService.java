package com.jxrisk.app.platform.dict;

import com.jxdatamid.spi.infra.CacheEnvelope;
import com.jxdatamid.spi.infra.ResultCacheSpi;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.app.platform.cache.CacheKeyBuilder;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Three-track unified dictionary service backed by the eight-segment cache:
 * {@code v1:{tenantId}:platform:dict:{source}:latest:{code}:{digest}}, TTL 30 minutes.
 */
@Service
public class UnifiedDictService {

    public static final long DICT_TTL_SECONDS = 1800L;
    private static final String TENANT_ID = "default";
    private static final String DOMAIN = "platform";
    private static final String CACHE_NAME = "dict";

    private final UnifiedDictRepository repository;
    private final ResultCacheSpi cache;

    public UnifiedDictService(UnifiedDictRepository repository, ResultCacheSpi cache) {
        this.repository = repository;
        this.cache = cache;
    }

    public List<UnifiedDictRepository.DictItem> getDict(String source, String code) {
        String normalizedSource = UnifiedDictRepository.normalizeSource(source);
        String dictCode = code == null ? "" : code.trim();
        if (dictCode.isEmpty()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "字典编码不能为空");
        }
        String key = cacheKey(normalizedSource, dictCode);
        CacheEnvelope template = new CacheEnvelope(
                key,
                TENANT_ID,
                CacheKeyBuilder.DEFAULT_NAMESPACE_VERSION,
                TENANT_ID,
                DOMAIN,
                CACHE_NAME,
                normalizedSource,
                CacheKeyBuilder.LATEST,
                dictCode,
                List.of(),
                List.of("dict", "dict_" + normalizedSource, dictCode),
                List.of(),
                CacheKeyBuilder.paramDigest(Map.of()),
                Instant.now(),
                DICT_TTL_SECONDS,
                "1",
                cache.currentEpoch(TENANT_ID),
                null);
        CacheEnvelope envelope = cache.getOrCompute(
                key, template, DICT_TTL_SECONDS,
                () -> repository.findBySource(normalizedSource, dictCode));
        Object payload = envelope.payload();
        if (payload instanceof List<?> list) {
            List<UnifiedDictRepository.DictItem> result = new ArrayList<>(list.size());
            for (Object item : list) {
                if (item instanceof UnifiedDictRepository.DictItem dictItem) {
                    result.add(dictItem);
                }
            }
            return List.copyOf(result);
        }
        return List.of();
    }

    public List<BatchDictResult> getBatch(List<DictQuery> queries) {
        if (queries == null || queries.isEmpty()) {
            return List.of();
        }
        List<BatchDictResult> results = new ArrayList<>(queries.size());
        for (DictQuery query : queries) {
            if (query == null) {
                continue;
            }
            String source = query.source();
            String code = query.code();
            List<UnifiedDictRepository.DictItem> items = getDict(source, code);
            results.add(new BatchDictResult(UnifiedDictRepository.normalizeSource(source),
                    code == null ? "" : code.trim(), items));
        }
        return List.copyOf(results);
    }

    public static String cacheKey(String source, String code) {
        String normalizedSource = UnifiedDictRepository.normalizeSource(source);
        String dictCode = code == null ? "" : code.trim();
        return CacheKeyBuilder.build(TENANT_ID, DOMAIN, CACHE_NAME, normalizedSource,
                CacheKeyBuilder.LATEST, dictCode, Map.of());
    }

    public record DictQuery(String source, String code) {
    }

    public record BatchDictResult(String source, String code,
                                  List<UnifiedDictRepository.DictItem> items) {
        public BatchDictResult {
            items = items == null ? List.of() : List.copyOf(items);
        }
    }
}
