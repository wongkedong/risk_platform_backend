package com.jxrisk.app.platform.cache;

import java.lang.reflect.Array;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAccessor;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Builds the unified eight-segment cache key:
 * {@code {namespaceVersion}:{tenantId}:{domain}:{cacheName}:{scope}:{bizDateOrLatest}:{primaryKey}:{paramDigest}}.
 */
public final class CacheKeyBuilder {

    public static final String DEFAULT_NAMESPACE_VERSION = "v1";
    public static final String LATEST = "latest";

    private CacheKeyBuilder() {
    }

    public static String build(String tenantId,
                               String domain,
                               String cacheName,
                               String scope,
                               String bizDateOrLatest,
                               String primaryKey,
                               Map<String, Object> params) {
        return build(DEFAULT_NAMESPACE_VERSION, tenantId, domain, cacheName, scope,
                bizDateOrLatest, primaryKey, params);
    }

    public static String build(String namespaceVersion,
                               String tenantId,
                               String domain,
                               String cacheName,
                               String scope,
                               String bizDateOrLatest,
                               String primaryKey,
                               Map<String, Object> params) {
        return segment(namespaceVersion, DEFAULT_NAMESPACE_VERSION)
                + ":" + segment(tenantId, "default")
                + ":" + segment(domain, "default")
                + ":" + segment(cacheName, "default")
                + ":" + segment(scope, "default")
                + ":" + segment(bizDateOrLatest, LATEST)
                + ":" + segment(primaryKey, "_")
                + ":" + paramDigest(params);
    }

    public static String buildKey(String tenantId,
                                  String domain,
                                  String cacheName,
                                  String scope,
                                  String bizDateOrLatest,
                                  String primaryKey,
                                  Map<String, Object> params) {
        return build(tenantId, domain, cacheName, scope, bizDateOrLatest, primaryKey, params);
    }

    public static String buildCacheKey(String tenantId,
                                       String domain,
                                       String cacheName,
                                       String scope,
                                       String bizDateOrLatest,
                                       String primaryKey,
                                       Map<String, Object> params) {
        return build(tenantId, domain, cacheName, scope, bizDateOrLatest, primaryKey, params);
    }

    /**
     * Canonical parameter JSON (keys sorted, null/empty strings stripped, dates ISO-8601,
     * numbers with trailing zeros removed) hashed by SHA-256, returning the first 16 hex chars.
     */
    public static String paramDigest(Map<String, Object> params) {
        String canonical = canonicalJson(params);
        byte[] digest = sha256(canonical);
        StringBuilder hex = new StringBuilder(digest.length * 2);
        for (byte b : digest) {
            hex.append(Character.forDigit((b >> 4) & 0xF, 16));
            hex.append(Character.forDigit(b & 0xF, 16));
        }
        return hex.substring(0, 16);
    }

    public static String digest(Map<String, Object> params) {
        return paramDigest(params);
    }

    public static String canonicalJson(Map<String, Object> params) {
        return writeValue(params == null ? Map.of() : params);
    }

    private static String segment(String raw, String fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        String value = raw.trim();
        return value.replace(':', '_');
    }

    private static String writeValue(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof Map<?, ?> map) {
            return writeMap(map);
        }
        if (value instanceof Collection<?> collection) {
            StringBuilder sb = new StringBuilder("[");
            boolean first = true;
            for (Object item : collection) {
                if (isEmptyString(item)) {
                    continue;
                }
                if (!first) {
                    sb.append(',');
                }
                first = false;
                sb.append(writeValue(item));
            }
            return sb.append(']').toString();
        }
        if (value.getClass().isArray()) {
            int length = Array.getLength(value);
            List<Object> items = new ArrayList<>(length);
            for (int i = 0; i < length; i++) {
                items.add(Array.get(value, i));
            }
            return writeValue(items);
        }
        if (value instanceof CharSequence sequence) {
            return quote(sequence.toString());
        }
        if (value instanceof Character character) {
            return quote(String.valueOf(character));
        }
        if (value instanceof Boolean bool) {
            return bool.toString();
        }
        if (value instanceof BigDecimal decimal) {
            return normalizeNumber(decimal);
        }
        if (value instanceof BigInteger integer) {
            return integer.toString();
        }
        if (value instanceof Byte || value instanceof Short
                || value instanceof Integer || value instanceof Long) {
            return value.toString();
        }
        if (value instanceof Number number) {
            if (number instanceof Double d && (d.isNaN() || d.isInfinite())) {
                return quote(d.toString());
            }
            if (number instanceof Float f && (f.isNaN() || f.isInfinite())) {
                return quote(f.toString());
            }
            return normalizeNumber(BigDecimal.valueOf(number.doubleValue()));
        }
        if (value instanceof LocalDate date) {
            return quote(date.toString());
        }
        if (value instanceof LocalDateTime dateTime) {
            return quote(dateTime.toString());
        }
        if (value instanceof Instant instant) {
            return quote(instant.toString());
        }
        if (value instanceof OffsetDateTime offsetDateTime) {
            return quote(offsetDateTime.toString());
        }
        if (value instanceof ZonedDateTime zonedDateTime) {
            return quote(zonedDateTime.toOffsetDateTime().toString());
        }
        if (value instanceof TemporalAccessor temporal) {
            return quote(temporal.toString());
        }
        if (value instanceof Date date) {
            return quote(Instant.ofEpochMilli(date.getTime()).toString());
        }
        if (value instanceof Enum<?> enumValue) {
            return quote(enumValue.name());
        }
        return quote(String.valueOf(value));
    }

    private static String writeMap(Map<?, ?> map) {
        TreeMap<String, Object> sorted = new TreeMap<>();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null || isEmptyString(entry.getValue())) {
                continue;
            }
            sorted.put(String.valueOf(entry.getKey()), entry.getValue());
        }
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<String, Object> entry : sorted.entrySet()) {
            if (!first) {
                sb.append(',');
            }
            first = false;
            sb.append(quote(entry.getKey())).append(':').append(writeValue(entry.getValue()));
        }
        return sb.append('}').toString();
    }

    private static boolean isEmptyString(Object value) {
        return value instanceof CharSequence sequence && sequence.length() == 0;
    }

    private static String normalizeNumber(BigDecimal value) {
        BigDecimal normalized = value.stripTrailingZeros();
        if (normalized.compareTo(BigDecimal.ZERO) == 0) {
            return "0";
        }
        return normalized.toPlainString();
    }

    private static String quote(String value) {
        StringBuilder sb = new StringBuilder(value.length() + 2);
        sb.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.append('"').toString();
    }

    private static byte[] sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return digest.digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 not available", ex);
        }
    }

    /**
     * Convenience immutable parameter snapshot helper used by callers building cache envelopes.
     */
    public static Map<String, Object> normalizeParams(Map<String, Object> params) {
        if (params == null || params.isEmpty()) {
            return Map.of();
        }
        return Collections.unmodifiableMap(new TreeMap<>(params));
    }

    /**
     * Parses a built key back into its eight segments (used by diagnostics/tests).
     */
    public static List<String> split(String cacheKey) {
        if (cacheKey == null) {
            return List.of();
        }
        String[] parts = cacheKey.split(":", -1);
        if (parts.length != 8) {
            return List.of();
        }
        return List.of(parts);
    }
}
