package com.jxrisk.app.acl.callback;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxrisk.app.acl.config.AclProperties;
import com.jxrisk.app.acl.log.SensitiveLogSanitizer;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.app.platform.cache.CacheInvalidationService;
import com.jxrisk.ext.api.DomainEvent;
import com.jxrisk.ext.api.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Batch callback handler: HMAC-SHA256 signature + replay window verification, eventId
 * idempotency, and cache invalidation linked only to success events.
 */
@Service
public class AclBatchCallbackService {

    private static final Logger log = LoggerFactory.getLogger(AclBatchCallbackService.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<LinkedHashMap<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final AclProperties properties;
    private final CacheInvalidationService cacheInvalidationService;
    private final SensitiveLogSanitizer sanitizer;
    private final DataSource dataSource;
    private final Set<String> processedEventIds = ConcurrentHashMap.newKeySet();

    public AclBatchCallbackService(AclProperties properties,
                                   CacheInvalidationService cacheInvalidationService,
                                   SensitiveLogSanitizer sanitizer,
                                   @Qualifier("aclDataSource") DataSource dataSource) {
        this.properties = properties;
        this.cacheInvalidationService = cacheInvalidationService;
        this.sanitizer = sanitizer;
        this.dataSource = dataSource;
    }

    public synchronized Map<String, Object> handleCallback(String rawBody,
                                                           String timestampHeader,
                                                           String signatureHeader) {
        verifySignature(rawBody, timestampHeader, signatureHeader);
        Map<String, Object> body = parseBody(rawBody);
        String eventId = text(body.get("eventId"));
        if (eventId == null || eventId.isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "eventId 不能为空");
        }
        if (isDuplicate(eventId)) {
            log.info("ACL batch callback duplicate eventId={} skipped", eventId);
            return result(eventId, true, false, "SKIPPED", 0L, null);
        }
        String eventType = text(body.get("eventType"));
        if (eventType == null || eventType.isBlank()) {
            eventType = text(body.get("jobName"));
        }
        if (eventType == null || eventType.isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "eventType 不能为空");
        }
        String state = normalizeState(text(body.get("state")));
        String tenantId = text(body.get("tenantId"));
        if (tenantId == null || tenantId.isBlank()) {
            tenantId = "default";
        }
        String bizDate = text(body.get("bizDate"));
        List<String> affectedTables = extractList(body, "affectedTables", "affected_tables");
        List<String> affectedModels = extractList(body, "affectedModels", "affected_models");
        List<String> tags = extractList(body, "tags");
        if (affectedTables.isEmpty()) {
            affectedTables = new ArrayList<>(affectedModels);
        }
        if (DomainEvent.EVENT_BATCH_PLATFORM_DATE.equalsIgnoreCase(eventType)
                && (DomainEvent.STATE_SUCCEEDED.equals(state) || DomainEvent.STATE_PARTIAL.equals(state))) {
            List<String> wildcard = new ArrayList<>(affectedTables);
            if (!wildcard.contains("*")) {
                wildcard.add("*");
            }
            affectedTables = wildcard;
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        List<String> affectedBusinessDates = extractList(body, "affectedBusinessDates", "affected_business_dates");
        if (affectedBusinessDates.isEmpty()) {
            affectedBusinessDates = extractList(body, "bizDates", "biz_dates");
        }
        if (!affectedBusinessDates.isEmpty()) {
            payload.put("affectedBusinessDates", affectedBusinessDates);
        }
        Object nestedPayload = body.get("payload");
        if (nestedPayload instanceof Map<?, ?> nested) {
            nested.forEach((key, value) -> {
                if (key != null && value != null) {
                    payload.put(String.valueOf(key), value);
                }
            });
        }
        if (bizDate != null && !bizDate.isBlank()) {
            payload.putIfAbsent("bizDate", bizDate);
        }

        DomainEvent event = new DomainEvent(
                eventId, eventType, "ACL_BATCH_CALLBACK", state, tenantId, bizDate,
                affectedTables, affectedModels, tags, Instant.now(), payload);

        CacheInvalidationService.InvalidationRecord record = cacheInvalidationService.handleEvent(event);
        processedEventIds.add(eventId);
        boolean invalidated = DomainEvent.STATE_SUCCEEDED.equals(state)
                || DomainEvent.STATE_PARTIAL.equals(state);
        log.info("ACL batch callback processed eventId={} eventType={} state={} level={} evicted={} forcedEpoch={}",
                eventId, eventType, state,
                record == null ? null : record.level(),
                record == null ? 0L : record.evictedCount(),
                record == null ? null : record.forcedEpoch());
        return result(eventId, false, invalidated,
                record == null ? "SKIPPED" : record.level(),
                record == null ? 0L : record.evictedCount(),
                record == null ? null : record.forcedEpoch());
    }

    private void verifySignature(String rawBody, String timestampHeader, String signatureHeader) {
        String secret = properties.getCallback().getHmacSecret();
        if (secret == null || secret.isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "回调签名密钥未配置");
        }
        if (timestampHeader == null || timestampHeader.isBlank()
                || signatureHeader == null || signatureHeader.isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "缺少回调签名或时间戳");
        }
        Instant timestamp;
        try {
            long value = Long.parseLong(timestampHeader.trim());
            timestamp = value > 10_000_000_000L
                    ? Instant.ofEpochMilli(value) : Instant.ofEpochSecond(value);
        } catch (NumberFormatException ex) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "回调时间戳非法");
        }
        Duration window = properties.getCallback().getReplayWindow();
        Duration skew = Duration.between(timestamp, Instant.now()).abs();
        if (skew.compareTo(window) > 0) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "回调时间戳超出允许范围");
        }
        String expected = hmacSha256Hex(secret, timestampHeader.trim() + "." + (rawBody == null ? "" : rawBody));
        String provided = signatureHeader.trim();
        if (provided.toLowerCase(Locale.ROOT).startsWith("sha256=")) {
            provided = provided.substring("sha256=".length());
        }
        provided = provided.trim().toLowerCase(Locale.ROOT);
        if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                provided.getBytes(StandardCharsets.UTF_8))) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "回调签名校验失败");
        }
    }

    private boolean isDuplicate(String eventId) {
        if (processedEventIds.contains(eventId)) {
            return true;
        }
        String sql = "SELECT COUNT(*) FROM jx_acl_cache_invalidation_log WHERE event_id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, eventId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getLong(1) > 0) {
                    processedEventIds.add(eventId);
                    return true;
                }
            }
        } catch (SQLException ex) {
            log.debug("回调幂等查询失败 eventId={}: {}", eventId, ex.getMessage());
        }
        return false;
    }

    private Map<String, Object> result(String eventId, boolean duplicate, boolean invalidated,
                                       String level, long evictedCount, Long forcedEpoch) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("eventId", eventId);
        result.put("duplicate", duplicate);
        result.put("invalidated", invalidated);
        result.put("level", level);
        result.put("evictedCount", evictedCount);
        result.put("forcedEpoch", forcedEpoch);
        return result;
    }

    private Map<String, Object> parseBody(String rawBody) {
        if (rawBody == null || rawBody.isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "回调报文不能为空");
        }
        try {
            LinkedHashMap<String, Object> parsed = MAPPER.readValue(rawBody, MAP_TYPE);
            return parsed == null ? Map.of() : parsed;
        } catch (Exception ex) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "回调报文不是合法 JSON");
        }
    }

    private static String normalizeState(String rawState) {
        if (rawState == null || rawState.isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "state 不能为空");
        }
        String state = rawState.trim().toUpperCase(Locale.ROOT);
        if ("TIMEOUT".equals(state)) {
            return DomainEvent.STATE_TIMED_OUT;
        }
        if ("SUCCESS".equals(state)) {
            return DomainEvent.STATE_SUCCEEDED;
        }
        if (!List.of(DomainEvent.STATE_SUCCEEDED, DomainEvent.STATE_FAILED,
                DomainEvent.STATE_TIMED_OUT, DomainEvent.STATE_CANCELLED,
                DomainEvent.STATE_PARTIAL).contains(state)) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "不支持的事件状态: " + state);
        }
        return state;
    }

    private static List<String> extractList(Map<String, Object> body, String... keys) {
        if (body == null) {
            return List.of();
        }
        for (String key : keys) {
            Object value = body.get(key);
            if (value == null) {
                continue;
            }
            List<String> result = new ArrayList<>();
            if (value instanceof Collection<?> collection) {
                for (Object item : collection) {
                    if (item != null && !String.valueOf(item).isBlank()) {
                        result.add(String.valueOf(item).trim());
                    }
                }
                return result;
            }
            String text = String.valueOf(value);
            for (String part : text.split(",")) {
                if (!part.isBlank()) {
                    result.add(part.trim());
                }
            }
            return result;
        }
        return List.of();
    }

    private static String text(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String hmacSha256Hex(String secret, String message) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] bytes = mac.doFinal(message.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                sb.append(Character.forDigit((b >> 4) & 0xF, 16));
                sb.append(Character.forDigit(b & 0xF, 16));
            }
            return sb.toString();
        } catch (Exception ex) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR, "回调签名计算失败", ex);
        }
    }
}
