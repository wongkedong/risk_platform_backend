package com.jxrisk.recon;

import com.fasterxml.jackson.core.json.JsonReadFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Input readers and value normalizer:
 * distinguishes missing key / null / empty string, parses decimals as {@link BigDecimal},
 * maps {@code -0.0} to zero, detects NaN/Infinity, normalizes dates in Asia/Shanghai,
 * and aligns rows by business key columns.
 */
public final class DataNormalizer {

    public enum ValueKind {
        MISSING, NULL, EMPTY_STRING, NUMBER, STRING, BOOLEAN, DATE, NON_FINITE, INVALID
    }

    public record NormalizedValue(ValueKind kind, BigDecimal number, String text, String raw) {
        public boolean isNumeric() {
            return kind == ValueKind.NUMBER;
        }

        public String display() {
            return switch (kind) {
                case MISSING -> "<missing>";
                case NULL -> "null";
                case EMPTY_STRING -> "\"\"";
                case NUMBER -> number == null ? "null"
                        : (number.signum() == 0 ? "0" : number.stripTrailingZeros().toPlainString());
                case NON_FINITE -> raw == null ? "NaN" : raw;
                case INVALID -> raw == null ? "<invalid>" : raw;
                default -> text == null ? "" : text;
            };
        }
    }

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final BigDecimal MAX_FINITE = new BigDecimal(Double.MAX_VALUE);

    private static final JsonMapper MAPPER = JsonMapper.builder()
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .enable(JsonReadFeature.ALLOW_NON_NUMERIC_NUMBERS)
            .build();

    private DataNormalizer() {
    }

    public static List<Map<String, Object>> readRows(Path file, String format) {
        if (file == null || !Files.isRegularFile(file)) {
            throw new ManifestModel.ConfigException("fixture file not found: " + file);
        }
        String effectiveFormat = format == null || format.isBlank() ? inferFormat(file) : format.trim();
        try {
            String content = Files.readString(file, StandardCharsets.UTF_8);
            if (content.startsWith("\uFEFF")) {
                content = content.substring(1);
            }
            if ("CSV".equalsIgnoreCase(effectiveFormat)) {
                return parseCsv(content, file);
            }
            if ("JSON".equalsIgnoreCase(effectiveFormat)) {
                return parseJson(content, file);
            }
            throw new ManifestModel.ConfigException("unsupported data format " + effectiveFormat + " for " + file);
        } catch (IOException ex) {
            throw new ManifestModel.ConfigException("unable to read fixture " + file + ": " + ex.getMessage());
        }
    }

    private static String inferFormat(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        if (name.endsWith(".csv")) {
            return "CSV";
        }
        if (name.endsWith(".json")) {
            return "JSON";
        }
        throw new ManifestModel.ConfigException("cannot infer data format from file name: " + file);
    }

    private static List<Map<String, Object>> parseJson(String content, Path file) {
        JsonNode root;
        try {
            root = MAPPER.readTree(content);
        } catch (IOException ex) {
            throw new ManifestModel.ConfigException("invalid JSON fixture " + file + ": " + ex.getMessage());
        }
        JsonNode rowsNode = root;
        if (root != null && root.isObject()) {
            for (String field : List.of("rows", "root", "data", "list")) {
                JsonNode candidate = root.get(field);
                if (candidate != null && candidate.isArray()) {
                    rowsNode = candidate;
                    break;
                }
            }
        }
        if (rowsNode == null || !rowsNode.isArray()) {
            throw new ManifestModel.ConfigException("JSON fixture must be an array or contain rows/root/data/list: " + file);
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        for (JsonNode rowNode : rowsNode) {
            if (rowNode == null || !rowNode.isObject()) {
                throw new ManifestModel.ConfigException("JSON fixture rows must be objects: " + file);
            }
            Map<String, Object> row = new LinkedHashMap<>();
            rowNode.fields().forEachRemaining(entry -> row.put(entry.getKey(), convertNode(entry.getValue())));
            rows.add(row);
        }
        return rows;
    }

    private static Object convertNode(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            return null;
        }
        if (node.isNumber()) {
            if (node.isDouble() || node.isFloat()) {
                double value = node.doubleValue();
                if (!Double.isFinite(value)) {
                    return new RawNonFinite(node.asText());
                }
            }
            BigDecimal decimal = node.decimalValue();
            if (decimal.abs().compareTo(MAX_FINITE) > 0) {
                return new RawNonFinite(node.asText());
            }
            return decimal;
        }
        if (node.isBoolean()) {
            return node.booleanValue();
        }
        if (node.isTextual()) {
            return node.textValue();
        }
        return node.toString();
    }

    private static List<Map<String, Object>> parseCsv(String content, Path file) {
        List<List<String>> records = splitCsv(content);
        if (records.isEmpty()) {
            return List.of();
        }
        List<String> header = records.get(0);
        List<Map<String, Object>> rows = new ArrayList<>();
        for (int i = 1; i < records.size(); i++) {
            List<String> record = records.get(i);
            if (record.size() == 1 && record.get(0).isBlank()) {
                continue;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            for (int c = 0; c < header.size(); c++) {
                String column = header.get(c);
                if (column == null || column.isBlank()) {
                    continue;
                }
                String value = c < record.size() ? record.get(c) : "";
                row.put(column.trim(), value);
            }
            rows.add(row);
        }
        return rows;
    }

    private static List<List<String>> splitCsv(String content) {
        List<List<String>> records = new ArrayList<>();
        List<String> current = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;
        int length = content.length();
        for (int i = 0; i < length; i++) {
            char ch = content.charAt(i);
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < length && content.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    field.append(ch);
                }
                continue;
            }
            if (ch == '"') {
                inQuotes = true;
            } else if (ch == ',') {
                current.add(field.toString());
                field.setLength(0);
            } else if (ch == '\r' || ch == '\n') {
                if (ch == '\r' && i + 1 < length && content.charAt(i + 1) == '\n') {
                    i++;
                }
                current.add(field.toString());
                field.setLength(0);
                records.add(current);
                current = new ArrayList<>();
            } else {
                field.append(ch);
            }
        }
        if (field.length() > 0 || !current.isEmpty()) {
            current.add(field.toString());
            records.add(current);
        }
        return records;
    }

    public static NormalizedValue normalize(Object raw, boolean present,
                                            ManifestModel.ColumnSchema column,
                                            ToleranceProfile profile) {
        if (!present) {
            return new NormalizedValue(ValueKind.MISSING, null, null, null);
        }
        if (raw == null) {
            return new NormalizedValue(ValueKind.NULL, null, null, "null");
        }
        if (raw instanceof RawNonFinite nonFinite) {
            return new NormalizedValue(ValueKind.NON_FINITE, null, null, nonFinite.token());
        }
        String rawText = String.valueOf(raw);
        ToleranceProfile.Category category = column.category();

        if (category.isNumeric()) {
            return normalizeNumber(raw, rawText, column, profile, category);
        }
        if (category == ToleranceProfile.Category.DATE) {
            return normalizeDate(rawText, column);
        }
        if (category == ToleranceProfile.Category.BOOLEAN) {
            return normalizeBoolean(raw, rawText);
        }
        return normalizeString(raw, rawText, column);
    }

    private static NormalizedValue normalizeNumber(Object raw, String rawText,
                                                   ManifestModel.ColumnSchema column,
                                                   ToleranceProfile profile,
                                                   ToleranceProfile.Category category) {
        String text = rawText.trim();
        if (isNonFiniteToken(text)) {
            return new NormalizedValue(ValueKind.NON_FINITE, null, null, rawText);
        }
        String numeric = text;
        if ("percentValue".equalsIgnoreCase(column.percentEncoding())) {
            if (numeric.endsWith("%")) {
                numeric = numeric.substring(0, numeric.length() - 1).trim();
            }
        }
        if (numeric.endsWith("%")) {
            numeric = numeric.substring(0, numeric.length() - 1).trim();
        }
        BigDecimal decimal;
        try {
            if (raw instanceof BigDecimal bd) {
                decimal = bd;
            } else if (raw instanceof Number number) {
                decimal = new BigDecimal(number.toString());
            } else {
                decimal = new BigDecimal(numeric);
            }
        } catch (NumberFormatException ex) {
            return new NormalizedValue(ValueKind.INVALID, null, null, rawText);
        }
        if (decimal.abs().compareTo(MAX_FINITE) > 0) {
            return new NormalizedValue(ValueKind.NON_FINITE, null, null, rawText);
        }
        if (decimal.signum() == 0) {
            decimal = BigDecimal.ZERO;
        }
        if (column.outputScale() != null) {
            decimal = decimal.setScale(column.outputScale(), RoundingMode.HALF_UP);
            if (decimal.signum() == 0) {
                decimal = BigDecimal.ZERO;
            }
        }
        return new NormalizedValue(ValueKind.NUMBER, decimal, decimal.toPlainString(), rawText);
    }

    private static NormalizedValue normalizeString(Object raw, String rawText,
                                                  ManifestModel.ColumnSchema column) {
        String text = raw instanceof BigDecimal decimal
                ? decimal.stripTrailingZeros().toPlainString()
                : rawText;
        if (column.trim()) {
            text = text.trim();
        }
        text = Normalizer.normalize(text, Normalizer.Form.NFC);
        return new NormalizedValue(ValueKind.STRING, null, text, rawText);
    }

    private static NormalizedValue normalizeBoolean(Object raw, String rawText) {
        if (raw instanceof Boolean bool) {
            return new NormalizedValue(ValueKind.BOOLEAN, null, Boolean.toString(bool), rawText);
        }
        String text = rawText.trim().toLowerCase(Locale.ROOT);
        if ("true".equals(text) || "1".equals(text) || "y".equals(text) || "yes".equals(text)) {
            return new NormalizedValue(ValueKind.BOOLEAN, null, "true", rawText);
        }
        if ("false".equals(text) || "0".equals(text) || "n".equals(text) || "no".equals(text)) {
            return new NormalizedValue(ValueKind.BOOLEAN, null, "false", rawText);
        }
        return new NormalizedValue(ValueKind.INVALID, null, null, rawText);
    }

    private static NormalizedValue normalizeDate(String rawText, ManifestModel.ColumnSchema column) {
        String text = rawText.trim();
        for (String pattern : column.datePatterns()) {
            try {
                if ("epochMillis".equalsIgnoreCase(pattern)) {
                    Instant instant = Instant.ofEpochMilli(Long.parseLong(text));
                    return dateResult(instant.atZone(SHANGHAI).toOffsetDateTime()
                            .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME), rawText);
                }
                if (pattern.contains("H") || pattern.contains("h") || pattern.contains("m")) {
                    if (pattern.contains("X") || pattern.contains("Z") || pattern.contains("x")) {
                        OffsetDateTime odt = OffsetDateTime.parse(text, DateTimeFormatter.ofPattern(pattern));
                        return dateResult(odt.atZoneSameInstant(SHANGHAI)
                                .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME), rawText);
                    }
                    LocalDateTime ldt = LocalDateTime.parse(text, DateTimeFormatter.ofPattern(pattern));
                    return dateResult(ldt.atZone(SHANGHAI).toOffsetDateTime()
                            .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME), rawText);
                }
                LocalDate date = LocalDate.parse(text, DateTimeFormatter.ofPattern(pattern));
                return dateResult(date.toString(), rawText);
            } catch (RuntimeException ignored) {
                // try next pattern
            }
        }
        try {
            if (text.endsWith("Z") || text.matches(".*[+-]\\d{2}:?\\d{2}$")) {
                OffsetDateTime odt = OffsetDateTime.parse(text);
                return dateResult(odt.atZoneSameInstant(SHANGHAI)
                        .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME), rawText);
            }
            if (text.contains("T") || text.contains(" ")) {
                LocalDateTime ldt = LocalDateTime.parse(text.replace(' ', 'T'));
                return dateResult(ldt.atZone(SHANGHAI).toOffsetDateTime()
                        .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME), rawText);
            }
            LocalDate date = LocalDate.parse(text);
            return dateResult(date.toString(), rawText);
        } catch (DateTimeParseException ex) {
            return new NormalizedValue(ValueKind.INVALID, null, null, rawText);
        }
    }

    private static NormalizedValue dateResult(String iso, String rawText) {
        int year = -1;
        if (iso.length() >= 4) {
            try {
                year = Integer.parseInt(iso.substring(0, 4));
            } catch (NumberFormatException ignored) {
                year = -1;
            }
        }
        if (year < 1900 || year > 2100) {
            return new NormalizedValue(ValueKind.INVALID, null, null, rawText);
        }
        return new NormalizedValue(ValueKind.DATE, null, iso, rawText);
    }

    private static boolean isNonFiniteToken(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        return "nan".equals(lower) || "+nan".equals(lower) || "-nan".equals(lower)
                || "infinity".equals(lower) || "+infinity".equals(lower) || "-infinity".equals(lower)
                || "inf".equals(lower) || "+inf".equals(lower) || "-inf".equals(lower);
    }

    public static boolean valuesEqual(NormalizedValue oldValue, NormalizedValue newValue) {
        if (oldValue == null || newValue == null) {
            return oldValue == newValue;
        }
        if (oldValue.kind() != newValue.kind()) {
            return false;
        }
        return switch (oldValue.kind()) {
            case NUMBER -> oldValue.number() != null && newValue.number() != null
                    && oldValue.number().compareTo(newValue.number()) == 0;
            case MISSING -> true;
            case NULL -> true;
            default -> java.util.Objects.equals(oldValue.text(), newValue.text());
        };
    }

    public static ZoneId shanghaiZone() {
        return SHANGHAI;
    }

    public static OffsetDateTime toShanghai(Instant instant) {
        return instant.atOffset(ZoneOffset.ofHours(8)).atZoneSameInstant(SHANGHAI).toOffsetDateTime();
    }

    public record RawNonFinite(String token) {
    }
}
