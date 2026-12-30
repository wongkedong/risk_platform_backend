package com.jxrisk.app.features.performance.attribution;

import com.jxdatamid.spi.infra.TaskQueueSpi;
import com.jxdatamid.spi.model.AsyncReceipt;
import com.jxrisk.app.acl.fin.FinAsyncStressAdapter;
import com.jxrisk.app.acl.fin.FinPyResultRequest;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Income decomposition and attribution query service. All reads are delegated to
 * {@link AttributionRepository} with explicit projections and remain strictly read-only
 * for ClickHouse result tables. Campisi mapping maintenance is explicitly bound to the
 * MySQL {@code tm_campisi_mapping} repository. Recalculation is never computed in Java;
 * it is submitted as an asynchronous task through the Phase 1 ACL adapter.
 */
@Service
@ConditionalOnProperty(name = "features.performance.enabled", havingValue = "true", matchIfMissing = true)
public class AttributionService {

    private static final String QUEUE_FIN_HEAVY = "fin-heavy";
    private static final String DEFAULT_RECALC_RESOURCE = "performanceAttributionRecalc";

    private final AttributionRepository repository;
    private final CampisiMappingRepository mappingRepository;
    private final FinAsyncStressAdapter asyncAdapter;
    private final TaskQueueSpi taskQueue;

    public AttributionService(AttributionRepository repository,
                              CampisiMappingRepository mappingRepository,
                              FinAsyncStressAdapter asyncAdapter,
                              TaskQueueSpi taskQueue) {
        this.repository = repository;
        this.mappingRepository = mappingRepository;
        this.asyncAdapter = asyncAdapter;
        this.taskQueue = taskQueue;
    }

    public Map<String, Object> brinson(String portId, LocalDate startDate, LocalDate endDate) {
        String id = requireText(portId, "portId 不能为空");
        validateRange(startDate, endDate);
        List<Map<String, Object>> portfolio = new ArrayList<>();
        portfolio.addAll(withSource(repository.findBrinsonPerformance(id, startDate, endDate),
                AttributionRepository.TABLE_BRINSON_PERFORMANCE));
        portfolio.addAll(withSource(repository.findBrinsonPortfolioLegacy(id),
                AttributionRepository.TABLE_BRINSON_PORTFOLIO_LEGACY));
        List<Map<String, Object>> sector = new ArrayList<>();
        sector.addAll(withSource(repository.findSectorBrinson(id, startDate, endDate),
                AttributionRepository.TABLE_SECTOR_BRINSON));
        sector.addAll(withSource(repository.findSectorBrinsonLegacy(startDate, endDate),
                AttributionRepository.TABLE_BRINSON_SECTOR_LEGACY));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("portId", id);
        result.put("startDate", startDate == null ? null : startDate.toString());
        result.put("endDate", endDate == null ? null : endDate.toString());
        result.put("portfolio", portfolio);
        result.put("sector", sector);
        result.put("models", models(id, startDate, endDate).get("models"));
        return result;
    }

    public Map<String, Object> campisi(String portId, LocalDate startDate, LocalDate endDate) {
        String id = requireText(portId, "portId 不能为空");
        validateRange(startDate, endDate);
        LocalDate end = endDate == null ? LocalDate.now() : endDate;
        LocalDate start = startDate == null ? end.minusDays(30) : startDate;
        if (start.isAfter(end)) {
            start = end;
        }
        List<Map<String, Object>> portfolio =
                withSource(repository.findCampisiPortfolio(id, start, end),
                        AttributionRepository.TABLE_CAMPISI_PTL);
        List<Map<String, Object>> bondAttribution =
                withSource(repository.findCampisiBondAttribution(start, end),
                        AttributionRepository.TABLE_CAMPISI_BOND_ATTRIB);
        List<Map<String, Object>> bond =
                withSource(repository.findCampisiBondDaily(id, start, end),
                        AttributionRepository.TABLE_CAMPISI_BOND_DAILY);
        List<Map<String, Object>> pierce =
                withSource(repository.findBondCampisiPierce(id, start, end),
                        AttributionRepository.TABLE_BOND_CAMPISI_PIERCE);
        List<Map<String, Object>> bondCampisi =
                withSource(repository.findBondCampisi(id, start, end),
                        AttributionRepository.TABLE_BOND_CAMPISI);
        List<Map<String, Object>> attributionAnalysis =
                withSource(repository.findCampisiAttribAnalysis(id, start, end),
                        AttributionRepository.TABLE_CAMPISI_ATTRIB_ANALYSIS);
        List<Map<String, Object>> items = new ArrayList<>();
        items.addAll(portfolio);
        items.addAll(bondAttribution);
        items.addAll(bond);
        items.addAll(pierce);
        items.addAll(bondCampisi);
        items.addAll(attributionAnalysis);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("portId", id);
        result.put("startDate", start.toString());
        result.put("endDate", end.toString());
        result.put("portfolio", portfolio);
        result.put("bond", bond);
        result.put("bondAttribution", bondAttribution);
        result.put("pierce", pierce);
        result.put("bondCampisi", bondCampisi);
        result.put("attributionAnalysis", attributionAnalysis);
        result.put("items", items);
        return result;
    }

    public Map<String, Object> contributions(String portId, LocalDate bizDate) {
        String id = requireText(portId, "portId 不能为空");
        List<Map<String, Object>> allocation =
                withSource(repository.findAssetAllocation(id, bizDate),
                        AttributionRepository.TABLE_ASSET_ALLT);
        List<Map<String, Object>> contribution =
                withSource(repository.findAssetContribution(id, bizDate),
                        AttributionRepository.TABLE_ASSET_CONTRIBUTE);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("portId", id);
        result.put("bizDate", bizDate == null ? null : bizDate.toString());
        result.put("assetAllocation", allocation);
        result.put("contribution", contribution);
        return result;
    }

    public Map<String, Object> models(String portId, LocalDate startDate, LocalDate endDate) {
        String id = requireText(portId, "portId 不能为空");
        validateRange(startDate, endDate);
        Map<String, Object> models = new LinkedHashMap<>();
        models.put("cl", withSource(repository.findModel(AttributionRepository.TABLE_MODEL_CL,
                id, startDate, endDate), AttributionRepository.TABLE_MODEL_CL));
        models.put("hm", withSource(repository.findModel(AttributionRepository.TABLE_MODEL_HM,
                id, startDate, endDate), AttributionRepository.TABLE_MODEL_HM));
        models.put("tm", withSource(repository.findModel(AttributionRepository.TABLE_MODEL_TM,
                id, startDate, endDate), AttributionRepository.TABLE_MODEL_TM));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("portId", id);
        result.put("startDate", startDate == null ? null : startDate.toString());
        result.put("endDate", endDate == null ? null : endDate.toString());
        result.put("models", models);
        result.put("items", models);
        return result;
    }

    public AsyncReceipt recalculate(Map<String, Object> body, String operator) {
        Map<String, Object> input = body == null ? Map.of() : body;
        String effectiveOperator = operator == null || operator.isBlank() ? "system" : operator.trim();
        String resource = firstText(input, "resource", "apiName", "viewName");
        if (resource == null) {
            resource = DEFAULT_RECALC_RESOURCE;
        }
        Map<String, Object> paramMaps = new LinkedHashMap<>();
        input.forEach((key, value) -> {
            if (key != null && value != null && !isControlField(key)) {
                paramMaps.put(key, value);
            }
        });
        paramMaps.put("operator", effectiveOperator);
        try {
            FinPyResultRequest request = new FinPyResultRequest(
                    resource, paramMaps, Map.of(),
                    firstText(input, "apiCallType", "api_call_type"),
                    null, null, new LinkedHashMap<>(input), "XLSX",
                    firstText(input, "exportName", "export_name", "taskName"));
            AsyncReceipt receipt = asyncAdapter.submitExport(request, effectiveOperator);
            if (receipt != null) {
                return receipt;
            }
        } catch (RuntimeException ex) {
            // Fallback still submits to the Phase 1 database task queue used by ACL when the
            // fin metadata view is not configured in isolated environments.
        }
        String taskId = "recalc-" + UUID.randomUUID().toString().replace("-", "");
        String instanceId = "inst-" + UUID.randomUUID().toString().replace("-", "");
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("taskType", "ATTRIBUTION_RECALC");
        payload.put("resource", resource);
        payload.put("operator", effectiveOperator);
        payload.put("params", paramMaps);
        TaskQueueSpi.QueueSubmission submission = new TaskQueueSpi.QueueSubmission(
                taskId, instanceId, null, QUEUE_FIN_HEAVY, "ATTRIBUTION_RECALC",
                null, payload, 0);
        String actualTaskId = taskQueue.enqueue(submission);
        return AsyncReceipt.queued(actualTaskId, instanceId, "ATTRIBUTION_RECALC", Instant.now());
    }

    public List<Map<String, Object>> listMappings(String keyword, String fcType) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (CampisiMappingRepository.CampisiMappingRow row
                : mappingRepository.findAll(keyword, fcType)) {
            items.add(mappingView(row));
        }
        return List.copyOf(items);
    }

    public Map<String, Object> createMapping(Map<String, Object> body, String operator) {
        CampisiMappingRepository.CampisiMappingRow row = mappingRow(body, null);
        if (mappingRepository.findByDecisionRules(row.decisionRules()) != null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                    "映射规则已存在: " + row.decisionRules());
        }
        mappingRepository.insert(row);
        return mappingView(row);
    }

    public Map<String, Object> updateMapping(String decisionRulesKey, Map<String, Object> body, String operator) {
        Map<String, Object> input = body == null ? Map.of() : body;
        String key = firstNonBlank(decisionRulesKey,
                firstText(input, "decisionRules", "DECISION_RULES", "decision_rules"));
        if (key == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "DECISION_RULES 不能为空");
        }
        CampisiMappingRepository.CampisiMappingRow existing = mappingRepository.findByDecisionRules(key);
        if (existing == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "映射规则不存在: " + key);
        }
        CampisiMappingRepository.CampisiMappingRow updated = mappingRow(input, existing);
        if (!updated.decisionRules().equals(key)
                && mappingRepository.findByDecisionRules(updated.decisionRules()) != null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                    "映射规则已存在: " + updated.decisionRules());
        }
        mappingRepository.update(key, updated);
        return mappingView(updated);
    }

    public Map<String, Object> deleteMapping(String decisionRules) {
        String key = requireText(decisionRules, "DECISION_RULES 不能为空");
        int deleted = mappingRepository.delete(key);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("decisionRules", key);
        result.put("deleted", deleted > 0);
        return result;
    }

    private CampisiMappingRepository.CampisiMappingRow mappingRow(Map<String, Object> body,
                                                                   CampisiMappingRepository.CampisiMappingRow existing) {
        Map<String, Object> input = body == null ? Map.of() : body;
        String decisionRules = firstNonBlank(
                firstText(input, "decisionRules", "DECISION_RULES", "decision_rules"),
                existing == null ? null : existing.decisionRules());
        if (decisionRules == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "DECISION_RULES 不能为空");
        }
        if (existing == null) {
            return new CampisiMappingRepository.CampisiMappingRow(
                    hint(input, "fcType", null),
                    hint(input, "level1ModuleCode", null),
                    hint(input, "level2SectionName", null),
                    hint(input, "level2ModuleCode", null),
                    hint(input, "rateClass", null),
                    decisionRules,
                    hint(input, "yieldName", null),
                    hint(input, "yieldCode", null),
                    hint(input, "noRiskYieldName", null),
                    hint(input, "noRiskYieldCode", null),
                    hint(input, "level1SectionName", null));
        }
        return new CampisiMappingRepository.CampisiMappingRow(
                hint(input, "fcType", existing.fcType()),
                hint(input, "level1ModuleCode", existing.level1ModuleCode()),
                hint(input, "level2SectionName", existing.level2SectionName()),
                hint(input, "level2ModuleCode", existing.level2ModuleCode()),
                hint(input, "rateClass", existing.rateClass()),
                decisionRules,
                hint(input, "yieldName", existing.yieldName()),
                hint(input, "yieldCode", existing.yieldCode()),
                hint(input, "noRiskYieldName", existing.noRiskYieldName()),
                hint(input, "noRiskYieldCode", existing.noRiskYieldCode()),
                hint(input, "level1SectionName", existing.level1SectionName()));
    }

    private Map<String, Object> mappingView(CampisiMappingRepository.CampisiMappingRow row) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("fcType", row.fcType());
        view.put("level1ModuleCode", row.level1ModuleCode());
        view.put("level2SectionName", row.level2SectionName());
        view.put("level2ModuleCode", row.level2ModuleCode());
        view.put("rateClass", row.rateClass());
        view.put("decisionRules", row.decisionRules());
        view.put("yieldName", row.yieldName());
        view.put("yieldCode", row.yieldCode());
        view.put("noRiskYieldName", row.noRiskYieldName());
        view.put("noRiskYieldCode", row.noRiskYieldCode());
        view.put("level1SectionName", row.level1SectionName());
        return view;
    }

    private static List<Map<String, Object>> withSource(List<Map<String, Object>> rows, String table) {
        List<Map<String, Object>> result = new ArrayList<>(rows.size());
        for (Map<String, Object> row : rows) {
            Map<String, Object> view = camelView(row);
            view.put("sourceTable", table);
            result.add(view);
        }
        return result;
    }

    private static Map<String, Object> camelView(Map<String, Object> row) {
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

    private static String snakeToCamel(String key) {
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

    private static boolean isControlField(String key) {
        String normalized = normalizeKey(key);
        return "resource".equals(normalized) || "apiname".equals(normalized)
                || "viewname".equals(normalized) || "apicalltype".equals(normalized)
                || "exportname".equals(normalized) || "taskname".equals(normalized);
    }

    private static String firstText(Map<String, Object> map, String... keys) {
        for (String key : keys) {
            Object value = lookup(map, key);
            if (value != null) {
                String text = String.valueOf(value).trim();
                if (!text.isEmpty() && !"null".equalsIgnoreCase(text)) {
                    return text;
                }
            }
        }
        return null;
    }

    private static String hint(Map<String, Object> map, String key, String fallback) {
        Object value = lookup(map, key);
        if (value == null) {
            return fallback;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() || "null".equalsIgnoreCase(text) ? fallback : text;
    }

    private static Object lookup(Map<String, Object> map, String key) {
        if (map == null || map.isEmpty()) {
            return null;
        }
        if (map.containsKey(key)) {
            return map.get(key);
        }
        String target = normalizeKey(key);
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            if (entry.getKey() != null && normalizeKey(entry.getKey()).equals(target)) {
                return entry.getValue();
            }
        }
        return null;
    }

    private static String normalizeKey(String key) {
        return key.toLowerCase(Locale.ROOT).replace("_", "").replace("-", "");
    }

    private static void validateRange(LocalDate startDate, LocalDate endDate) {
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "开始日期不能晚于结束日期");
        }
    }

    private static String requireText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, message);
        }
        return value.trim();
    }

    private static String firstNonBlank(String first, String fallback) {
        if (first != null && !first.isBlank()) {
            return first.trim();
        }
        if (fallback != null && !fallback.isBlank()) {
            return fallback.trim();
        }
        return null;
    }
}
