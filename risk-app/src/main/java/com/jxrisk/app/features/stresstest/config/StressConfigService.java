package com.jxrisk.app.features.stresstest.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.app.platform.event.DomainEventPublisher;
import com.jxrisk.ext.api.DomainEvent;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * CRUD service for stress-test configuration (scenarios, templates, liquidity coefficients
 * and factor-calculation presets). Every mutation publishes
 * {@code EVENT_STRESSTEST_CONFIG_CHANGED} after transaction commit so L1 caches are invalidated.
 */
@Service
@ConditionalOnProperty(name = "features.stresstest.enabled", havingValue = "true", matchIfMissing = true)
public class StressConfigService {

    private static final String TENANT_ID = "default";
    private static final String SOURCE = "STRESSTEST";

    private static final List<String> SCENARIO_TABLES = List.of(ScenarioRepository.TABLE);
    private static final List<String> TEMPLATE_TABLES = List.of(TemplateRepository.TABLE);
    private static final List<String> LIQUIDITY_TABLES = List.of(LiquidityCoeffRepository.TABLE);
    private static final List<String> PRESET_TABLES = List.of(FactorPresetRepository.TABLE);

    private static final Map<String, String> SCENARIO_TYPE_ALIASES = Map.of(
            "利率", "RATE",
            "信用利差", "CREDIT_SPREAD",
            "权益", "EQUITY",
            "流动性", "LIQUIDITY",
            "综合", "COMPOSITE");
    private static final List<String> SCENARIO_TYPES =
            List.of("RATE", "CREDIT_SPREAD", "EQUITY", "LIQUIDITY", "COMPOSITE");

    private final ScenarioRepository scenarioRepository;
    private final TemplateRepository templateRepository;
    private final LiquidityCoeffRepository liquidityCoeffRepository;
    private final FactorPresetRepository factorPresetRepository;
    private final DomainEventPublisher domainEventPublisher;
    private final ObjectMapper objectMapper;

    public StressConfigService(ScenarioRepository scenarioRepository,
                               TemplateRepository templateRepository,
                               LiquidityCoeffRepository liquidityCoeffRepository,
                               FactorPresetRepository factorPresetRepository,
                               DomainEventPublisher domainEventPublisher,
                               ObjectMapper objectMapper) {
        this.scenarioRepository = scenarioRepository;
        this.templateRepository = templateRepository;
        this.liquidityCoeffRepository = liquidityCoeffRepository;
        this.factorPresetRepository = factorPresetRepository;
        this.domainEventPublisher = domainEventPublisher;
        this.objectMapper = objectMapper;
    }

    // ------------------------------------------------------------------ scenarios

    public List<Map<String, Object>> listScenarios() {
        List<Map<String, Object>> items = new ArrayList<>();
        for (ScenarioRepository.ScenarioRow row : scenarioRepository.findAll()) {
            items.add(toScenarioView(row));
        }
        return List.copyOf(items);
    }

    @Transactional
    public Map<String, Object> createScenario(Map<String, Object> body, String operator) {
        Map<String, Object> input = body == null ? Map.of() : body;
        String code = requireText(input, "scenarioCode", "情景编码不能为空");
        String existingCode = code;
        if (scenarioRepository.findByCode(existingCode) != null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "情景编码已存在: " + code);
        }
        String name = requireText(input, "scenarioName", "情景名称不能为空");
        String type = normalizeScenarioType(requireText(input, "scenarioType", "情景类型不能为空"));
        String shockJson = normalizeJson(
                firstNonNull(lookup(input, "shockParams"), lookup(input, "shockParamsJson")),
                "冲击参数 shockParams 不能为空", false);
        String status = firstNonBlank(text(input, "status"), "ACTIVE");
        LocalDateTime now = LocalDateTime.now();
        String user = normalizedOperator(operator);
        ScenarioRepository.ScenarioRow row = new ScenarioRepository.ScenarioRow(
                null, code, name, type, shockJson, status, user, now, user, now, 0);
        long id = scenarioRepository.insert(row);
        ScenarioRepository.ScenarioRow saved = row.withId(id);
        publishChanged("SCENARIO", "CREATE", id, user, SCENARIO_TABLES);
        return toScenarioView(saved);
    }

    @Transactional
    public Map<String, Object> updateScenario(long scenarioId, Map<String, Object> body, String operator) {
        ScenarioRepository.ScenarioRow existing = scenarioRepository.findById(scenarioId);
        if (existing == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "压测情景不存在: " + scenarioId);
        }
        Map<String, Object> input = body == null ? Map.of() : body;
        String code = inputHint(input, "scenarioCode", existing.scenarioCode());
        ScenarioRepository.ScenarioRow sameCode = scenarioRepository.findByCode(code);
        if (sameCode != null && !sameCode.id().equals(scenarioId)) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "情景编码已存在: " + code);
        }
        String name = inputHint(input, "scenarioName", existing.scenarioName());
        String rawType = inputHint(input, "scenarioType", existing.scenarioType());
        String type = normalizeScenarioType(rawType);
        Object rawShock = firstNonNull(lookup(input, "shockParams"), lookup(input, "shockParamsJson"));
        String shockJson = rawShock == null
                ? existing.shockParamsJson()
                : normalizeJson(rawShock, "冲击参数 shockParams 不能为空", false);
        String status = inputHint(input, "status", existing.status());
        String user = normalizedOperator(operator);
        LocalDateTime now = LocalDateTime.now();
        ScenarioRepository.ScenarioRow row = new ScenarioRepository.ScenarioRow(
                scenarioId, code, name, type, shockJson, status,
                existing.createdBy(), existing.createdAt(), user, now, existing.deleted());
        scenarioRepository.update(row);
        publishChanged("SCENARIO", "UPDATE", scenarioId, user, SCENARIO_TABLES);
        return toScenarioView(row);
    }

    @Transactional
    public Map<String, Object> deleteScenario(long scenarioId, String operator) {
        ScenarioRepository.ScenarioRow existing = scenarioRepository.findById(scenarioId);
        if (existing == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "压测情景不存在: " + scenarioId);
        }
        String user = normalizedOperator(operator);
        scenarioRepository.softDelete(scenarioId, user, LocalDateTime.now());
        publishChanged("SCENARIO", "DELETE", scenarioId, user, SCENARIO_TABLES);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", scenarioId);
        result.put("scenarioCode", existing.scenarioCode());
        result.put("deleted", true);
        return result;
    }

    // ------------------------------------------------------------------ templates

    public List<Map<String, Object>> listTemplates() {
        List<Map<String, Object>> items = new ArrayList<>();
        for (TemplateRepository.TemplateRow row : templateRepository.findAll()) {
            items.add(toTemplateView(row));
        }
        return List.copyOf(items);
    }

    @Transactional
    public Map<String, Object> createTemplate(Map<String, Object> body, String operator) {
        Map<String, Object> input = body == null ? Map.of() : body;
        String code = requireText(input, "templateCode", "模板编码不能为空");
        if (templateRepository.findByCode(code) != null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "模板编码已存在: " + code);
        }
        String name = requireText(input, "templateName", "模板名称不能为空");
        String scenarioIdsJson = normalizeLongList(
                firstNonNull(lookup(input, "scenarioIds"), lookup(input, "scenarioIdsJson")),
                "绑定情景 ID 列表 scenarioIds 格式非法", true);
        String outputIndicatorsJson = normalizeJson(
                firstNonNull(lookup(input, "outputIndicators"), lookup(input, "outputIndicatorsJson")),
                "输出指标配置 outputIndicators 格式非法", true);
        String portIdsJson = normalizeStringList(
                firstNonNull(lookup(input, "portIds"), lookup(input, "portIdsJson")),
                "组合范围 portIds 格式非法");
        boolean isDefault = parseBoolean(lookup(input, "isDefault"), false);
        LocalDateTime now = LocalDateTime.now();
        String user = normalizedOperator(operator);
        TemplateRepository.TemplateRow row = new TemplateRepository.TemplateRow(
                null, code, name, scenarioIdsJson, outputIndicatorsJson, portIdsJson,
                isDefault ? 1 : 0, user, now, user, now, 0);
        long id = templateRepository.insert(row);
        if (isDefault) {
            templateRepository.clearDefaultExcept(id, user, now);
        }
        TemplateRepository.TemplateRow saved = row.withId(id);
        publishChanged("TEMPLATE", "CREATE", id, user, TEMPLATE_TABLES);
        return toTemplateView(saved);
    }

    @Transactional
    public Map<String, Object> updateTemplate(long templateId, Map<String, Object> body, String operator) {
        TemplateRepository.TemplateRow existing = templateRepository.findById(templateId);
        if (existing == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "压测模板不存在: " + templateId);
        }
        Map<String, Object> input = body == null ? Map.of() : body;
        String code = inputHint(input, "templateCode", existing.templateCode());
        TemplateRepository.TemplateRow sameCode = templateRepository.findByCode(code);
        if (sameCode != null && !sameCode.id().equals(templateId)) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "模板编码已存在: " + code);
        }
        String name = inputHint(input, "templateName", existing.templateName());
        Object rawScenarioIds = firstNonNull(lookup(input, "scenarioIds"), lookup(input, "scenarioIdsJson"));
        String scenarioIdsJson = rawScenarioIds == null
                ? existing.scenarioIdsJson()
                : normalizeLongList(rawScenarioIds, "绑定情景 ID 列表 scenarioIds 格式非法", true);
        Object rawIndicators = firstNonNull(lookup(input, "outputIndicators"),
                lookup(input, "outputIndicatorsJson"));
        String outputIndicatorsJson = rawIndicators == null
                ? existing.outputIndicatorsJson()
                : normalizeJson(rawIndicators, "输出指标配置 outputIndicators 格式非法", true);
        Object rawPortIds = firstNonNull(lookup(input, "portIds"), lookup(input, "portIdsJson"));
        String portIdsJson = rawPortIds == null
                ? existing.portIdsJson()
                : normalizeStringList(rawPortIds, "组合范围 portIds 格式非法");
        int isDefault = parseBoolean(lookup(input, "isDefault"), existing.isDefault() == 1) ? 1 : 0;
        String user = normalizedOperator(operator);
        LocalDateTime now = LocalDateTime.now();
        TemplateRepository.TemplateRow row = new TemplateRepository.TemplateRow(
                templateId, code, name, scenarioIdsJson, outputIndicatorsJson, portIdsJson,
                isDefault, existing.createdBy(), existing.createdAt(), user, now, existing.deleted());
        templateRepository.update(row);
        if (isDefault == 1) {
            templateRepository.clearDefaultExcept(templateId, user, now);
        }
        publishChanged("TEMPLATE", "UPDATE", templateId, user, TEMPLATE_TABLES);
        return toTemplateView(row);
    }

    @Transactional
    public Map<String, Object> deleteTemplate(long templateId, String operator) {
        TemplateRepository.TemplateRow existing = templateRepository.findById(templateId);
        if (existing == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "压测模板不存在: " + templateId);
        }
        String user = normalizedOperator(operator);
        templateRepository.softDelete(templateId, user, LocalDateTime.now());
        publishChanged("TEMPLATE", "DELETE", templateId, user, TEMPLATE_TABLES);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", templateId);
        result.put("templateCode", existing.templateCode());
        result.put("deleted", true);
        return result;
    }

    // ------------------------------------------------------------------ liquidity coefficients

    public List<Map<String, Object>> listLiquidityCoeffs() {
        List<Map<String, Object>> items = new ArrayList<>();
        for (LiquidityCoeffRepository.LiquidityCoeffRow row : liquidityCoeffRepository.findAll()) {
            items.add(toLiquidityCoeffView(row));
        }
        return List.copyOf(items);
    }

    @Transactional
    public Map<String, Object> createLiquidityCoeff(Map<String, Object> body, String operator) {
        Map<String, Object> input = body == null ? Map.of() : body;
        String assetClass = requireText(input, "assetClass", "资产大类不能为空");
        String termBucket = requireText(input, "termBucket", "期限档位不能为空");
        BigDecimal conversionCoeff = requireDecimal(
                firstNonNull(lookup(input, "conversionCoeff"), lookup(input, "conversion_coeff")),
                "折算系数 conversionCoeff 不能为空");
        BigDecimal redemptionShockRate = requireDecimal(
                firstNonNull(lookup(input, "redemptionShockRate"), lookup(input, "redemption_shock_rate")),
                "赎回冲击率 redemptionShockRate 不能为空");
        LocalDate effectiveDate = requireDate(
                firstNonNull(lookup(input, "effectiveDate"), lookup(input, "effective_date")),
                "生效日 effectiveDate 不能为空");
        LocalDateTime now = LocalDateTime.now();
        String user = normalizedOperator(operator);
        LiquidityCoeffRepository.LiquidityCoeffRow row = new LiquidityCoeffRepository.LiquidityCoeffRow(
                null, assetClass, termBucket, conversionCoeff, redemptionShockRate, effectiveDate,
                user, now, user, now, 0);
        long id = liquidityCoeffRepository.insert(row);
        LiquidityCoeffRepository.LiquidityCoeffRow saved = row.withId(id);
        publishChanged("LIQUIDITY_COEFF", "CREATE", id, user, LIQUIDITY_TABLES);
        return toLiquidityCoeffView(saved);
    }

    @Transactional
    public Map<String, Object> updateLiquidityCoeff(long id, Map<String, Object> body, String operator) {
        LiquidityCoeffRepository.LiquidityCoeffRow existing = liquidityCoeffRepository.findById(id);
        if (existing == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "流动性系数不存在: " + id);
        }
        Map<String, Object> input = body == null ? Map.of() : body;
        String assetClass = inputHint(input, "assetClass", existing.assetClass());
        String termBucket = inputHint(input, "termBucket", existing.termBucket());
        Object rawConversion = firstNonNull(lookup(input, "conversionCoeff"), lookup(input, "conversion_coeff"));
        BigDecimal conversionCoeff = rawConversion == null
                ? existing.conversionCoeff()
                : requireDecimal(rawConversion, "折算系数 conversionCoeff 不能为空");
        Object rawRedemption = firstNonNull(lookup(input, "redemptionShockRate"),
                lookup(input, "redemption_shock_rate"));
        BigDecimal redemptionShockRate = rawRedemption == null
                ? existing.redemptionShockRate()
                : requireDecimal(rawRedemption, "赎回冲击率 redemptionShockRate 不能为空");
        Object rawEffectiveDate = firstNonNull(lookup(input, "effectiveDate"), lookup(input, "effective_date"));
        LocalDate effectiveDate = rawEffectiveDate == null
                ? existing.effectiveDate()
                : requireDate(rawEffectiveDate, "生效日 effectiveDate 不能为空");
        String user = normalizedOperator(operator);
        LocalDateTime now = LocalDateTime.now();
        LiquidityCoeffRepository.LiquidityCoeffRow row = new LiquidityCoeffRepository.LiquidityCoeffRow(
                id, assetClass, termBucket, conversionCoeff, redemptionShockRate, effectiveDate,
                existing.createdBy(), existing.createdAt(), user, now, existing.deleted());
        liquidityCoeffRepository.update(row);
        publishChanged("LIQUIDITY_COEFF", "UPDATE", id, user, LIQUIDITY_TABLES);
        return toLiquidityCoeffView(row);
    }

    @Transactional
    public Map<String, Object> deleteLiquidityCoeff(long id, String operator) {
        LiquidityCoeffRepository.LiquidityCoeffRow existing = liquidityCoeffRepository.findById(id);
        if (existing == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "流动性系数不存在: " + id);
        }
        String user = normalizedOperator(operator);
        liquidityCoeffRepository.softDelete(id, user, LocalDateTime.now());
        publishChanged("LIQUIDITY_COEFF", "DELETE", id, user, LIQUIDITY_TABLES);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", id);
        result.put("assetClass", existing.assetClass());
        result.put("termBucket", existing.termBucket());
        result.put("deleted", true);
        return result;
    }

    // ------------------------------------------------------------------ factor presets

    public List<Map<String, Object>> listFactorPresets() {
        List<Map<String, Object>> items = new ArrayList<>();
        for (FactorPresetRepository.FactorPresetRow row : factorPresetRepository.findAll()) {
            items.add(toFactorPresetView(row));
        }
        return List.copyOf(items);
    }

    @Transactional
    public Map<String, Object> createFactorPreset(Map<String, Object> body, String operator) {
        Map<String, Object> input = body == null ? Map.of() : body;
        String code = requireText(input, "presetCode", "试算预设编码不能为空");
        if (factorPresetRepository.findByCode(code) != null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "试算预设编码已存在: " + code);
        }
        String name = requireText(input, "presetName", "试算预设名称不能为空");
        String paramsJson = normalizeJson(
                firstNonNull(lookup(input, "params"), lookup(input, "paramsJson")),
                "参数模板 params 格式非法", true);
        LocalDateTime now = LocalDateTime.now();
        String user = normalizedOperator(operator);
        FactorPresetRepository.FactorPresetRow row = new FactorPresetRepository.FactorPresetRow(
                null, code, name, paramsJson, user, now, user, now, 0);
        long id = factorPresetRepository.insert(row);
        FactorPresetRepository.FactorPresetRow saved = row.withId(id);
        publishChanged("FACTOR_PRESET", "CREATE", id, user, PRESET_TABLES);
        return toFactorPresetView(saved);
    }

    @Transactional
    public Map<String, Object> deleteFactorPreset(long id, String operator) {
        FactorPresetRepository.FactorPresetRow existing = factorPresetRepository.findById(id);
        if (existing == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "试算预设不存在: " + id);
        }
        String user = normalizedOperator(operator);
        factorPresetRepository.softDelete(id, user, LocalDateTime.now());
        publishChanged("FACTOR_PRESET", "DELETE", id, user, PRESET_TABLES);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", id);
        result.put("presetCode", existing.presetCode());
        result.put("deleted", true);
        return result;
    }

    // ------------------------------------------------------------------ views

    public Map<String, Object> toScenarioView(ScenarioRepository.ScenarioRow row) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", row.id());
        view.put("scenarioCode", row.scenarioCode());
        view.put("scenarioName", row.scenarioName());
        view.put("scenarioType", row.scenarioType());
        view.put("shockParams", parseJsonValue(row.shockParamsJson()));
        view.put("shockParamsJson", row.shockParamsJson());
        view.put("status", row.status());
        view.put("createdBy", row.createdBy());
        view.put("createdAt", row.createdAt() == null ? null : row.createdAt().toString());
        view.put("updatedBy", row.updatedBy());
        view.put("updatedAt", row.updatedAt() == null ? null : row.updatedAt().toString());
        view.put("deleted", row.deleted() != 0);
        return view;
    }

    public Map<String, Object> toTemplateView(TemplateRepository.TemplateRow row) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", row.id());
        view.put("templateCode", row.templateCode());
        view.put("templateName", row.templateName());
        view.put("scenarioIds", parseJsonValue(row.scenarioIdsJson()));
        view.put("outputIndicators", parseJsonValue(row.outputIndicatorsJson()));
        view.put("portIds", parseJsonValue(row.portIdsJson()));
        view.put("isDefault", row.isDefault() == 1);
        view.put("createdBy", row.createdBy());
        view.put("createdAt", row.createdAt() == null ? null : row.createdAt().toString());
        view.put("updatedBy", row.updatedBy());
        view.put("updatedAt", row.updatedAt() == null ? null : row.updatedAt().toString());
        view.put("deleted", row.deleted() != 0);
        return view;
    }

    public Map<String, Object> toLiquidityCoeffView(LiquidityCoeffRepository.LiquidityCoeffRow row) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", row.id());
        view.put("assetClass", row.assetClass());
        view.put("termBucket", row.termBucket());
        view.put("conversionCoeff", row.conversionCoeff());
        view.put("redemptionShockRate", row.redemptionShockRate());
        view.put("effectiveDate", row.effectiveDate() == null ? null : row.effectiveDate().toString());
        view.put("createdBy", row.createdBy());
        view.put("createdAt", row.createdAt() == null ? null : row.createdAt().toString());
        view.put("updatedBy", row.updatedBy());
        view.put("updatedAt", row.updatedAt() == null ? null : row.updatedAt().toString());
        view.put("deleted", row.deleted() != 0);
        return view;
    }

    public Map<String, Object> toFactorPresetView(FactorPresetRepository.FactorPresetRow row) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", row.id());
        view.put("presetCode", row.presetCode());
        view.put("presetName", row.presetName());
        view.put("params", parseJsonValue(row.paramsJson()));
        view.put("paramsJson", row.paramsJson());
        view.put("createdBy", row.createdBy());
        view.put("createdAt", row.createdAt() == null ? null : row.createdAt().toString());
        view.put("updatedBy", row.updatedBy());
        view.put("updatedAt", row.updatedAt() == null ? null : row.updatedAt().toString());
        view.put("deleted", row.deleted() != 0);
        return view;
    }

    // ------------------------------------------------------------------ event publishing

    private void publishChanged(String resource, String operation, long id, String operator,
                                List<String> tables) {
        String bizDate = LocalDate.now().toString();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("operation", operation);
        payload.put("resource", resource);
        payload.put("operatorId", operator);
        payload.put("id", id);
        payload.put("affectedResources", tables);
        payload.put("affectedBizDates", List.of(bizDate));
        payload.put("invalidateL1", true);
        domainEventPublisher.publishAfterCommit(new DomainEvent(
                UUID.randomUUID().toString().replace("-", ""),
                DomainEvent.EVENT_STRESSTEST_CONFIG_CHANGED,
                SOURCE,
                DomainEvent.STATE_SUCCEEDED,
                TENANT_ID,
                bizDate,
                tables,
                tables,
                tables,
                Instant.now(),
                payload));
    }

    // ------------------------------------------------------------------ parsing/validation helpers

    private String normalizeScenarioType(String raw) {
        String value = raw == null ? "" : raw.trim();
        String alias = SCENARIO_TYPE_ALIASES.get(value);
        if (alias != null) {
            return alias;
        }
        String upper = value.toUpperCase(Locale.ROOT);
        if (SCENARIO_TYPES.contains(upper)) {
            return upper;
        }
        throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                "非法的压测情景类型(仅支持 利率/信用利差/权益/流动性/综合): " + raw);
    }

    private String normalizeJson(Object raw, String message, boolean defaultEmptyArray) {
        if (raw == null || (raw instanceof String text && text.trim().isEmpty())) {
            if (defaultEmptyArray) {
                return "[]";
            }
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, message);
        }
        try {
            if (raw instanceof String text) {
                String trimmed = text.trim();
                JsonNode node = objectMapper.readTree(trimmed);
                if (node == null || node.isMissingNode()) {
                    throw new PlatformException(ErrorCode.INVALID_PARAMETER, message);
                }
                if (node.isTextual()) {
                    String inner = node.asText().trim();
                    if (inner.startsWith("{") || inner.startsWith("[")) {
                        JsonNode innerNode = objectMapper.readTree(inner);
                        return objectMapper.writeValueAsString(innerNode);
                    }
                }
                return objectMapper.writeValueAsString(node);
            }
            return objectMapper.writeValueAsString(raw);
        } catch (PlatformException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, message);
        }
    }

    private String normalizeLongList(Object raw, String message, boolean defaultEmpty) {
        List<String> values = readStringList(raw);
        if (values == null) {
            return defaultEmpty ? "[]" : null;
        }
        List<Long> ids = new ArrayList<>();
        for (String value : values) {
            if (value == null || value.isBlank()) {
                continue;
            }
            try {
                long parsed = Long.parseLong(value.trim());
                if (parsed <= 0) {
                    throw new PlatformException(ErrorCode.INVALID_PARAMETER, message);
                }
                ids.add(parsed);
            } catch (NumberFormatException ex) {
                throw new PlatformException(ErrorCode.INVALID_PARAMETER, message);
            }
        }
        try {
            return objectMapper.writeValueAsString(ids);
        } catch (IOException ex) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR, "列表序列化失败", ex);
        }
    }

    private String normalizeStringList(Object raw, String message) {
        List<String> values = readStringList(raw);
        List<String> cleaned = new ArrayList<>();
        if (values != null) {
            for (String value : values) {
                if (value != null && !value.isBlank()) {
                    cleaned.add(value.trim());
                }
            }
        }
        try {
            return objectMapper.writeValueAsString(cleaned);
        } catch (IOException ex) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR, "列表序列化失败", ex);
        }
    }

    private List<String> readStringList(Object raw) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof Collection<?> collection) {
            List<String> values = new ArrayList<>();
            for (Object item : collection) {
                if (item == null || String.valueOf(item).isBlank()) {
                    continue;
                }
                values.add(String.valueOf(item));
            }
            return values;
        }
        if (raw instanceof Object[] array) {
            List<String> values = new ArrayList<>();
            for (Object item : array) {
                if (item != null && !String.valueOf(item).isBlank()) {
                    values.add(String.valueOf(item));
                }
            }
            return values;
        }
        if (raw instanceof String text) {
            String trimmed = text.trim();
            if (trimmed.isEmpty()) {
                return List.of();
            }
            if (trimmed.startsWith("[")) {
                try {
                    JsonNode node = objectMapper.readTree(trimmed);
                    List<String> values = new ArrayList<>();
                    for (JsonNode item : node) {
                        values.add(item.asText());
                    }
                    return values;
                } catch (IOException ex) {
                    throw new PlatformException(ErrorCode.INVALID_PARAMETER, "JSON 数组格式非法");
                }
            }
            List<String> values = new ArrayList<>();
            for (String part : trimmed.split(",")) {
                if (!part.isBlank()) {
                    values.add(part.trim());
                }
            }
            return values;
        }
        return List.of(String.valueOf(raw));
    }

    private Object parseJsonValue(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(raw);
            if (node != null && node.isTextual()) {
                String inner = node.asText();
                String trimmed = inner.trim();
                if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
                    return objectMapper.readValue(trimmed, Object.class);
                }
                return inner;
            }
            return objectMapper.treeToValue(node, Object.class);
        } catch (IOException ex) {
            return raw;
        }
    }

    private BigDecimal requireDecimal(Object raw, String message) {
        if (raw == null || String.valueOf(raw).isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, message);
        }
        try {
            BigDecimal value = raw instanceof BigDecimal decimal
                    ? decimal : new BigDecimal(String.valueOf(raw).trim());
            return value.setScale(6, RoundingMode.HALF_UP);
        } catch (NumberFormatException ex) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, message);
        }
    }

    private LocalDate requireDate(Object raw, String message) {
        if (raw == null || String.valueOf(raw).isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, message);
        }
        try {
            return LocalDate.parse(String.valueOf(raw).trim());
        } catch (RuntimeException ex) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, message);
        }
    }

    private static boolean parseBoolean(Object raw, boolean fallback) {
        if (raw == null) {
            return fallback;
        }
        if (raw instanceof Boolean bool) {
            return bool;
        }
        if (raw instanceof Number number) {
            return number.intValue() != 0;
        }
        String text = String.valueOf(raw).trim();
        if (text.isEmpty()) {
            return fallback;
        }
        return "true".equalsIgnoreCase(text) || "1".equals(text) || "Y".equalsIgnoreCase(text);
    }

    private static Object firstNonNull(Object first, Object second) {
        return first != null ? first : second;
    }

    private static String requireText(Map<String, Object> map, String key, String message) {
        String value = text(map, key);
        if (value == null || value.isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, message);
        }
        return value.trim();
    }

    private static String text(Map<String, Object> map, String key) {
        Object value = lookup(map, key);
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : text;
    }

    private static String inputHint(Map<String, Object> map, String key, String fallback) {
        Object value = lookup(map, key);
        if (value == null) {
            return fallback;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? fallback : text;
    }

    private static Object lookup(Map<String, Object> map, String key) {
        if (map == null) {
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

    private static String firstNonBlank(String first, String fallback) {
        if (first != null && !first.isBlank()) {
            return first.trim();
        }
        if (fallback != null && !fallback.isBlank()) {
            return fallback.trim();
        }
        return null;
    }

    private static String normalizedOperator(String operator) {
        return operator == null || operator.isBlank() ? "system" : operator.trim();
    }
}
