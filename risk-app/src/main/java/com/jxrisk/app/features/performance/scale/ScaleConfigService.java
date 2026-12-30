package com.jxrisk.app.features.performance.scale;

import com.fasterxml.jackson.core.type.TypeReference;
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
 * User scale bucket configuration service. Validates the 6 non-null columns without
 * defaults ({@code THRESHOLDS}, {@code BUCKETING_RESULT}, {@code CREATE_USER},
 * {@code CREATE_TIME}, {@code UPDATE_USER}, {@code UPDATE_TIME}) and rejects overlapping
 * or non-monotonic bucket thresholds before persistence. Publishes
 * {@code EVENT_PERFORMANCE_CONFIG_CHANGED} after transaction commit so L1 caches owned by
 * downstream performance queries are invalidated.
 */
@Service
@ConditionalOnProperty(name = "features.performance.enabled", havingValue = "true", matchIfMissing = true)
public class ScaleConfigService {

    private static final String TENANT_ID = "default";
    private static final String SOURCE = "PERFORMANCE";
    private static final String DEFAULT_USER_ID = "default";
    private static final String DEFAULT_INTERVAL_TYPE = "左开右闭";
    private static final List<String> CONFIG_TABLES = List.of(ScaleConfigRepository.TABLE);
    private static final TypeReference<List<String>> STRING_LIST = new TypeReference<>() {
    };

    private final ScaleConfigRepository repository;
    private final DomainEventPublisher domainEventPublisher;
    private final ObjectMapper objectMapper;

    public ScaleConfigService(ScaleConfigRepository repository,
                              DomainEventPublisher domainEventPublisher,
                              ObjectMapper objectMapper) {
        this.repository = repository;
        this.domainEventPublisher = domainEventPublisher;
        this.objectMapper = objectMapper;
    }

    public List<Map<String, Object>> list(String userId) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (ScaleConfigRepository.ScaleConfigRow row : repository.findAll(userId)) {
            items.add(toView(row));
        }
        return List.copyOf(items);
    }

    @Transactional
    public Map<String, Object> create(Map<String, Object> body, String operator) {
        Map<String, Object> input = body == null ? Map.of() : body;
        String userId = firstNonBlank(text(input, "userId"), DEFAULT_USER_ID);
        String intervalType = firstNonBlank(text(input, "intervalType"), DEFAULT_INTERVAL_TYPE);
        String thresholdsJson = normalizeThresholds(input.get("thresholds"));
        String bucketingResultJson = normalizeBucketingResult(input.get("bucketingResult"), thresholdsJson);
        LocalDateTime now = LocalDateTime.now();
        String user = normalizedOperator(operator);
        ScaleConfigRepository.ScaleConfigRow row = new ScaleConfigRepository.ScaleConfigRow(
                null,
                userId,
                text(input, "configName"),
                intervalType,
                thresholdsJson,
                bucketingResultJson,
                user,
                text(input, "createDept"),
                now,
                user,
                now);
        validateRequiredColumns(row);
        long id = repository.insert(row);
        ScaleConfigRepository.ScaleConfigRow saved = row.withId(id);
        publishChanged("CREATE", saved, user);
        return toView(saved);
    }

    @Transactional
    public Map<String, Object> update(long id, Map<String, Object> body, String operator) {
        ScaleConfigRepository.ScaleConfigRow existing = repository.findById(id);
        if (existing == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "规模分档配置不存在: " + id);
        }
        Map<String, Object> input = body == null ? Map.of() : body;
        String userId = firstNonBlank(text(input, "userId"), existing.userId());
        String intervalType = firstNonBlank(text(input, "intervalType"), existing.intervalType());
        Object rawThresholds = lookup(input, "thresholds") != null
                ? lookup(input, "thresholds") : existing.thresholds();
        Object rawBucketing = lookup(input, "bucketingResult") != null
                ? lookup(input, "bucketingResult") : existing.bucketingResult();
        String thresholdsJson = normalizeThresholds(rawThresholds);
        String bucketingResultJson = normalizeBucketingResult(rawBucketing, thresholdsJson);
        LocalDateTime now = LocalDateTime.now();
        String user = normalizedOperator(operator);
        ScaleConfigRepository.ScaleConfigRow row = new ScaleConfigRepository.ScaleConfigRow(
                id,
                userId,
                inputHint(input, "configName", existing.configName()),
                intervalType,
                thresholdsJson,
                bucketingResultJson,
                existing.createUser(),
                inputHint(input, "createDept", existing.createDept()),
                existing.createTime(),
                user,
                now);
        validateRequiredColumns(row);
        repository.update(row);
        publishChanged("UPDATE", row, user);
        return toView(row);
    }

    @Transactional
    public Map<String, Object> delete(long id, String operator) {
        ScaleConfigRepository.ScaleConfigRow existing = repository.findById(id);
        if (existing == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "规模分档配置不存在: " + id);
        }
        repository.delete(id);
        String user = normalizedOperator(operator);
        publishChanged("DELETE", existing, user);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", id);
        result.put("userId", existing.userId());
        result.put("deleted", true);
        return result;
    }

    private String normalizeThresholds(Object raw) {
        List<String> values = readStringList(raw);
        if (values == null || values.isEmpty()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "分档值 THRESHOLDS 不能为空");
        }
        List<String> normalized = new ArrayList<>(values.size());
        BigDecimal previous = null;
        for (String value : values) {
            if (value == null || value.isBlank()) {
                throw new PlatformException(ErrorCode.INVALID_PARAMETER, "分档值不能为空");
            }
            BigDecimal current;
            try {
                current = new BigDecimal(value.trim());
            } catch (NumberFormatException ex) {
                throw new PlatformException(ErrorCode.INVALID_PARAMETER, "分档值必须为数值: " + value);
            }
            if (previous != null && current.compareTo(previous) <= 0) {
                throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                        "分档区间重叠或阈值未严格递增: " + value);
            }
            previous = current;
            normalized.add(stripZeros(current));
        }
        return writeJson(normalized);
    }

    private String normalizeBucketingResult(Object raw, String thresholdsJson) {
        List<String> values = readStringList(raw);
        if (values == null || values.isEmpty()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "分档结果 BUCKETING_RESULT 不能为空");
        }
        List<String> thresholds = parseJsonList(thresholdsJson);
        if (values.size() != thresholds.size() + 1) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                    "分档结果数量必须等于分档值数量加一");
        }
        List<String> normalized = new ArrayList<>(values.size());
        for (String value : values) {
            if (value == null || value.isBlank()) {
                throw new PlatformException(ErrorCode.INVALID_PARAMETER, "分档结果标签不能为空");
            }
            normalized.add(value.trim());
        }
        return writeJson(normalized);
    }

    private List<String> readStringList(Object raw) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof Collection<?> collection) {
            List<String> values = new ArrayList<>(collection.size());
            for (Object item : collection) {
                values.add(item == null ? null : String.valueOf(item));
            }
            return values;
        }
        if (raw instanceof Object[] array) {
            List<String> values = new ArrayList<>(array.length);
            for (Object item : array) {
                values.add(item == null ? null : String.valueOf(item));
            }
            return values;
        }
        if (raw instanceof String text) {
            String trimmed = text.trim();
            if (trimmed.isEmpty()) {
                return null;
            }
            if (trimmed.startsWith("[")) {
                try {
                    return objectMapper.readValue(trimmed, STRING_LIST);
                } catch (IOException ex) {
                    throw new PlatformException(ErrorCode.INVALID_PARAMETER, "JSON 数组格式非法");
                }
            }
            List<String> values = new ArrayList<>();
            for (String part : trimmed.split(",")) {
                values.add(part.trim());
            }
            return values;
        }
        List<String> single = new ArrayList<>();
        single.add(String.valueOf(raw));
        return single;
    }

    private List<String> parseJsonList(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, STRING_LIST);
        } catch (IOException ex) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "JSON 数组格式非法");
        }
    }

    private String writeJson(List<String> values) {
        try {
            return objectMapper.writeValueAsString(values);
        } catch (IOException ex) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR, "分档配置序列化失败", ex);
        }
    }

    private static String stripZeros(BigDecimal value) {
        BigDecimal stripped = value.stripTrailingZeros();
        if (stripped.scale() < 0) {
            stripped = stripped.setScale(0);
        }
        return stripped.toPlainString();
    }

    private void validateRequiredColumns(ScaleConfigRepository.ScaleConfigRow row) {
        if (row == null
                || isBlank(row.thresholds())
                || isBlank(row.bucketingResult())
                || isBlank(row.createUser())
                || row.createTime() == null
                || isBlank(row.updateUser())
                || row.updateTime() == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                    "规模分档必填列缺失(THRESHOLDS/BUCKETING_RESULT/CREATE_USER/CREATE_TIME/UPDATE_USER/UPDATE_TIME)");
        }
    }

    private void publishChanged(String operation, ScaleConfigRepository.ScaleConfigRow row, String operator) {
        String bizDate = LocalDate.now().toString();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("operation", operation);
        payload.put("operatorId", operator);
        payload.put("id", row.id());
        payload.put("userId", row.userId());
        payload.put("affectedResources", CONFIG_TABLES);
        payload.put("affectedBizDates", List.of(bizDate));
        payload.put("invalidateL1", true);
        domainEventPublisher.publishAfterCommit(new DomainEvent(
                UUID.randomUUID().toString().replace("-", ""),
                DomainEvent.EVENT_PERFORMANCE_CONFIG_CHANGED,
                SOURCE,
                DomainEvent.STATE_SUCCEEDED,
                TENANT_ID,
                bizDate,
                CONFIG_TABLES,
                CONFIG_TABLES,
                CONFIG_TABLES,
                Instant.now(),
                payload));
    }

    public Map<String, Object> toView(ScaleConfigRepository.ScaleConfigRow row) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", row.id());
        view.put("userId", row.userId());
        view.put("configName", row.configName());
        view.put("intervalType", row.intervalType());
        view.put("thresholds", parseJsonList(row.thresholds()));
        view.put("bucketingResult", parseJsonList(row.bucketingResult()));
        view.put("thresholdsJson", row.thresholds());
        view.put("bucketingResultJson", row.bucketingResult());
        view.put("createUser", row.createUser());
        view.put("createDept", row.createDept());
        view.put("createTime", row.createTime() == null ? null : row.createTime().toString());
        view.put("updateUser", row.updateUser());
        view.put("updateTime", row.updateTime() == null ? null : row.updateTime().toString());
        return view;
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

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String normalizedOperator(String operator) {
        return isBlank(operator) ? "system" : operator.trim();
    }
}
