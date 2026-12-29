package com.jxrisk.app.features.monitoring.config;

import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Individuation configuration service (conditions, condition lines/custom definitions,
 * special stages, excluded assets and unites). Automatically fills mandatory columns and
 * audit fields, and publishes {@code EVENT_MONITORING_RULE_CHANGED} after commit.
 */
@Service
@ConditionalOnProperty(name = "features.monitoring.enabled", havingValue = "true", matchIfMissing = true)
public class IndividuationService {

    private static final List<String> CONDITION_TABLES = List.of(
            "li_individ_condition", "li_individ_condition_custom", "li_individ_condition_line",
            "li_individ_unite");
    private static final List<String> STAGE_TABLES = List.of("li_individ_special_stage");
    private static final List<String> ASSET_DEL_TABLES = List.of("li_individ_asset_del");

    private final IndividuationRepository repository;
    private final MonitoringEventPublisher eventPublisher;

    public IndividuationService(IndividuationRepository repository,
                                MonitoringEventPublisher eventPublisher) {
        this.repository = repository;
        this.eventPublisher = eventPublisher;
    }

    public List<Map<String, Object>> listConditions(String prtBagId, String indId) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (IndividuationRepository.ConditionRow row : repository.findConditions(prtBagId, indId)) {
            items.add(toView(row));
        }
        return List.copyOf(items);
    }

    public List<Map<String, Object>> listConditionLines(String prtBagId, String indId) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (IndividuationRepository.LineRow row : repository.findLines(prtBagId, indId)) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("conditionId", row.conditionId());
            map.put("prtBagId", row.prtBagId());
            map.put("indId", row.indId());
            map.put("conditionItem", row.conditionItem());
            map.put("controlType", row.controlType());
            map.put("valueStr", row.valueStr());
            map.put("valueEnd", row.valueEnd());
            map.put("warnCond", row.warnCond());
            map.put("approveCond", row.approveCond());
            map.put("foulCond", row.foulCond());
            map.put("isBagCalc", row.isBagCalc());
            items.add(map);
        }
        return List.copyOf(items);
    }

    public List<Map<String, Object>> listCustomConditions() {
        // custom definitions are loaded on demand by createCondition; expose via repository query not needed
        return List.of();
    }

    @Transactional
    public Map<String, Object> createCondition(IndividuationConditionRequest request, String operator) {
        if (request == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "个性化条件不能为空");
        }
        String conditionId = isBlank(request.conditionId())
                ? "CND" + UUID.randomUUID().toString().replace("-", "").substring(0, 29)
                : request.conditionId().trim();
        String prtBagId = requireText(request.prtBagId(), "组合(包)代码不能为空");
        String indId = requireText(request.indId(), "指标编号不能为空");
        String conditionItem = requireText(request.conditionItem(), "条件项不能为空");
        String controlType = requireText(request.controlType(), "控制类型不能为空");
        if (request.valueStr() == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "数值(起)不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        String user = normalizedOperator(operator);
        IndividuationRepository.ConditionRow existing = repository.findCondition(conditionId);
        IndividuationRepository.ConditionRow row = new IndividuationRepository.ConditionRow(
                conditionId, prtBagId, indId, conditionItem, controlType,
                request.valueStr(), request.valueEnd(),
                existing == null ? user : existing.createUser(),
                existing == null ? null : existing.createDept(),
                existing == null ? now : existing.createTime(),
                user, now);
        if (existing == null) {
            repository.insertCondition(row);
        } else {
            repository.updateCondition(row);
        }

        if (request.custom() != null) {
            upsertCustom(request.custom(), user, now);
        }
        if (request.lines() != null) {
            for (ConditionLineRequest line : request.lines()) {
                insertLine(prtBagId, indId, conditionId, line, user, now);
            }
        }
        if (request.unite() != null) {
            insertUnite(request.unite(), user, now);
        }
        eventPublisher.publishRuleChanged(existing == null ? "CREATE" : "UPDATE", user, CONDITION_TABLES);
        return toView(row);
    }

    private void upsertCustom(CustomConditionRequest custom, String user, LocalDateTime now) {
        String item = requireText(custom.conditionItem(), "条件代码不能为空");
        String name = requireText(custom.conditionName(), "条件名称不能为空");
        String unit = requireText(custom.conditionUnit(), "单位不能为空");
        String type = requireText(custom.conditionType(), "类型不能为空");
        String content = requireText(custom.content(), "内容不能为空");
        IndividuationRepository.CustomRow existing = repository.findCustom(item);
        IndividuationRepository.CustomRow row = new IndividuationRepository.CustomRow(
                item, name, unit, type, content,
                existing == null ? user : existing.createUser(),
                existing == null ? null : existing.createDept(),
                existing == null ? now : existing.createTime(),
                user, now);
        if (existing == null) {
            repository.insertCustom(row);
        } else {
            repository.updateCustom(row);
        }
    }

    private void insertLine(String prtBagId, String indId, String defaultId,
                            ConditionLineRequest line, String user, LocalDateTime now) {
        if (line == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "条件阈值行不能为空");
        }
        String lineId = isBlank(line.conditionId())
                ? "CLN" + UUID.randomUUID().toString().replace("-", "").substring(0, 29)
                : line.conditionId().trim();
        repository.insertLine(new IndividuationRepository.LineRow(
                lineId,
                prtBagId,
                indId,
                requireText(line.conditionItem(), "条件项不能为空"),
                requireText(line.controlType(), "控制类型不能为空"),
                line.valueStr() == null ? BigDecimal.ZERO : line.valueStr(),
                line.valueEnd(), line.warnCond(), line.approveCond(), line.foulCond(),
                line.isBagCalc(), user, null, now, user, now));
    }

    public List<Map<String, Object>> listSpecialStages(String prtBagId, String indId) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (IndividuationRepository.SpecialStageRow row : repository.findSpecialStages(prtBagId, indId)) {
            items.add(toStageView(row));
        }
        return List.copyOf(items);
    }

    @Transactional
    public Map<String, Object> createSpecialStage(SpecialStageRequest request, String operator) {
        if (request == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "特殊阶段不能为空");
        }
        String uniteId = isBlank(request.uniteId())
                ? "STG" + UUID.randomUUID().toString().replace("-", "").substring(0, 29)
                : request.uniteId().trim();
        String prtBagId = requireText(request.prtBagId(), "组合(包)代码不能为空");
        String indId = requireText(request.indId(), "指标编号不能为空");
        LocalDateTime startDate = MonitoringTimes.parseDateTime(request.startDate());
        LocalDateTime endDate = MonitoringTimes.parseDateTime(request.endDate());
        if (startDate == null || endDate == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "特殊阶段开始/结束日期不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        String user = normalizedOperator(operator);
        IndividuationRepository.SpecialStageRow row = new IndividuationRepository.SpecialStageRow(
                uniteId, prtBagId, indId, startDate, endDate,
                request.uniteType(), request.finprodId(),
                request.warnCond(), request.approveCond(), request.foulCond(),
                user, null, now, user, now);
        repository.insertSpecialStage(row);
        eventPublisher.publishRuleChanged("CREATE", user, STAGE_TABLES);
        return toStageView(row);
    }

    public List<Map<String, Object>> listExcludedAssets(String prtBagId, String indId) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (IndividuationRepository.AssetDelRow row : repository.findExcludedAssets(prtBagId, indId)) {
            items.add(toAssetDelView(row));
        }
        return List.copyOf(items);
    }

    @Transactional
    public Map<String, Object> createExcludedAsset(ExcludedAssetRequest request, String operator) {
        if (request == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "剔除资产不能为空");
        }
        String delId = isBlank(request.delId())
                ? "DEL" + UUID.randomUUID().toString().replace("-", "").substring(0, 29)
                : request.delId().trim();
        String prtBagId = requireText(request.prtBagId(), "组合(包)代码不能为空");
        String indId = requireText(request.indId(), "指标编号不能为空");
        LocalDateTime startDate = MonitoringTimes.parseDateTime(request.startDate());
        LocalDateTime endDate = MonitoringTimes.parseDateTime(request.endDate());
        if (startDate == null || endDate == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "剔除资产开始/结束日期不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        String user = normalizedOperator(operator);
        IndividuationRepository.AssetDelRow row = new IndividuationRepository.AssetDelRow(
                delId, prtBagId, indId, startDate, endDate, request.finprodId(),
                user, null, now, user, now);
        repository.insertExcludedAsset(row);
        eventPublisher.publishRuleChanged("CREATE", user, ASSET_DEL_TABLES);
        return toAssetDelView(row);
    }

    public List<Map<String, Object>> listUnites(String prtBagId, String indId) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (IndividuationRepository.UniteRow row : repository.findUnites(prtBagId, indId)) {
            items.add(toUniteView(row));
        }
        return List.copyOf(items);
    }

    @Transactional
    public Map<String, Object> createUnite(UniteRequest request, String operator) {
        if (request == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "联合设置不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        String user = normalizedOperator(operator);
        IndividuationRepository.UniteRow row = insertUnite(request, user, now);
        eventPublisher.publishRuleChanged("CREATE", user, List.of("li_individ_unite"));
        return toUniteView(row);
    }

    private IndividuationRepository.UniteRow insertUnite(UniteRequest request,
                                                         String user, LocalDateTime now) {
        String uniteId = isBlank(request.uniteId())
                ? "UNT" + UUID.randomUUID().toString().replace("-", "").substring(0, 29)
                : request.uniteId().trim();
        IndividuationRepository.UniteRow row = new IndividuationRepository.UniteRow(
                uniteId,
                requireText(request.prtBagId(), "组合(包)代码不能为空"),
                requireText(request.indId(), "指标编号不能为空"),
                request.remark(), user, null, now, user, now);
        repository.insertUnite(row);
        return row;
    }

    private Map<String, Object> toView(IndividuationRepository.ConditionRow row) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("conditionId", row.conditionId());
        map.put("prtBagId", row.prtBagId());
        map.put("indId", row.indId());
        map.put("conditionItem", row.conditionItem());
        map.put("controlType", row.controlType());
        map.put("valueStr", row.valueStr());
        map.put("valueEnd", row.valueEnd());
        map.put("createUser", row.createUser());
        map.put("createDept", row.createDept());
        map.put("createTime", row.createTime() == null ? null : row.createTime().toString());
        map.put("updateUser", row.updateUser());
        map.put("updateTime", row.updateTime() == null ? null : row.updateTime().toString());
        return map;
    }

    private static Map<String, Object> toStageView(IndividuationRepository.SpecialStageRow row) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("uniteId", row.uniteId());
        map.put("prtBagId", row.prtBagId());
        map.put("indId", row.indId());
        map.put("startDate", row.startDate() == null ? null : row.startDate().toString());
        map.put("endDate", row.endDate() == null ? null : row.endDate().toString());
        map.put("uniteType", row.uniteType());
        map.put("finprodId", row.finprodId());
        map.put("warnCond", row.warnCond());
        map.put("approveCond", row.approveCond());
        map.put("foulCond", row.foulCond());
        return map;
    }

    private static Map<String, Object> toAssetDelView(IndividuationRepository.AssetDelRow row) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("delId", row.delId());
        map.put("prtBagId", row.prtBagId());
        map.put("indId", row.indId());
        map.put("startDate", row.startDate() == null ? null : row.startDate().toString());
        map.put("endDate", row.endDate() == null ? null : row.endDate().toString());
        map.put("finprodId", row.finprodId());
        return map;
    }

    private static Map<String, Object> toUniteView(IndividuationRepository.UniteRow row) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("uniteId", row.uniteId());
        map.put("prtBagId", row.prtBagId());
        map.put("indId", row.indId());
        map.put("remark", row.remark());
        return map;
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

    public record IndividuationConditionRequest(
            String conditionId,
            String prtBagId,
            String indId,
            String conditionItem,
            String controlType,
            BigDecimal valueStr,
            BigDecimal valueEnd,
            CustomConditionRequest custom,
            List<ConditionLineRequest> lines,
            UniteRequest unite) {
    }

    public record CustomConditionRequest(
            String conditionItem,
            String conditionName,
            String conditionUnit,
            String conditionType,
            String content) {
    }

    public record ConditionLineRequest(
            String conditionId,
            String conditionItem,
            String controlType,
            BigDecimal valueStr,
            BigDecimal valueEnd,
            String warnCond,
            String approveCond,
            String foulCond,
            String isBagCalc) {
    }

    public record SpecialStageRequest(
            String uniteId,
            String prtBagId,
            String indId,
            String startDate,
            String endDate,
            String uniteType,
            String finprodId,
            String warnCond,
            String approveCond,
            String foulCond) {
    }

    public record ExcludedAssetRequest(
            String delId,
            String prtBagId,
            String indId,
            String startDate,
            String endDate,
            String finprodId) {
    }

    public record UniteRequest(
            String uniteId,
            String prtBagId,
            String indId,
            String remark) {
    }
}
