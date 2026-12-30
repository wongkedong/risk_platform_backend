package com.jxrisk.app.features.performance.winrate;

import com.jxdatamid.spi.infra.CacheEnvelope;
import com.jxdatamid.spi.infra.ResultCacheSpi;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.app.platform.cache.CacheKeyBuilder;
import com.jxrisk.ext.api.DomainEvent;
import com.jxrisk.ext.api.ErrorCode;
import com.jxrisk.ext.api.PageResult;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Supplier;

/**
 * Performance and win-rate analysis service. Reads the three wide ClickHouse daily
 * tables with explicit column projection and caches results through the unified
 * eight-segment cache (TTL 10 minutes). Cache entries are invalidated by L3 epoch when
 * the platform business date advances and by L1 tag eviction on
 * {@code EVENT_PERFORMANCE_CONFIG_CHANGED}.
 *
 * <p>Legacy lock note (1A): the read-only legacy mapper XMLs under
 * {@code api/ptlwinrateanalysis} only query {@code cfg_ptl_cycle}, {@code dwd_ptl_info}
 * and {@code tm_sttc_datadict}; they contain no embedded wide-table SQL. Production
 * win-rate metrics therefore remain locked to the Phase 3C delta DDL columns of
 * {@code tag_ptl_perform_daily}, {@code tag_ptl_risk_daily} and
 * {@code tag_ptl_fin_daily} exactly as declared in the Phase 3C specification.</p>
 */
@Service
@ConditionalOnProperty(name = "features.performance.enabled", havingValue = "true", matchIfMissing = true)
public class WinRateService {

    public static final long CACHE_TTL_SECONDS = 600L;
    public static final String WINRATE_TAG = "performance-winrate";
    public static final String TENANT_ID = "default";
    public static final String DOMAIN = "performance";
    public static final String CACHE_NAME = "winrate";

    private static final List<String> CACHE_TAGS = List.of(
            WINRATE_TAG, WinRateRepository.TABLE_PERFORM,
            WinRateRepository.TABLE_RISK, WinRateRepository.TABLE_FIN);
    private static final List<String> CACHE_MODEL_REFS = List.of(
            WinRateRepository.TABLE_PERFORM, WinRateRepository.TABLE_RISK,
            WinRateRepository.TABLE_FIN);

    private final WinRateRepository repository;
    private final ResultCacheSpi cache;

    public WinRateService(WinRateRepository repository, ResultCacheSpi cache) {
        this.repository = repository;
        this.cache = cache;
    }

    public List<Map<String, Object>> summary(List<String> portIds, LocalDate bizDate) {
        List<String> normalizedIds = normalizePortIds(portIds);
        LocalDate effectiveDate = bizDate == null ? LocalDate.now() : bizDate;
        LocalDate filterDate = bizDate;
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("portIds", normalizedIds);
        params.put("bizDate", effectiveDate.toString());
        String primaryKey = normalizedIds.isEmpty() ? "_" : String.join(",", normalizedIds);
        String key = cacheKey("summary", effectiveDate.toString(), primaryKey, params);
        Object payload = cached(key, "summary", effectiveDate.toString(), primaryKey, params,
                List.of(effectiveDate.toString()),
                () -> buildSummary(normalizedIds, filterDate, effectiveDate));
        return asMapList(payload);
    }

    public List<Map<String, Object>> timeseries(String portId, LocalDate startDate, LocalDate endDate) {
        if (portId == null || portId.isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "portId 不能为空");
        }
        String normalizedPortId = portId.trim();
        LocalDate end = endDate == null ? LocalDate.now() : endDate;
        LocalDate start = startDate == null ? end.minusMonths(1) : startDate;
        if (start.isAfter(end)) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "开始日期不能晚于结束日期");
        }
        String startText = start.toString();
        String endText = end.toString();
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("portId", normalizedPortId);
        params.put("startDate", startText);
        params.put("endDate", endText);
        String primaryKey = normalizedPortId + "_" + startText + "_" + endText;
        String key = cacheKey("timeseries", endText, primaryKey, params);
        Object payload = cached(key, "timeseries", endText, primaryKey, params,
                List.of(startText, endText), () -> buildTimeseries(normalizedPortId, start, end));
        return asMapList(payload);
    }

    public PageResult<Map<String, Object>> metrics(List<String> portIds, LocalDate startDate,
                                                   LocalDate endDate, int pageNo, int pageSize) {
        List<String> normalizedIds = normalizePortIds(portIds);
        int safePage = Math.max(1, pageNo);
        int safeSize = Math.max(1, Math.min(500, pageSize));
        String startText = startDate == null ? "" : startDate.toString();
        String endText = endDate == null ? "" : endDate.toString();
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("portIds", normalizedIds);
        params.put("startDate", startText);
        params.put("endDate", endText);
        params.put("pageNo", safePage);
        params.put("pageSize", safeSize);
        String primaryKey = (normalizedIds.isEmpty() ? "_" : String.join(",", normalizedIds))
                + "_" + startText + "_" + endText + "_" + safePage + "_" + safeSize;
        String bizDate = endText.isEmpty() ? LocalDate.now().toString() : endText;
        String key = cacheKey("metrics", bizDate, primaryKey, params);
        List<String> dates = new ArrayList<>();
        if (!startText.isEmpty()) {
            dates.add(startText);
        }
        if (!endText.isEmpty()) {
            dates.add(endText);
        }
        Object payload = cached(key, "metrics", bizDate, primaryKey, params, dates,
                () -> buildMetrics(normalizedIds, startDate, endDate, safePage, safeSize));
        if (payload instanceof PageResult<?> pageResult) {
            @SuppressWarnings("unchecked")
            PageResult<Map<String, Object>> result = (PageResult<Map<String, Object>>) pageResult;
            return result;
        }
        return buildMetrics(normalizedIds, startDate, endDate, safePage, safeSize);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onDomainEvent(DomainEvent event) {
        if (event == null) {
            return;
        }
        if (DomainEvent.EVENT_PERFORMANCE_CONFIG_CHANGED.equals(event.eventType())) {
            cache.evictByTags(List.of(WINRATE_TAG), List.of());
        }
    }

    private List<Map<String, Object>> buildSummary(List<String> portIds, LocalDate filterDate,
                                                   LocalDate bizDate) {
        Map<String, Map<String, Object>> byPort = new TreeMap<>();
        for (Map<String, Object> row : repository.findPerformSummary(portIds, filterDate)) {
            String portId = text(row.get("PORT_ID"));
            if (portId == null) {
                continue;
            }
            Map<String, Object> merged = byPort.computeIfAbsent(portId, key -> new LinkedHashMap<>());
            if (merged.isEmpty()) {
                merged.putAll(camelView(row));
                merged.put("portId", portId);
                merged.put("bizDate", bizDate.toString());
            }
        }
        mergeLatest(byPort, repository.findRiskSummary(portIds, filterDate), null);
        mergeLatest(byPort, repository.findFinSummary(portIds, filterDate), null);
        List<Map<String, Object>> result = new ArrayList<>(byPort.values());
        return List.copyOf(result);
    }

    private void mergeLatest(Map<String, Map<String, Object>> target,
                             List<Map<String, Object>> rows,
                             String scopePrefix) {
        Map<String, Map<String, Object>> seen = new TreeMap<>();
        for (Map<String, Object> row : rows) {
            String portId = text(row.get("PORT_ID"));
            if (portId == null || seen.containsKey(portId)) {
                continue;
            }
            String validDate = text(row.get("VALID_DATE"));
            seen.put(portId, row);
            Map<String, Object> base = target.computeIfAbsent(portId, key -> {
                Map<String, Object> created = new LinkedHashMap<>();
                created.put("portId", portId);
                created.put("validDate", validDate);
                return created;
            });
            if (!base.containsKey("validDate") || base.get("validDate") == null) {
                base.put("validDate", validDate);
            }
            for (Map.Entry<String, Object> entry : camelView(row).entrySet()) {
                String key = entry.getKey();
                if ("portId".equals(key) || "validDate".equals(key)) {
                    continue;
                }
                base.putIfAbsent(key, entry.getValue());
            }
        }
    }

    private List<Map<String, Object>> buildTimeseries(String portId, LocalDate startDate, LocalDate endDate) {
        Map<String, Map<String, Object>> byDate = new TreeMap<>();
        for (Map<String, Object> row : repository.findTimeseriesFin(portId, startDate, endDate)) {
            String date = text(row.get("VALID_DATE"));
            if (date == null) {
                continue;
            }
            Map<String, Object> target = byDate.computeIfAbsent(date, key -> new LinkedHashMap<>());
            target.put("portId", portId);
            target.put("validDate", date);
            copyMetrics(row, target);
        }
        for (Map<String, Object> row : repository.findTimeseriesPerform(portId, startDate, endDate)) {
            String date = text(row.get("VALID_DATE"));
            if (date == null) {
                continue;
            }
            Map<String, Object> target = byDate.computeIfAbsent(date, key -> {
                Map<String, Object> created = new LinkedHashMap<>();
                created.put("portId", portId);
                created.put("validDate", date);
                return created;
            });
            copyMetrics(row, target);
        }
        for (Map<String, Object> row : repository.findTimeseriesRisk(portId, startDate, endDate)) {
            String date = text(row.get("VALID_DATE"));
            if (date == null) {
                continue;
            }
            Map<String, Object> target = byDate.computeIfAbsent(date, key -> {
                Map<String, Object> created = new LinkedHashMap<>();
                created.put("portId", portId);
                created.put("validDate", date);
                return created;
            });
            copyMetrics(row, target);
        }
        List<Map<String, Object>> result = new ArrayList<>(byDate.values());
        return List.copyOf(result);
    }

    private static void copyMetrics(Map<String, Object> row, Map<String, Object> target) {
        for (Map.Entry<String, Object> entry : camelView(row).entrySet()) {
            String key = entry.getKey();
            if ("portId".equals(key) || "validDate".equals(key)) {
                continue;
            }
            target.putIfAbsent(key, entry.getValue());
        }
    }

    private PageResult<Map<String, Object>> buildMetrics(List<String> portIds, LocalDate startDate,
                                                         LocalDate endDate, int pageNo, int pageSize) {
        long total = repository.countMetrics(portIds, startDate, endDate);
        List<Map<String, Object>> performRows = repository.findPerformMetrics(portIds, startDate, endDate);
        Map<String, Map<String, Object>> performByKey = new LinkedHashMap<>();
        for (Map<String, Object> row : performRows) {
            performByKey.put(rowKey(row.get("PORT_ID"), row.get("VALID_DATE")), row);
        }
        List<Map<String, Object>> items = new ArrayList<>();
        if (total == 0L && !performRows.isEmpty()) {
            total = performRows.size();
            int from = Math.min((pageNo - 1) * pageSize, performRows.size());
            int to = Math.min(from + pageSize, performRows.size());
            for (Map<String, Object> row : performRows.subList(from, to)) {
                items.add(camelView(row));
            }
            return PageResult.of(items, total, pageNo, pageSize);
        }
        for (Map<String, Object> row : repository.findMetricsPage(portIds, startDate, endDate,
                (pageNo - 1) * pageSize, pageSize)) {
            Map<String, Object> view = camelView(row);
            Map<String, Object> perform = performByKey.get(rowKey(row.get("PORT_ID"), row.get("VALID_DATE")));
            if (perform != null) {
                for (Map.Entry<String, Object> entry : camelView(perform).entrySet()) {
                    view.putIfAbsent(entry.getKey(), entry.getValue());
                }
            }
            items.add(view);
        }
        return PageResult.of(items, total, pageNo, pageSize);
    }

    private static String rowKey(Object portId, Object validDate) {
        return String.valueOf(portId) + "|" + String.valueOf(validDate);
    }

    private Object cached(String cacheKey, String scope, String bizDate, String primaryKey,
                          Map<String, Object> params, List<String> bizDates, Supplier<Object> loader) {
        CacheEnvelope template = new CacheEnvelope(
                cacheKey,
                TENANT_ID,
                CacheKeyBuilder.DEFAULT_NAMESPACE_VERSION,
                TENANT_ID,
                DOMAIN,
                CACHE_NAME,
                scope,
                bizDate,
                primaryKey,
                bizDates,
                CACHE_TAGS,
                CACHE_MODEL_REFS,
                CacheKeyBuilder.paramDigest(params),
                Instant.now(),
                CACHE_TTL_SECONDS,
                "1",
                cache.currentEpoch(TENANT_ID),
                null);
        CacheEnvelope envelope = cache.getOrCompute(cacheKey, template, CACHE_TTL_SECONDS, loader);
        return envelope == null ? null : envelope.payload();
    }

    private static String cacheKey(String scope, String bizDate, String primaryKey,
                                   Map<String, Object> params) {
        return CacheKeyBuilder.build(TENANT_ID, DOMAIN, CACHE_NAME, scope, bizDate, primaryKey, params);
    }

    private static List<String> normalizePortIds(List<String> portIds) {
        if (portIds == null || portIds.isEmpty()) {
            return List.of();
        }
        List<String> normalized = new ArrayList<>();
        for (String raw : portIds) {
            if (raw == null) {
                continue;
            }
            for (String part : raw.split(",")) {
                String value = part.trim();
                if (!value.isEmpty() && !normalized.contains(value)) {
                    normalized.add(value);
                }
            }
        }
        return List.copyOf(normalized);
    }

    private static List<Map<String, Object>> asMapList(Object payload) {
        if (!(payload instanceof List<?> list)) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>(list.size());
        for (Object item : list) {
            if (item instanceof Map<?, ?> map) {
                Map<String, Object> entry = new LinkedHashMap<>();
                map.forEach((key, value) -> entry.put(String.valueOf(key), value));
                result.add(entry);
            }
        }
        return List.copyOf(result);
    }

    public static Map<String, Object> camelView(Map<String, Object> row) {
        Map<String, Object> view = new LinkedHashMap<>();
        if (row == null) {
            return view;
        }
        for (Map.Entry<String, Object> entry : row.entrySet()) {
            if (entry.getKey() != null) {
                view.put(snakeToCamel(entry.getKey()), entry.getValue());
            }
        }
        return view;
    }

    public static String snakeToCamel(String key) {
        String[] parts = key.split("_");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i];
            if (part.isEmpty()) {
                continue;
            }
            if (i == 0) {
                sb.append(part.toLowerCase(Locale.ROOT));
            } else if (Character.isDigit(part.charAt(0))) {
                sb.append(part);
            } else {
                sb.append(Character.toUpperCase(part.charAt(0)));
                if (part.length() > 1) {
                    sb.append(part.substring(1).toLowerCase(Locale.ROOT));
                }
            }
        }
        return sb.toString();
    }

    private static String text(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() || "null".equalsIgnoreCase(text) ? null : text;
    }
}
