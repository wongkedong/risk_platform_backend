package com.jxrisk.app.features.monitoring.runtime;

import com.jxdatamid.spi.infra.CacheEnvelope;
import com.jxdatamid.spi.infra.ResultCacheSpi;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.app.platform.cache.CacheKeyBuilder;
import com.jxrisk.ext.api.DomainEvent;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Supervision overview service. Summaries and trends are cached through the eight-segment
 * cache (TTL 5 minutes) under the default namespace so platform-date advancement (global
 * epoch L3) invalidates them; {@code EVENT_MONITORING_RULE_CHANGED} evicts the overview
 * tags explicitly via L1 precise eviction.
 */
@Service
@ConditionalOnProperty(name = "features.monitoring.enabled", havingValue = "true", matchIfMissing = true)
public class OverviewService {

    public static final long OVERVIEW_TTL_SECONDS = 300L;
    public static final String OVERVIEW_TAG = "monitoring-overview";
    public static final String TENANT_ID = "default";
    public static final String DOMAIN = "monitoring";
    public static final String CACHE_NAME = "overview";

    private final OverviewRepository overviewRepository;
    private final ResultCacheSpi cache;

    public OverviewService(OverviewRepository overviewRepository, ResultCacheSpi cache) {
        this.overviewRepository = overviewRepository;
        this.cache = cache;
    }

    public Map<String, Object> summary(LocalDate bizDate) {
        LocalDate date = bizDate == null ? LocalDate.now() : bizDate;
        String dateText = date.toString();
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("bizDate", dateText);
        params.put("scope", "summary");
        String key = CacheKeyBuilder.build(TENANT_ID, DOMAIN, CACHE_NAME, "summary",
                dateText, "summary", params);
        CacheEnvelope template = new CacheEnvelope(
                key,
                TENANT_ID,
                CacheKeyBuilder.DEFAULT_NAMESPACE_VERSION,
                TENANT_ID,
                DOMAIN,
                CACHE_NAME,
                "summary",
                dateText,
                "summary",
                List.of(dateText),
                List.of(OVERVIEW_TAG, "li_isup_point_val", "dwd_risk_appetite"),
                List.of("li_isup_point_val", "dwd_risk_appetite"),
                CacheKeyBuilder.paramDigest(params),
                Instant.now(),
                OVERVIEW_TTL_SECONDS,
                "1",
                cache.currentEpoch(TENANT_ID),
                null);
        CacheEnvelope envelope = cache.getOrCompute(key, template, OVERVIEW_TTL_SECONDS,
                () -> buildSummary(date));
        Object payload = envelope.payload();
        if (payload instanceof Map<?, ?> map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> result = (Map<String, Object>) map;
            return result;
        }
        return buildSummary(date);
    }

    public List<Map<String, Object>> trend(LocalDate startDate, LocalDate endDate) {
        LocalDate end = endDate == null ? LocalDate.now() : endDate;
        LocalDate start = startDate == null ? end.minusDays(6) : startDate;
        if (start.isAfter(end)) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "开始日期不能晚于结束日期");
        }
        String startText = start.toString();
        String endText = end.toString();
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("startDate", startText);
        params.put("endDate", endText);
        params.put("scope", "trend");
        String key = CacheKeyBuilder.build(TENANT_ID, DOMAIN, CACHE_NAME, "trend",
                endText, startText + "_" + endText, params);
        CacheEnvelope template = new CacheEnvelope(
                key,
                TENANT_ID,
                CacheKeyBuilder.DEFAULT_NAMESPACE_VERSION,
                TENANT_ID,
                DOMAIN,
                CACHE_NAME,
                "trend",
                endText,
                startText + "_" + endText,
                List.of(startText, endText),
                List.of(OVERVIEW_TAG, "li_isup_point_val", "dwd_risk_appetite"),
                List.of("li_isup_point_val", "dwd_risk_appetite"),
                CacheKeyBuilder.paramDigest(params),
                Instant.now(),
                OVERVIEW_TTL_SECONDS,
                "1",
                cache.currentEpoch(TENANT_ID),
                null);
        CacheEnvelope envelope = cache.getOrCompute(key, template, OVERVIEW_TTL_SECONDS,
                () -> buildTrend(start, end));
        Object payload = envelope.payload();
        if (payload instanceof List<?> list) {
            List<Map<String, Object>> result = new ArrayList<>();
            for (Object item : list) {
                if (item instanceof Map<?, ?> map) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> entry = (Map<String, Object>) map;
                    result.add(entry);
                }
            }
            return List.copyOf(result);
        }
        return buildTrend(start, end);
    }

    /**
     * Evicts overview cache entries when monitoring rule configuration changes.
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onDomainEvent(DomainEvent event) {
        if (event == null || !DomainEvent.EVENT_MONITORING_RULE_CHANGED.equals(event.eventType())) {
            return;
        }
        cache.evictByTags(List.of(OVERVIEW_TAG), List.of());
    }

    private Map<String, Object> buildSummary(LocalDate date) {
        OverviewRepository.PointSummary points = overviewRepository.fetchPointSummary(date);
        OverviewRepository.AppetiteSummary appetite = overviewRepository.fetchAppetiteSummary(date);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("bizDate", date.toString());
        result.put("totalCount", points.total());
        result.put("normalCount", points.normal());
        result.put("warningCount", points.warning());
        result.put("approvalCount", points.approval());
        result.put("violationCount", points.violation());
        result.put("warnCount", points.warning());
        result.put("approveCount", points.approval());
        result.put("foulCount", points.violation());
        result.put("portfolioCount", points.portfolioCount());
        result.put("indicatorCount", points.indicatorCount());
        result.put("riskAppetiteTotal", appetite.total());
        result.put("riskAppetiteWarnCount", appetite.warn());
        result.put("riskAppetiteViolateCount", appetite.violate());
        result.put("warningRate", rate(points.warning(), points.total()));
        result.put("approvalRate", rate(points.approval(), points.total()));
        result.put("violationRate", rate(points.violation(), points.total()));
        return result;
    }

    private List<Map<String, Object>> buildTrend(LocalDate start, LocalDate end) {
        Map<LocalDate, OverviewRepository.DailyPointCount> pointMap = new TreeMap<>();
        for (OverviewRepository.DailyPointCount row : overviewRepository.fetchPointTrend(start, end)) {
            if (row.day() != null) {
                pointMap.put(row.day(), row);
            }
        }
        Map<LocalDate, OverviewRepository.DailyAppetiteCount> appetiteMap = new TreeMap<>();
        for (OverviewRepository.DailyAppetiteCount row : overviewRepository.fetchAppetiteTrend(start, end)) {
            if (row.day() != null) {
                appetiteMap.put(row.day(), row);
            }
        }
        Map<LocalDate, Boolean> dates = new TreeMap<>();
        dates.putAll(pointMap.keySet().stream().collect(java.util.stream.Collectors.toMap(d -> d, d -> true)));
        appetiteMap.keySet().forEach(d -> dates.put(d, true));
        List<Map<String, Object>> result = new ArrayList<>();
        for (LocalDate date : dates.keySet()) {
            OverviewRepository.DailyPointCount point = pointMap.get(date);
            OverviewRepository.DailyAppetiteCount appetite = appetiteMap.get(date);
            long total = point == null ? 0L : point.total();
            long normal = point == null ? 0L : point.normal();
            long warning = point == null ? 0L : point.warning();
            long approval = point == null ? 0L : point.approval();
            long violation = point == null ? 0L : point.violation();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("date", date.toString());
            row.put("bizDate", date.toString());
            row.put("totalCount", total);
            row.put("normalCount", normal);
            row.put("warningCount", warning);
            row.put("approvalCount", approval);
            row.put("violationCount", violation);
            row.put("warnCount", warning);
            row.put("approveCount", approval);
            row.put("foulCount", violation);
            row.put("riskAppetiteTotal", appetite == null ? 0L : appetite.total());
            row.put("riskAppetiteWarnCount", appetite == null ? 0L : appetite.warn());
            row.put("riskAppetiteViolateCount", appetite == null ? 0L : appetite.violate());
            result.add(row);
        }
        return List.copyOf(result);
    }

    private static BigDecimal rate(long numerator, long denominator) {
        if (denominator <= 0L) {
            return BigDecimal.ZERO;
        }
        return BigDecimal.valueOf(numerator)
                .divide(BigDecimal.valueOf(denominator), 4, RoundingMode.HALF_UP);
    }
}
