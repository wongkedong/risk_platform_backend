package com.jxrisk.app.acl.log;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Sanitizes ACL logs and legacy interface log payloads:
 * credentials are replaced by {@code ***}, curUser is reduced to a user hash,
 * and business list parameters (for example port_ids) keep only count and digest.
 */
@Component
public class SensitiveLogSanitizer {

    public static final String MASK = "***";
    public static final int MAX_LOG_LENGTH = 4000;

    private static final String USER_SALT = "jx-acl-user-salt";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final Set<String> SENSITIVE_KEY_PARTS = Set.of(
            "password", "passwd", "pwd", "passcode", "secret", "token",
            "authorization", "cookie", "credential", "privatekey", "encryptionkey",
            "channelpwd", "channelpassword", "userpassword", "dbpasscode",
            "base64secret", "apikey", "accesskey", "sm4key");
    private static final Set<String> LIST_SUMMARY_KEYS = Set.of(
            "portids", "issuercodes", "indlist", "portnums", "portlist", "userportlist");

    public Map<String, Object> sanitizeMap(Map<String, Object> source) {
        if (source == null) {
            return Map.of();
        }
        Object sanitized = sanitizeValue(source, null);
        if (sanitized instanceof Map<?, ?> map) {
            Map<String, Object> result = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                result.put(String.valueOf(entry.getKey()), entry.getValue());
            }
            return result;
        }
        return Map.of();
    }

    public String sanitize(Object payload) {
        if (payload == null) {
            return "";
        }
        if (payload instanceof String text) {
            String trimmed = text.trim();
            if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
                try {
                    Object parsed = MAPPER.readValue(trimmed, Object.class);
                    return truncate(MAPPER.writeValueAsString(sanitizeValue(parsed, null)));
                } catch (Exception ignored) {
                    return truncate(sanitizeText(text));
                }
            }
            return truncate(sanitizeText(text));
        }
        try {
            return truncate(MAPPER.writeValueAsString(sanitizeValue(payload, null)));
        } catch (Exception ex) {
            return truncate(String.valueOf(payload));
        }
    }

    public String sanitizeJson(String json) {
        if (json == null || json.isBlank()) {
            return json;
        }
        try {
            Object parsed = MAPPER.readValue(json, Object.class);
            return truncate(MAPPER.writeValueAsString(sanitizeValue(parsed, null)));
        } catch (Exception ex) {
            return truncate(sanitizeText(json));
        }
    }

    public String sanitizeMessage(String message) {
        if (message == null || message.isBlank()) {
            return message;
        }
        String sanitized = sanitizeText(message);
        return truncate(sanitized);
    }

    public String digest(String value) {
        return sha256Hex(value == null ? "" : value);
    }

    public String digestPrefix(String value, int length) {
        String hex = digest(value);
        return hex.substring(0, Math.max(0, Math.min(length, hex.length())));
    }

    public String summarizeList(Object value) {
        List<String> items = new ArrayList<>();
        if (value instanceof Collection<?> collection) {
            for (Object item : collection) {
                if (item != null) {
                    items.add(String.valueOf(item).trim());
                }
            }
        } else if (value.getClass().isArray()) {
            int length = java.lang.reflect.Array.getLength(value);
            for (int i = 0; i < length; i++) {
                Object item = java.lang.reflect.Array.get(value, i);
                if (item != null) {
                    items.add(String.valueOf(item).trim());
                }
            }
        } else if (value instanceof String text) {
            for (String part : text.split(",")) {
                if (!part.isBlank()) {
                    items.add(part.trim());
                }
            }
        } else {
            items.add(String.valueOf(value));
        }
        String normalized = String.join(",", items);
        return "count=" + items.size() + ",digest=" + digestPrefix(normalized, 12);
    }

    private Object sanitizeValue(Object value, String parentKey) {
        if (value == null) {
            return null;
        }
        if (value instanceof Map<?, ?> map) {
            if (parentKey != null && isCurUserKey(parentKey)) {
                return sanitizeCurUser(map);
            }
            Map<String, Object> result = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                String key = String.valueOf(entry.getKey());
                Object raw = entry.getValue();
                String normalizedKey = normalizeKey(key);
                if (isSensitiveKey(normalizedKey)) {
                    result.put(key, MASK);
                } else if (isCurUserKey(key)) {
                    result.put(key, sanitizeCurUser(raw));
                } else if (isListSummaryKey(normalizedKey)) {
                    result.put(key, raw == null ? null : summarizeList(raw));
                } else {
                    result.put(key, sanitizeValue(raw, key));
                }
            }
            return result;
        }
        if (value instanceof Collection<?> collection) {
            List<Object> result = new ArrayList<>();
            for (Object item : collection) {
                result.add(sanitizeValue(item, parentKey));
            }
            return result;
        }
        if (value instanceof String text) {
            if (parentKey != null) {
                String normalizedKey = normalizeKey(parentKey);
                if (isSensitiveKey(normalizedKey)) {
                    return MASK;
                }
                if (isListSummaryKey(normalizedKey)) {
                    return summarizeList(text);
                }
            }
            return sanitizeText(text);
        }
        return value;
    }

    private Object sanitizeCurUser(Object raw) {
        if (raw instanceof Map<?, ?> map) {
            Object userName = firstPresent(map, "userName", "username", "user_name", "userId", "user_id");
            Map<String, Object> result = new LinkedHashMap<>();
            if (userName != null) {
                result.put("userNameHash", digestPrefix(String.valueOf(userName) + USER_SALT, 8));
            }
            Object orgCode = firstPresent(map, "orgCode", "orgcode", "org_code");
            if (orgCode != null) {
                result.put("orgCode", orgCode);
            }
            Object dept = firstPresent(map, "dept", "deptCode", "dept_code", "deptName");
            if (dept != null) {
                result.put("dept", dept);
            }
            return result;
        }
        if (raw instanceof String text) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("userNameHash", digestPrefix(text + USER_SALT, 8));
            return result;
        }
        return MASK;
    }

    private static Object firstPresent(Map<?, ?> map, String... keys) {
        for (String key : keys) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (String.valueOf(entry.getKey()).equalsIgnoreCase(key) && entry.getValue() != null) {
                    return entry.getValue();
                }
            }
        }
        return null;
    }

    private String sanitizeText(String text) {
        String result = text;
        // Remove inline credentials such as password=xxx or token: xxx when present in raw messages.
        result = result.replaceAll("(?i)(password|passwd|pwd|passcode|token|secret)\\s*[=:]\\s*([^,;\\s}]+)",
                "$1=" + MASK);
        return result;
    }

    private static boolean isSensitiveKey(String normalizedKey) {
        for (String part : SENSITIVE_KEY_PARTS) {
            if (normalizedKey.contains(part)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isCurUserKey(String key) {
        String normalized = normalizeKey(key);
        return "curuser".equals(normalized) || "operatoruser".equals(normalized);
    }

    private static boolean isListSummaryKey(String normalizedKey) {
        for (String key : LIST_SUMMARY_KEYS) {
            if (normalizedKey.equals(key)) {
                return true;
            }
        }
        return false;
    }

    private static String normalizeKey(String key) {
        if (key == null) {
            return "";
        }
        return key.toLowerCase(Locale.ROOT).replace("_", "").replace("-", "").replace(".", "");
    }

    private static String sha256Hex(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                sb.append(Character.forDigit((b >> 4) & 0xF, 16));
                sb.append(Character.forDigit(b & 0xF, 16));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private static String truncate(String text) {
        if (text == null || text.length() <= MAX_LOG_LENGTH) {
            return text;
        }
        return text.substring(0, MAX_LOG_LENGTH) + "...<truncated>";
    }

    public Map<String, Object> parseJsonMap(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            Map<String, Object> parsed = MAPPER.readValue(json, new TypeReference<>() {
            });
            return parsed == null ? Map.of() : parsed;
        } catch (Exception ex) {
            return Map.of();
        }
    }
}
