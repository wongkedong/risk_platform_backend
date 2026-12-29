package com.jxrisk.app.features.monitoring.config;

import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Indicator parameter command service. Owns all writes to {@code li_isup_indicator_para},
 * {@code li_isup_indicator_para_dtl} (MySQL SSOT) and {@code li_isup_fix_recode}.
 * Downstream components such as visual configuration must call this service instead of
 * writing the parameter repository directly.
 */
@Service
@ConditionalOnProperty(name = "features.monitoring.enabled", havingValue = "true", matchIfMissing = true)
public class IndicatorParamService {

    private static final List<String> TABLES = List.of(
            "li_isup_indicator_para", "li_isup_indicator_para_dtl", "li_isup_fix_recode");

    private final IndicatorParamRepository repository;
    private final MonitoringEventPublisher eventPublisher;

    public IndicatorParamService(IndicatorParamRepository repository,
                                 MonitoringEventPublisher eventPublisher) {
        this.repository = repository;
        this.eventPublisher = eventPublisher;
    }

    public List<ParamView> listParams(String paraCode) {
        List<ParamView> views = new ArrayList<>();
        for (IndicatorParamRepository.ParamRow row : repository.findParams()) {
            if (paraCode != null && !paraCode.isBlank() && !row.paraCode().equals(paraCode.trim())) {
                continue;
            }
            views.add(toView(row));
        }
        return List.copyOf(views);
    }

    public ParamView getParam(String paraCode) {
        return toView(requireParam(paraCode));
    }

    public List<FixRecordView> listFixRecords(String paraCode) {
        List<FixRecordView> views = new ArrayList<>();
        for (IndicatorParamRepository.FixRecordRow row : repository.findFixRecords(paraCode)) {
            views.add(toFixView(row));
        }
        return List.copyOf(views);
    }

    @Transactional
    public ParamView upsertParam(IndicatorParamRequest request, String operator) {
        if (request == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "指标参数不能为空");
        }
        String paraCode = requireText(request.paraCode(), "参数代码不能为空");
        String paraName = requireText(request.paraName(), "参数名称不能为空");
        String isForbid = requireText(request.isForbid(), "是否禁(可)投类不能为空");
        LocalDateTime now = LocalDateTime.now();
        String user = normalizedOperator(operator);
        IndicatorParamRepository.ParamRow existing = repository.findParam(paraCode);
        IndicatorParamRepository.ParamRow row = new IndicatorParamRepository.ParamRow(
                paraCode,
                paraName,
                isForbid,
                request.forbidEnum(),
                existing == null ? user : existing.createUser(),
                existing == null ? null : existing.createDept(),
                existing == null ? now : existing.createTime(),
                user,
                now,
                request.modelCode(),
                request.modelValue(),
                isBlank(request.isUpRedis()) ? "Y" : request.isUpRedis(),
                request.paramDataType());
        if (existing == null) {
            repository.insertParam(row);
        } else {
            repository.updateParam(row);
        }

        if (request.details() != null) {
            for (DetailRequest detail : request.details()) {
                upsertDetail(paraCode, detail, user, now);
            }
        }
        if (request.fixRecords() != null) {
            for (FixRecordRequest fix : request.fixRecords()) {
                upsertFixRecord(paraCode, fix, user, now);
            }
        }
        eventPublisher.publishRuleChanged(existing == null ? "CREATE" : "UPDATE", user, TABLES);
        return toView(row);
    }

    /**
     * Narrow command used by visual configuration to update a single parameter detail.
     */
    @Transactional
    public ParamView upsertParamDetail(String paraCode, String granularity,
                                       String displayType, String content,
                                       String operator) {
        IndicatorParamRepository.ParamRow existing = repository.findParam(paraCode);
        if (existing == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "参数不存在: " + paraCode);
        }
        String user = normalizedOperator(operator);
        LocalDateTime now = LocalDateTime.now();
        upsertDetail(paraCode, new DetailRequest(granularity, displayType, content, null, null), user, now);
        eventPublisher.publishRuleChanged("UPDATE_DETAIL", user, TABLES);
        return toView(existing);
    }

    private void upsertDetail(String paraCode, DetailRequest detail, String user, LocalDateTime now) {
        if (detail == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "参数明细不能为空");
        }
        String granularity = requireText(detail.paraGranularity(), "参数粒度不能为空");
        String displayType = requireText(detail.paraDisplayType(), "参数实现类型不能为空");
        String content = requireText(detail.content(), "参数内容不能为空");
        IndicatorParamRepository.DetailRow existing = repository.findDetail(paraCode, granularity);
        IndicatorParamRepository.DetailRow row = new IndicatorParamRepository.DetailRow(
                paraCode,
                granularity,
                displayType,
                content,
                detail.redisField(),
                detail.isFreshCanTrd(),
                existing == null ? user : existing.createUser(),
                existing == null ? null : existing.createDept(),
                existing == null ? now : existing.createTime(),
                user,
                now);
        if (existing == null) {
            repository.insertDetail(row);
        } else {
            repository.updateDetail(row);
        }
    }

    private void upsertFixRecord(String paraCode, FixRecordRequest fix, String user, LocalDateTime now) {
        if (fix == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "固定值参数明细不能为空");
        }
        String content = requireText(fix.content(), "固定值内容不能为空");
        LocalDateTime validDate = MonitoringTimes.parseDateTime(fix.validDate());
        if (validDate == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "固定值有效日期不能为空");
        }
        LocalDateTime notifyDate = MonitoringTimes.parseDateTime(fix.notifyDate());
        IndicatorParamRepository.FixRecordRow existing =
                repository.findFixRecord(paraCode, validDate);
        IndicatorParamRepository.FixRecordRow row = new IndicatorParamRepository.FixRecordRow(
                paraCode,
                content,
                validDate,
                notifyDate,
                existing == null ? user : existing.createUser(),
                existing == null ? null : existing.createDept(),
                existing == null ? now : existing.createTime(),
                user,
                now);
        if (existing == null) {
            repository.insertFixRecord(row);
        } else {
            repository.updateFixRecord(row);
        }
    }

    private IndicatorParamRepository.ParamRow requireParam(String paraCode) {
        if (isBlank(paraCode)) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "参数代码不能为空");
        }
        IndicatorParamRepository.ParamRow row = repository.findParam(paraCode.trim());
        if (row == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "参数不存在: " + paraCode);
        }
        return row;
    }

    private ParamView toView(IndicatorParamRepository.ParamRow row) {
        List<DetailView> details = new ArrayList<>();
        for (IndicatorParamRepository.DetailRow detail : repository.findDetails(row.paraCode())) {
            details.add(new DetailView(detail.paraGranularity(), detail.paraDisplayType(), detail.content(),
                    detail.redisField(), detail.isFreshCanTrd(), detail.createUser(), detail.createTime(),
                    detail.updateUser(), detail.updateTime()));
        }
        List<FixRecordView> fixes = new ArrayList<>();
        for (IndicatorParamRepository.FixRecordRow fix : repository.findFixRecords(row.paraCode())) {
            fixes.add(toFixView(fix));
        }
        return new ParamView(row.paraCode(), row.paraName(), row.isForbid(), row.forbidEnum(),
                row.modelCode(), row.modelValue(), row.isUpRedis(), row.paramDataType(),
                row.createUser(), row.createDept(), row.createTime(),
                row.updateUser(), row.updateTime(), details, fixes);
    }

    private static FixRecordView toFixView(IndicatorParamRepository.FixRecordRow row) {
        return new FixRecordView(row.paraCode(), row.content(), row.validDate(), row.notifyDate(),
                row.createUser(), row.createDept(), row.createTime(), row.updateUser(), row.updateTime());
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

    public record IndicatorParamRequest(
            String paraCode,
            String paraName,
            String isForbid,
            String forbidEnum,
            String modelCode,
            String modelValue,
            String isUpRedis,
            String paramDataType,
            List<DetailRequest> details,
            List<FixRecordRequest> fixRecords) {
    }

    public record DetailRequest(
            String paraGranularity,
            String paraDisplayType,
            String content,
            String redisField,
            String isFreshCanTrd) {
    }

    public record FixRecordRequest(
            String content,
            String validDate,
            String notifyDate) {
    }

    public record DetailView(
            String paraGranularity,
            String paraDisplayType,
            String content,
            String redisField,
            String isFreshCanTrd,
            String createUser,
            LocalDateTime createTime,
            String updateUser,
            LocalDateTime updateTime) {
    }

    public record FixRecordView(
            String paraCode,
            String content,
            LocalDateTime validDate,
            LocalDateTime notifyDate,
            String createUser,
            String createDept,
            LocalDateTime createTime,
            String updateUser,
            LocalDateTime updateTime) {
    }

    public record ParamView(
            String paraCode,
            String paraName,
            String isForbid,
            String forbidEnum,
            String modelCode,
            String modelValue,
            String isUpRedis,
            String paramDataType,
            String createUser,
            String createDept,
            LocalDateTime createTime,
            String updateUser,
            LocalDateTime updateTime,
            List<DetailView> details,
            List<FixRecordView> fixRecords) {
    }
}
