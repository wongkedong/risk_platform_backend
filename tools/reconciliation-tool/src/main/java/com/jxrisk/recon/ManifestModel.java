package com.jxrisk.recon;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Loads and validates the reconciliation manifest and field schemas.
 */
public final class ManifestModel {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private ManifestModel() {
    }

    public static Manifest load(Path manifestPath) {
        if (manifestPath == null) {
            throw new ConfigException("manifest path is required");
        }
        Path normalized = manifestPath.toAbsolutePath().normalize();
        if (!Files.isRegularFile(normalized)) {
            throw new ConfigException("manifest file not found: " + normalized);
        }
        JsonNode root;
        try {
            root = MAPPER.readTree(Files.readString(normalized, StandardCharsets.UTF_8));
        } catch (JsonProcessingException ex) {
            throw new ConfigException("invalid manifest JSON: " + ex.getOriginalMessage());
        } catch (IOException ex) {
            throw new ConfigException("unable to read manifest: " + ex.getMessage());
        }
        if (root == null || !root.isObject()) {
            throw new ConfigException("manifest root must be a JSON object");
        }
        String version = text(root, "version", "1.0");
        String timezone = text(root, "timezone", "Asia/Shanghai");
        BigDecimal maxTailRatio = decimal(root, "maxTailRatio", new BigDecimal("0.001"));
        int maxTailRows = integer(root, "maxTailRows", 20);

        List<ApprovedKnownBug> approved = new ArrayList<>();
        JsonNode approvedNode = root.get("approvedKnownBugs");
        if (approvedNode != null && approvedNode.isArray()) {
            for (JsonNode item : approvedNode) {
                if (item == null || !item.isObject()) {
                    throw new ConfigException("approvedKnownBugs entries must be objects");
                }
                approved.add(new ApprovedKnownBug(
                        text(item, "ticket", null),
                        text(item, "caseId", null),
                        text(item, "column", null),
                        text(item, "key", null),
                        text(item, "reason", null)));
            }
        }

        JsonNode casesNode = root.get("cases");
        if (casesNode == null || !casesNode.isArray() || casesNode.isEmpty()) {
            throw new ConfigException("manifest must declare at least one case");
        }
        List<CaseSpec> cases = new ArrayList<>();
        java.util.Set<String> caseIds = new java.util.LinkedHashSet<>();
        for (JsonNode item : casesNode) {
            if (item == null || !item.isObject()) {
                throw new ConfigException("cases entries must be objects");
            }
            String caseId = text(item, "caseId", null);
            if (caseId == null || caseId.isBlank()) {
                throw new ConfigException("caseId must not be blank");
            }
            if (!caseIds.add(caseId)) {
                throw new ConfigException("duplicate caseId: " + caseId);
            }
            String oldFile = text(item, "oldFile", null);
            String newFile = text(item, "newFile", null);
            String schemaFile = text(item, "schemaFile", null);
            if (oldFile == null || newFile == null || schemaFile == null) {
                throw new ConfigException("case " + caseId + " must declare oldFile/newFile/schemaFile");
            }
            List<String> keyColumns = stringList(item.get("keyColumns"));
            if (keyColumns.isEmpty()) {
                throw new ConfigException("case " + caseId + " must declare non-empty keyColumns");
            }
            String compareMode = text(item, "compareMode", "SET").toUpperCase(Locale.ROOT);
            if (!List.of("SET", "ORDERED", "AGGREGATE").contains(compareMode)) {
                throw new ConfigException("case " + caseId + " has unsupported compareMode: " + compareMode);
            }
            Map<String, ToleranceProfile.ToleranceOverride> overrides = parseToleranceProfile(item.get("toleranceProfile"));
            List<ExpectedDiff> expectedDiffs = new ArrayList<>();
            JsonNode expectedNode = item.get("expectedDiffs");
            if (expectedNode != null && expectedNode.isArray()) {
                for (JsonNode exp : expectedNode) {
                    if (exp == null || !exp.isObject()) {
                        throw new ConfigException("case " + caseId + " expectedDiffs entries must be objects");
                    }
                    expectedDiffs.add(new ExpectedDiff(
                            text(exp, "level", DiffEngine.KNOWN_LEGACY_BUG_FIX),
                            text(exp, "ticket", null),
                            text(exp, "column", null),
                            text(exp, "key", null),
                            text(exp, "oldValue", null),
                            text(exp, "newValue", null),
                            text(exp, "reason", null)));
                }
            }
            cases.add(new CaseSpec(
                    caseId,
                    text(item, "sampleType", "UNKNOWN"),
                    text(item, "title", caseId),
                    oldFile,
                    newFile,
                    schemaFile,
                    text(item, "dataFormat", null),
                    keyColumns,
                    compareMode,
                    stringList(item.get("ignoreColumns")),
                    bool(item, "emptyEquivalent", false),
                    overrides,
                    expectedDiffs));
        }
        return new Manifest(version, timezone, maxTailRatio, maxTailRows,
                List.copyOf(approved), List.copyOf(cases), normalized.getParent());
    }

    public static Schema loadSchema(Path schemaPath) {
        if (schemaPath == null || !Files.isRegularFile(schemaPath)) {
            throw new ConfigException("schema file not found: " + schemaPath);
        }
        JsonNode root;
        try {
            root = MAPPER.readTree(Files.readString(schemaPath, StandardCharsets.UTF_8));
        } catch (JsonProcessingException ex) {
            throw new ConfigException("invalid schema JSON " + schemaPath + ": " + ex.getOriginalMessage());
        } catch (IOException ex) {
            throw new ConfigException("unable to read schema " + schemaPath + ": " + ex.getMessage());
        }
        JsonNode columnsNode = root == null ? null : root.get("columns");
        if (columnsNode == null || !columnsNode.isArray() || columnsNode.isEmpty()) {
            throw new ConfigException("schema must declare at least one column: " + schemaPath);
        }
        List<ColumnSchema> columns = new ArrayList<>();
        for (JsonNode node : columnsNode) {
            if (node == null || !node.isObject()) {
                throw new ConfigException("schema columns must be objects: " + schemaPath);
            }
            String name = text(node, "name", null);
            if (name == null || name.isBlank()) {
                throw new ConfigException("schema column name must not be blank: " + schemaPath);
            }
            String categoryRaw = text(node, "category", null);
            if (categoryRaw == null || categoryRaw.isBlank()) {
                throw new ConfigException("schema column " + name + " must declare category");
            }
            ToleranceProfile.Category category;
            try {
                category = ToleranceProfile.Category.valueOf(categoryRaw.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ex) {
                throw new ConfigException("schema column " + name + " has unknown category: " + categoryRaw);
            }
            columns.add(new ColumnSchema(
                    name,
                    category,
                    text(node, "logicalType", category.name()),
                    optionalInt(node, "precision"),
                    optionalInt(node, "scale"),
                    optionalInt(node, "oldScale"),
                    optionalInt(node, "newScale"),
                    text(node, "oldLogicalType", null),
                    text(node, "newLogicalType", null),
                    bool(node, "nullable", true),
                    text(node, "unit", null),
                    text(node, "percentEncoding", "decimal"),
                    stringList(node.get("datePatterns")).isEmpty()
                            ? List.of("yyyy-MM-dd") : stringList(node.get("datePatterns")),
                    bool(node, "trim", false),
                    optionalInt(node, "outputScale"),
                    bool(node, "redLine", false),
                    bool(node, "ignore", false)));
        }
        return new Schema(List.copyOf(columns));
    }

    private static Map<String, ToleranceProfile.ToleranceOverride> parseToleranceProfile(JsonNode node) {
        if (node == null || node.isNull()) {
            return Map.of();
        }
        if (!node.isObject()) {
            throw new ConfigException("toleranceProfile must be an object");
        }
        Map<String, ToleranceProfile.ToleranceOverride> result = new java.util.LinkedHashMap<>();
        node.fields().forEachRemaining(entry -> {
            JsonNode value = entry.getValue();
            if (value == null || !value.isObject()) {
                throw new ConfigException("toleranceProfile." + entry.getKey() + " must be an object");
            }
            BigDecimal abs = value.has("absTol") ? new BigDecimal(value.get("absTol").asText()) : null;
            BigDecimal rel = value.has("relTol") ? new BigDecimal(value.get("relTol").asText()) : null;
            result.put(entry.getKey().toUpperCase(Locale.ROOT),
                    new ToleranceProfile.ToleranceOverride(abs, rel));
        });
        return Map.copyOf(result);
    }

    private static String text(JsonNode node, String field, String defaultValue) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return defaultValue;
        }
        String text = value.asText();
        return text == null ? defaultValue : text;
    }

    private static BigDecimal decimal(JsonNode node, String field, BigDecimal defaultValue) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return defaultValue;
        }
        try {
            return new BigDecimal(value.asText());
        } catch (NumberFormatException ex) {
            throw new ConfigException(field + " must be a decimal number");
        }
    }

    private static int integer(JsonNode node, String field, int defaultValue) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return defaultValue;
        }
        if (!value.canConvertToInt()) {
            throw new ConfigException(field + " must be an integer");
        }
        return value.intValue();
    }

    private static Integer optionalInt(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        if (!value.canConvertToInt()) {
            throw new ConfigException(field + " must be an integer");
        }
        return value.intValue();
    }

    private static boolean bool(JsonNode node, String field, boolean defaultValue) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return defaultValue;
        }
        return value.asBoolean(defaultValue);
    }

    private static List<String> stringList(JsonNode arrayNode) {
        List<String> values = new ArrayList<>();
        if (arrayNode == null || !arrayNode.isArray()) {
            return values;
        }
        for (JsonNode item : arrayNode) {
            if (item != null && !item.isNull()) {
                String text = item.asText();
                if (text != null && !text.isBlank()) {
                    values.add(text.trim());
                }
            }
        }
        return values;
    }

    public static final class ConfigException extends RuntimeException {
        public ConfigException(String message) {
            super(message);
        }
    }

    public record Manifest(
            String version,
            String timezone,
            BigDecimal maxTailRatio,
            int maxTailRows,
            List<ApprovedKnownBug> approvedKnownBugs,
            List<CaseSpec> cases,
            Path baseDir) {
    }

    public record ApprovedKnownBug(String ticket, String caseId, String column, String key, String reason) {
    }

    public record CaseSpec(
            String caseId,
            String sampleType,
            String title,
            String oldFile,
            String newFile,
            String schemaFile,
            String dataFormat,
            List<String> keyColumns,
            String compareMode,
            List<String> ignoreColumns,
            boolean emptyEquivalent,
            Map<String, ToleranceProfile.ToleranceOverride> toleranceProfile,
            List<ExpectedDiff> expectedDiffs) {
    }

    public record ExpectedDiff(
            String level,
            String ticket,
            String column,
            String key,
            String oldValue,
            String newValue,
            String reason) {
    }

    public record Schema(List<ColumnSchema> columns) {
        public ColumnSchema find(String name) {
            for (ColumnSchema column : columns) {
                if (column.name().equals(name)) {
                    return column;
                }
            }
            return null;
        }
    }

    public record ColumnSchema(
            String name,
            ToleranceProfile.Category category,
            String logicalType,
            Integer precision,
            Integer scale,
            Integer oldScale,
            Integer newScale,
            String oldLogicalType,
            String newLogicalType,
            boolean nullable,
            String unit,
            String percentEncoding,
            List<String> datePatterns,
            boolean trim,
            Integer outputScale,
            boolean redLine,
            boolean ignore) {
    }
}
