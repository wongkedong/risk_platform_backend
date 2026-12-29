package com.jxrisk.app.features.monitoring.config;

import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Indicator definition service owning writes to {@code li_isup_indicator}. All mandatory
 * columns and audit fields are filled automatically before persistence, and every change
 * publishes {@code EVENT_MONITORING_RULE_CHANGED} after commit for L1 invalidation.
 */
@Service
@ConditionalOnProperty(name = "features.monitoring.enabled", havingValue = "true", matchIfMissing = true)
public class IndicatorService {

    private static final List<String> TABLES = List.of("li_isup_indicator");

    private final IndicatorRepository indicatorRepository;
    private final MonitoringEventPublisher eventPublisher;

    public IndicatorService(IndicatorRepository indicatorRepository,
                            MonitoringEventPublisher eventPublisher) {
        this.indicatorRepository = indicatorRepository;
        this.eventPublisher = eventPublisher;
    }

    public List<Map<String, Object>> list(String keyword, String supType, String indType,
                                          String riskCate, int pageNo, int pageSize) {
        int safePageNo = Math.max(1, pageNo);
        int safePageSize = Math.max(1, Math.min(500, pageSize));
        int offset = (safePageNo - 1) * safePageSize;
        List<IndicatorRepository.IndicatorRow> rows =
                indicatorRepository.findPage(keyword, supType, indType, riskCate, offset, safePageSize);
        List<Map<String, Object>> items = new ArrayList<>(rows.size());
        for (IndicatorRepository.IndicatorRow row : rows) {
            items.add(IndicatorRepository.toMap(row));
        }
        return items;
    }

    public Map<String, Object> get(String indId) {
        return IndicatorRepository.toMap(requireIndicator(indId));
    }

    @Transactional
    public Map<String, Object> create(IndicatorRequest request, String operator) {
        if (request == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "指标信息不能为空");
        }
        String indId = isBlank(request.indId())
                ? "IND" + UUID.randomUUID().toString().replace("-", "").substring(0, 29)
                : request.indId().trim();
        if (indenticationExists(indId)) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "指标编号已存在: " + indId);
        }
        String indName = requireText(request.indName(), "指标名称不能为空");
        String indType = requireText(request.indType(), "指标类型不能为空");
        String expr = requireText(request.expr(), "指标表达式不能为空");
        String supType = requireText(request.supType(), "监督类型不能为空");
        LocalDateTime now = LocalDateTime.now();
        String user = normalizedOperator(operator);
        IndicatorRepository.IndicatorRow row = new IndicatorRepository.IndicatorRow(
                indId, indName, indType, expr, supType,
                request.timePoint(), request.supFrequency(), request.supDirection(),
                request.warnCond(), request.approveCond(), request.foulCond(),
                request.isAdjust(), request.adjust(),
                isBlank(request.isEnabled()) ? "是" : request.isEnabled(),
                request.memo(), user, null, now, user, now,
                request.isExcpWhenDivZero(), request.compareDays(), request.isDisplayOriginal(),
                isBlank(request.status()) ? "E" : request.status(),
                request.liIndLabel(), request.indexStyleClassify(), request.adjustcalendar(),
                request.penetrationRule(), request.riskCate(), request.metricProp(),
                request.metricFreq(), request.leadManage(), request.responsibleDepart(),
                request.regulatoryRequire(), request.decimalMethod(), request.indNumber());
        indicatorRepository.insert(row);
        eventPublisher.publishRuleChanged("CREATE", user, TABLES);
        return IndicatorRepository.toMap(row);
    }

    @Transactional
    public Map<String, Object> update(String indId, IndicatorRequest request, String operator) {
        IndicatorRepository.IndicatorRow existing = requireIndicator(indId);
        if (request == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "指标信息不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        String user = normalizedOperator(operator);
        IndicatorRepository.IndicatorRow merged = new IndicatorRepository.IndicatorRow(
                existing.indId(),
                pick(request.indName(), existing.indName()),
                pick(request.indType(), existing.indType()),
                pick(request.expr(), existing.expr()),
                pick(request.supType(), existing.supType()),
                pick(request.timePoint(), existing.timePoint()),
                pick(request.supFrequency(), existing.supFrequency()),
                pick(request.supDirection(), existing.supDirection()),
                pick(request.warnCond(), existing.warnCond()),
                pick(request.approveCond(), existing.approveCond()),
                pick(request.foulCond(), existing.foulCond()),
                pick(request.isAdjust(), existing.isAdjust()),
                request.adjust() != null ? request.adjust() : existing.adjust(),
                pick(request.isEnabled(), existing.isEnabled()),
                pick(request.memo(), existing.memo()),
                existing.createUser(),
                existing.createDept(),
                existing.createTime(),
                user,
                now,
                pick(request.isExcpWhenDivZero(), existing.isExcpWhenDivZero()),
                request.compareDays() != null ? request.compareDays() : existing.compareDays(),
                pick(request.isDisplayOriginal(), existing.isDisplayOriginal()),
                pick(request.status(), existing.status()),
                pick(request.liIndLabel(), existing.liIndLabel()),
                pick(request.indexStyleClassify(), existing.indexStyleClassify()),
                pick(request.adjustcalendar(), existing.adjustcalendar()),
                pick(request.penetrationRule(), existing.penetrationRule()),
                pick(request.riskCate(), existing.riskCate()),
                pick(request.metricProp(), existing.metricProp()),
                pick(request.metricFreq(), existing.metricFreq()),
                pick(request.leadManage(), existing.leadManage()),
                pick(request.responsibleDepart(), existing.responsibleDepart()),
                pick(request.regulatoryRequire(), existing.regulatoryRequire()),
                pick(request.decimalMethod(), existing.decimalMethod()),
                pick(request.indNumber(), existing.indNumber()));
        indicatorRepository.update(merged);
        eventPublisher.publishRuleChanged("UPDATE", user, TABLES);
        return IndicatorRepository.toMap(merged);
    }

    public IndicatorRepository.IndicatorRow requireIndicator(String indId) {
        if (isBlank(indId)) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "指标编号不能为空");
        }
        IndicatorRepository.IndicatorRow row = indicatorRepository.findById(indId.trim());
        if (row == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "指标不存在: " + indId);
        }
        return row;
    }

    private boolean indenticationExists(String indId) {
        return indicatorRepository.findById(indId) != null;
    }

    private static String requireText(String value, String message) {
        if (isBlank(value)) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, message);
        }
        return value.trim();
    }

    private static String normalizedOperator(String operator) {
        return isBlank(operator) ? "system" : operator.trim();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String pick(String requested, String existing) {
        return requested != null ? requested : existing;
    }

    public record IndicatorRequest(
            String indId,
            String indName,
            String indType,
            String expr,
            String supType,
            String timePoint,
            String supFrequency,
            String supDirection,
            String warnCond,
            String approveCond,
            String foulCond,
            String isAdjust,
            Integer adjust,
            String isEnabled,
            String memo,
            String isExcpWhenDivZero,
            Integer compareDays,
            String isDisplayOriginal,
            String status,
            String liIndLabel,
            String indexStyleClassify,
            String adjustcalendar,
            String penetrationRule,
            String riskCate,
            String metricProp,
            String metricFreq,
            String leadManage,
            String responsibleDepart,
            String regulatoryRequire,
            String decimalMethod,
            String indNumber) {
    }
}
