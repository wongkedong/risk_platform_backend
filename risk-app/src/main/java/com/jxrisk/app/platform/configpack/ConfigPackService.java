package com.jxrisk.app.platform.configpack;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.app.platform.config.PlatformDataSource;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Versioned standard config-pack export / dry-run diff / transactional import / rollback.
 * Covers unified dictionaries, monitoring indicator rules, report templates and declarative
 * semantic views. All metadata mutations run in MySQL through parameterized statements.
 */
@Service
public class ConfigPackService {

    public static final String SCHEMA_VERSION = "1.0";
    public static final String SECTION_DICTIONARIES = "dictionaries";
    public static final String SECTION_MONITORING_RULES = "monitoringRules";
    public static final String SECTION_REPORT_TEMPLATES = "reportTemplates";
    public static final String SECTION_SEMANTIC_VIEWS = "semanticViews";

    public static final String CATEGORY_DICTIONARY = "dictionary";
    public static final String CATEGORY_MONITORING_RULE = "monitoringRule";
    public static final String CATEGORY_REPORT_TEMPLATE = "reportTemplate";
    public static final String CATEGORY_SEMANTIC_VIEW = "semanticView";

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final List<String> DICT_SOURCES = List.of("sys", "upms", "jxu");

    private final ConfigPackSnapshotRepository historyRepository;
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;
    private final ObjectMapper canonicalMapper;

    public ConfigPackService(ConfigPackSnapshotRepository historyRepository,
                             PlatformDataSource platformDataSource,
                             ObjectMapper objectMapper) {
        this.historyRepository = historyRepository;
        this.jdbc = platformDataSource.jdbcTemplate();
        this.objectMapper = objectMapper;
        this.canonicalMapper = objectMapper.copy()
                .configure(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true);
    }

    // ------------------------------------------------------------------ export

    public Map<String, Object> exportPack(String packName, String operator) {
        String name = packName == null || packName.isBlank() ? "standard-config-pack" : packName.trim();
        Map<String, Object> payload = buildCurrentPayload();
        String payloadJson = toJson(payload);
        String checksum = sha256(canonicalizeJsonString(payloadJson));

        Map<String, Object> pack = new LinkedHashMap<>();
        pack.put("schemaVersion", SCHEMA_VERSION);
        pack.put("packName", name);
        pack.put("exportedAt", LocalDateTime.now().toString());
        pack.put("checksum", checksum);
        pack.put("payload", payload);

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("dictionaries", ((List<?>) payload.get(SECTION_DICTIONARIES)).size());
        summary.put("monitoringRules", ((List<?>) payload.get(SECTION_MONITORING_RULES)).size());
        summary.put("reportTemplates", ((List<?>) payload.get(SECTION_REPORT_TEMPLATES)).size());
        summary.put("semanticViews", ((List<?>) payload.get(SECTION_SEMANTIC_VIEWS)).size());
        long historyId = historyRepository.insert(new ConfigPackSnapshotRepository.HistoryRow(
                null, name, SCHEMA_VERSION, checksum, "EXPORT", "SUCCEEDED",
                toJson(summary), toJson(pack), null,
                normalizeOperator(operator), LocalDateTime.now(), false, null, null));
        pack.put("historyId", historyId);
        return pack;
    }

    // ------------------------------------------------------------------ dry-run

    public Map<String, Object> dryRun(JsonNode requestBody) {
        JsonNode pack = resolvePackNode(requestBody);
        verifyPack(pack);
        JsonNode payload = pack.get("payload");
        PackState desired = parsePayload(payload);
        PackState current = parsePayload(objectMapper.valueToTree(buildCurrentPayload()));
        DiffResult diff = diff(current, desired);
        return buildDryRunResult(pack, diff);
    }

    // ------------------------------------------------------------------ apply

    @Transactional
    public Map<String, Object> applyImport(JsonNode requestBody, String operator) {
        JsonNode pack = resolvePackNode(requestBody);
        verifyPack(pack);
        JsonNode payload = pack.get("payload");
        PackState desired = parsePayload(payload);
        PackState current = parsePayload(objectMapper.valueToTree(buildCurrentPayload()));
        DiffResult diff = diff(current, desired);
        String user = normalizeOperator(operator);

        List<Map<String, Object>> snapshotEntries = new ArrayList<>();
        for (CategoryDiff categoryDiff : diff.categories()) {
            for (Map<String, Object> entry : categoryDiff.added()) {
                snapshotEntries.add(snapshotEntry(categoryDiff.category(), entryKey(categoryDiff.category(), entry), null));
            }
            for (Map<String, Object> entry : categoryDiff.modified()) {
                Map<String, Object> before = categoryDiff.beforeByKey().get(entryKey(categoryDiff.category(), entry));
                snapshotEntries.add(snapshotEntry(categoryDiff.category(), entryKey(categoryDiff.category(), entry), before));
            }
        }

        for (CategoryDiff categoryDiff : diff.categories()) {
            for (Map<String, Object> entry : categoryDiff.added()) {
                writeEntry(categoryDiff.category(), entry, user);
            }
            for (Map<String, Object> entry : categoryDiff.modified()) {
                writeEntry(categoryDiff.category(), entry, user);
            }
        }

        Map<String, Object> summary = diff.summary();
        String checksum = pack.hasNonNull("checksum") ? pack.get("checksum").asText() : null;
        String schemaVersion = pack.hasNonNull("schemaVersion") ? pack.get("schemaVersion").asText() : SCHEMA_VERSION;
        long historyId = historyRepository.insert(new ConfigPackSnapshotRepository.HistoryRow(
                null, packNameOf(pack), schemaVersion, checksum, "IMPORT", "SUCCEEDED",
                toJson(summary), toJson(pack), toJson(snapshotEntries),
                user, LocalDateTime.now(), false, null, null));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("historyId", historyId);
        result.put("packHistoryId", historyId);
        result.put("status", "SUCCEEDED");
        result.put("schemaVersion", schemaVersion);
        result.put("checksum", checksum);
        result.put("summary", summary);
        result.put("added", diff.flatAdded());
        result.put("modified", diff.flatModified());
        result.put("unchanged", diff.flatUnchanged());
        return result;
    }

    // ------------------------------------------------------------------ rollback

    @Transactional
    public Map<String, Object> rollback(long historyId, String operator) {
        ConfigPackSnapshotRepository.HistoryRow history = historyRepository.findById(historyId)
                .orElseThrow(() -> new PlatformException(ErrorCode.MODEL_NOT_FOUND,
                        "配置包历史记录不存在: " + historyId));
        if (history.rolledBack()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                    "该配置包历史已回滚: " + historyId);
        }
        if (history.snapshotJson() == null || history.snapshotJson().isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                    "该配置包历史缺少可回滚快照: " + historyId);
        }
        JsonNode snapshot = readTree(history.snapshotJson());
        if (snapshot == null || !snapshot.isArray()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                    "配置包回滚快照格式非法: " + historyId);
        }
        String user = normalizeOperator(operator);
        int restored = 0;
        for (JsonNode item : snapshot) {
            String category = item.path("category").asText();
            String key = item.path("key").asText();
            JsonNode beforeNode = item.get("before");
            if (beforeNode == null || beforeNode.isNull()) {
                deleteEntry(category, key);
            } else {
                Map<String, Object> before = toMap(beforeNode);
                writeEntry(category, before, user);
            }
            restored++;
        }
        LocalDateTime now = LocalDateTime.now();
        historyRepository.markRolledBack(historyId, now);

        Map<String, Object> rollbackSummary = new LinkedHashMap<>();
        rollbackSummary.put("sourceHistoryId", historyId);
        rollbackSummary.put("restoredEntries", restored);
        long rollbackHistoryId = historyRepository.insert(new ConfigPackSnapshotRepository.HistoryRow(
                null, history.packName(), history.schemaVersion(), history.checksum(),
                "ROLLBACK", "SUCCEEDED", toJson(rollbackSummary), history.packJson(), null,
                user, now, false, null, historyId));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("historyId", historyId);
        result.put("packHistoryId", historyId);
        result.put("rollbackHistoryId", rollbackHistoryId);
        result.put("rolledBack", true);
        result.put("restoredEntries", restored);
        result.put("status", "SUCCEEDED");
        return result;
    }

    // ------------------------------------------------------------------ payload snapshots

    private Map<String, Object> buildCurrentPayload() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put(SECTION_DICTIONARIES, readDictionaries());
        payload.put(SECTION_MONITORING_RULES, readRawRows("li_isup_indicator", "IND_ID"));
        payload.put(SECTION_REPORT_TEMPLATES, readRawRows("tm_custom_template", "ID"));
        payload.put(SECTION_SEMANTIC_VIEWS, readSemanticViews());
        return payload;
    }

    private List<Map<String, Object>> readDictionaries() {
        List<Map<String, Object>> result = new ArrayList<>();
        result.addAll(readDictionarySource("sys", "sys_datadict_list", "DICT_CODE",
                "ITEM_CODE", "ITEM_VALUE", "ORDER_NO", "DEFAULT_VALUE", null, null));
        result.addAll(readDictionarySource("upms", "tm_sttc_datadict", "CLSNO",
                "ITEMCODE", "CNNAME", "ORDERNO", "DEFAULTVALUE", "TM_FLAG", "EFFECTFLAG"));
        result.addAll(readDictionarySource("jxu", "jxu_datadict_list", "DICT_CODE",
                "ITEM_CODE", "ITEM_VALUE", "ORDER_NO", "DEFAULT_VALUE", null, null));
        return result;
    }

    private List<Map<String, Object>> readDictionarySource(String source, String table, String dictCodeCol,
                                                           String itemCodeCol, String itemValueCol,
                                                           String orderCol, String defaultCol,
                                                           String activeFlagCol, String effectFlagCol) {
        if (!tableExists(table)) {
            return List.of();
        }
        List<Map<String, Object>> rows = readRawRows(table, null);
        Map<String, Map<String, Object>> grouped = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            if (activeFlagCol != null && row.get(activeFlagCol) != null
                    && !"E".equalsIgnoreCase(String.valueOf(row.get(activeFlagCol)))) {
                continue;
            }
            if (effectFlagCol != null && row.get(effectFlagCol) != null
                    && !"E".equalsIgnoreCase(String.valueOf(row.get(effectFlagCol)))) {
                continue;
            }
            String dictCode = stringValue(row.get(dictCodeCol));
            if (dictCode == null) {
                continue;
            }
            Map<String, Object> entry = grouped.computeIfAbsent(dictCode, code -> {
                Map<String, Object> created = new LinkedHashMap<>();
                created.put("source", source);
                created.put("dictCode", code);
                created.put("items", new ArrayList<Map<String, Object>>());
                return created;
            });
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> items = (List<Map<String, Object>>) entry.get("items");
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("code", stringValue(row.get(itemCodeCol)));
            item.put("label", stringValue(row.get(itemValueCol)));
            item.put("orderNo", intValue(row.get(orderCol)));
            item.put("defaultValue", stringValue(row.get(defaultCol)));
            items.add(item);
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> entry : grouped.values()) {
            result.add(normalizeDictEntry(entry));
        }
        result.sort((a, b) -> String.valueOf(a.get("key")).compareTo(String.valueOf(b.get("key"))));
        List<Map<String, Object>> cleaned = new ArrayList<>();
        for (Map<String, Object> entry : result) {
            Map<String, Object> copy = new LinkedHashMap<>(entry);
            copy.remove("key");
            cleaned.add(copy);
        }
        return cleaned;
    }

    private List<Map<String, Object>> readRawRows(String table, String orderByColumn) {
        if (!tableExists(table)) {
            return List.of();
        }
        String sql = "SELECT * FROM " + table
                + (orderByColumn == null || orderByColumn.isBlank() ? "" : " ORDER BY " + orderByColumn);
        List<Map<String, Object>> rows = jdbc.query(sql, rs -> {
            List<Map<String, Object>> result = new ArrayList<>();
            ResultSetMetaData meta = rs.getMetaData();
            int count = meta.getColumnCount();
            while (rs.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                for (int i = 1; i <= count; i++) {
                    String column = meta.getColumnLabel(i).toUpperCase(Locale.ROOT);
                    row.put(column, jsonFriendly(rs.getObject(i)));
                }
                result.add(row);
            }
            return result;
        });
        return rows == null ? List.of() : rows;
    }

    private List<Map<String, Object>> readSemanticViews() {
        if (!tableExists("dm_semantic_view") || !tableExists("dm_semantic_field")) {
            return List.of();
        }
        List<Map<String, Object>> rows = jdbc.query(
                "SELECT view_code, view_name, description, datasource, table_name, default_sort, "
                        + "required_permission, export_enabled, status, version_no, base_filter "
                        + "FROM dm_semantic_view WHERE deleted = 0 ORDER BY view_code",
                (rs, rowNum) -> {
                    Map<String, Object> view = new LinkedHashMap<>();
                    view.put("viewCode", rs.getString("view_code"));
                    view.put("viewName", rs.getString("view_name"));
                    view.put("description", rs.getString("description"));
                    view.put("datasource", rs.getString("datasource"));
                    view.put("tableName", rs.getString("table_name"));
                    view.put("defaultSort", rs.getString("default_sort"));
                    view.put("requiredPermission", rs.getString("required_permission"));
                    view.put("exportEnabled", rs.getInt("export_enabled") != 0);
                    view.put("status", rs.getString("status"));
                    view.put("versionNo", rs.getInt("version_no"));
                    view.put("baseFilter", rs.getString("base_filter"));
                    view.put("fields", new ArrayList<Map<String, Object>>());
                    return view;
                });
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> view : rows) {
            String viewCode = String.valueOf(view.get("viewCode"));
            List<Map<String, Object>> fields = jdbc.query(
                    "SELECT field_code, physical_column, display_name, field_type, aggregate_expr, "
                            + "dict_code, filterable, scale_no, column_width, sort_no "
                            + "FROM dm_semantic_field WHERE view_code = ? ORDER BY sort_no, id",
                    (rs, rowNum) -> {
                        Map<String, Object> field = new LinkedHashMap<>();
                        field.put("fieldCode", rs.getString("field_code"));
                        field.put("physicalColumn", rs.getString("physical_column"));
                        field.put("displayName", rs.getString("display_name"));
                        field.put("fieldType", rs.getString("field_type"));
                        field.put("aggregateExpr", rs.getString("aggregate_expr"));
                        field.put("dictCode", rs.getString("dict_code"));
                        field.put("filterable", rs.getInt("filterable") != 0);
                        field.put("scale", rs.getInt("scale_no"));
                        field.put("columnWidth", rs.getInt("column_width"));
                        field.put("sortNo", rs.getInt("sort_no"));
                        return field;
                    }, viewCode);
            view.put("fields", fields);
            result.add(normalizeView(view));
        }
        return result;
    }

    // ------------------------------------------------------------------ parsing & verification

    private JsonNode resolvePackNode(JsonNode requestBody) {
        if (requestBody == null || requestBody.isNull() || !requestBody.isObject()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "配置包内容不能为空");
        }
        JsonNode pack = requestBody;
        if (requestBody.has("pack") && requestBody.get("pack").isObject()) {
            pack = requestBody.get("pack");
        }
        if (!pack.has("payload") || !pack.get("payload").isObject()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "配置包缺少 payload 内容");
        }
        return pack;
    }

    private void verifyPack(JsonNode pack) {
        if (pack.hasNonNull("schemaVersion")) {
            String version = pack.get("schemaVersion").asText();
            if (!version.startsWith("1.")) {
                throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                        "不支持的配置包 schemaVersion: " + version);
            }
        }
        if (pack.hasNonNull("checksum")) {
            String expected = pack.get("checksum").asText();
            String actual = sha256(canonicalizeNode(pack.get("payload")));
            if (!expected.equalsIgnoreCase(actual)) {
                throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                        "配置包校验和不匹配，可能已被篡改");
            }
        }
    }

    private PackState parsePayload(JsonNode payload) {
        if (payload == null || !payload.isObject()) {
            return new PackState(List.of(), List.of(), List.of(), List.of());
        }
        return new PackState(
                parseDictionaries(payload.get(SECTION_DICTIONARIES)),
                parseRawSection(payload.get(SECTION_MONITORING_RULES), CATEGORY_MONITORING_RULE, "IND_ID"),
                parseRawSection(payload.get(SECTION_REPORT_TEMPLATES), CATEGORY_REPORT_TEMPLATE, "ID"),
                parseViews(payload.get(SECTION_SEMANTIC_VIEWS)));
    }

    private List<Map<String, Object>> parseDictionaries(JsonNode section) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (section == null || !section.isArray()) {
            return result;
        }
        for (JsonNode node : section) {
            if (node == null || !node.isObject()) {
                continue;
            }
            Map<String, Object> raw = toMap(node);
            Map<String, Object> normalized = normalizeDictEntry(raw);
            String source = String.valueOf(normalized.get("source"));
            if (!DICT_SOURCES.contains(source)) {
                throw new PlatformException(ErrorCode.INVALID_PARAMETER, "不支持的字典来源: " + source);
            }
            result.add(normalized);
        }
        result.sort((a, b) -> String.valueOf(a.get("key")).compareTo(String.valueOf(b.get("key"))));
        return result;
    }

    private List<Map<String, Object>> parseRawSection(JsonNode section, String category, String keyColumn) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (section == null || !section.isArray()) {
            return result;
        }
        for (JsonNode node : section) {
            if (node == null || !node.isObject()) {
                continue;
            }
            Map<String, Object> row = normalizeRowKeys(toMap(node));
            if (stringValue(row.get(keyColumn)) == null) {
                throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                        category + " 缺少主键 " + keyColumn);
            }
            result.add(row);
        }
        result.sort((a, b) -> String.valueOf(a.get(keyColumn)).compareTo(String.valueOf(b.get(keyColumn))));
        return result;
    }

    private List<Map<String, Object>> parseViews(JsonNode section) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (section == null || !section.isArray()) {
            return result;
        }
        for (JsonNode node : section) {
            if (node == null || !node.isObject()) {
                continue;
            }
            Map<String, Object> view = normalizeView(toMap(node));
            String code = stringValue(view.get("viewCode"));
            if (code == null) {
                throw new PlatformException(ErrorCode.INVALID_PARAMETER, "语义视图缺少 viewCode");
            }
            result.add(view);
        }
        result.sort((a, b) -> String.valueOf(a.get("viewCode")).compareTo(String.valueOf(b.get("viewCode"))));
        return result;
    }

    private Map<String, Object> normalizeDictEntry(Map<String, Object> raw) {
        String source = stringValue(raw.get("source"));
        String dictCode = stringValue(raw.get("dictCode"));
        if (source == null || dictCode == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "字典条目缺少 source 或 dictCode");
        }
        source = source.toLowerCase(Locale.ROOT);
        List<Map<String, Object>> items = new ArrayList<>();
        Object itemsObj = raw.get("items");
        if (itemsObj instanceof List<?> list) {
            for (Object element : list) {
                if (!(element instanceof Map<?, ?> itemMap)) {
                    continue;
                }
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("code", stringValue(itemMap.get("code")));
                item.put("label", stringValue(itemMap.get("label")));
                item.put("orderNo", intValue(itemMap.get("orderNo")));
                item.put("defaultValue", stringValue(itemMap.get("defaultValue")));
                items.add(item);
            }
        }
        items.sort((a, b) -> String.valueOf(a.get("code")).compareTo(String.valueOf(b.get("code"))));
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("source", source);
        entry.put("dictCode", dictCode);
        entry.put("items", items);
        entry.put("key", source + ":" + dictCode);
        return entry;
    }

    private Map<String, Object> normalizeView(Map<String, Object> raw) {
        String viewCode = stringValue(raw.get("viewCode"));
        String viewName = stringValue(raw.get("viewName"));
        if (viewCode == null || viewName == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "语义视图缺少 viewCode 或 viewName");
        }
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("viewCode", viewCode);
        view.put("viewName", viewName);
        view.put("description", stringValue(raw.get("description")));
        view.put("datasource", defaultString(stringValue(raw.get("datasource")), "mysql"));
        view.put("tableName", defaultString(stringValue(raw.get("tableName")), viewCode));
        view.put("defaultSort", stringValue(raw.get("defaultSort")));
        view.put("requiredPermission", stringValue(raw.get("requiredPermission")));
        view.put("exportEnabled", boolValue(raw.get("exportEnabled"), true));
        view.put("status", defaultString(stringValue(raw.get("status")), "ACTIVE"));
        view.put("versionNo", intValue(raw.get("versionNo")) == null ? 1 : intValue(raw.get("versionNo")));
        view.put("baseFilter", stringValue(raw.get("baseFilter")));

        List<Map<String, Object>> fields = new ArrayList<>();
        Object fieldsObj = raw.get("fields");
        if (fieldsObj instanceof List<?> list) {
            for (Object element : list) {
                if (!(element instanceof Map<?, ?> fieldMap)) {
                    continue;
                }
                Map<String, Object> field = new LinkedHashMap<>();
                String fieldCode = stringValue(fieldMap.get("fieldCode"));
                if (fieldCode == null) {
                    continue;
                }
                String type = defaultString(stringValue(fieldMap.get("fieldType")), "STRING").toUpperCase(Locale.ROOT);
                field.put("fieldCode", fieldCode);
                field.put("physicalColumn", defaultString(stringValue(fieldMap.get("physicalColumn")), fieldCode));
                field.put("displayName", defaultString(stringValue(fieldMap.get("displayName")), fieldCode));
                field.put("fieldType", type);
                field.put("aggregateExpr", stringValue(fieldMap.get("aggregateExpr")));
                field.put("dictCode", stringValue(fieldMap.get("dictCode")));
                field.put("filterable", boolValue(fieldMap.get("filterable"), true));
                Integer scale = intValue(fieldMap.get("scale"));
                field.put("scale", scale == null ? ("DECIMAL".equals(type) ? 2 : 0) : scale);
                Integer width = intValue(fieldMap.get("columnWidth"));
                field.put("columnWidth", width == null || width <= 0 ? 120 : width);
                Integer sortNo = intValue(fieldMap.get("sortNo"));
                field.put("sortNo", sortNo == null ? 0 : sortNo);
                fields.add(field);
            }
        }
        fields.sort((a, b) -> {
            int compare = Integer.compare((Integer) a.get("sortNo"), (Integer) b.get("sortNo"));
            return compare != 0 ? compare : String.valueOf(a.get("fieldCode"))
                    .compareTo(String.valueOf(b.get("fieldCode")));
        });
        view.put("fields", fields);
        return view;
    }

    private Map<String, Object> normalizeRowKeys(Map<String, Object> raw) {
        Map<String, Object> normalized = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : raw.entrySet()) {
            normalized.put(entry.getKey().toUpperCase(Locale.ROOT), normalizeScalar(entry.getValue()));
        }
        return normalized;
    }

    private Object normalizeScalar(Object value) {
        if (value instanceof Map<?, ?> || value instanceof List<?>) {
            return value;
        }
        return value;
    }

    // ------------------------------------------------------------------ diff

    private DiffResult diff(PackState current, PackState desired) {
        List<CategoryDiff> categories = List.of(
                diffCategory(CATEGORY_DICTIONARY, current.dictionaries(), desired.dictionaries(),
                        entry -> String.valueOf(entry.get("key"))),
                diffCategory(CATEGORY_MONITORING_RULE, current.monitoringRules(), desired.monitoringRules(),
                        entry -> stringValue(entry.get("IND_ID"))),
                diffCategory(CATEGORY_REPORT_TEMPLATE, current.reportTemplates(), desired.reportTemplates(),
                        entry -> stringValue(entry.get("ID"))),
                diffCategory(CATEGORY_SEMANTIC_VIEW, current.semanticViews(), desired.semanticViews(),
                        entry -> stringValue(entry.get("viewCode"))));
        return new DiffResult(categories);
    }

    private CategoryDiff diffCategory(String category, List<Map<String, Object>> current,
                                      List<Map<String, Object>> desired,
                                      KeyExtractor keyExtractor) {
        Map<String, Map<String, Object>> currentByKey = new LinkedHashMap<>();
        for (Map<String, Object> entry : current) {
            currentByKey.put(keyExtractor.key(entry), entry);
        }
        List<Map<String, Object>> added = new ArrayList<>();
        List<Map<String, Object>> modified = new ArrayList<>();
        List<Map<String, Object>> unchanged = new ArrayList<>();
        Map<String, Map<String, Object>> beforeByKey = new LinkedHashMap<>();
        for (Map<String, Object> entry : desired) {
            String key = keyExtractor.key(entry);
            Map<String, Object> existing = currentByKey.get(key);
            if (existing == null) {
                added.add(entry);
            } else if (canonicalizeNode(objectMapper.valueToTree(existing))
                    .equals(canonicalizeNode(objectMapper.valueToTree(entry)))) {
                unchanged.add(entry);
            } else {
                modified.add(entry);
                beforeByKey.put(key, existing);
            }
        }
        return new CategoryDiff(category, added, modified, unchanged, beforeByKey);
    }

    private Map<String, Object> buildDryRunResult(JsonNode pack, DiffResult diff) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("schemaVersion", pack.hasNonNull("schemaVersion")
                ? pack.get("schemaVersion").asText() : SCHEMA_VERSION);
        result.put("packName", packNameOf(pack));
        result.put("checksum", pack.hasNonNull("checksum") ? pack.get("checksum").asText() : null);
        result.put("summary", diff.summary());
        result.put("added", diff.flatAdded());
        result.put("modified", diff.flatModified());
        result.put("unchanged", diff.flatUnchanged());
        Map<String, Object> categories = new LinkedHashMap<>();
        for (CategoryDiff categoryDiff : diff.categories()) {
            Map<String, Object> categoryResult = new LinkedHashMap<>();
            categoryResult.put("added", categoryDiff.added().stream().map(e -> flatEntry(categoryDiff.category(), e, "ADDED")).toList());
            categoryResult.put("modified", categoryDiff.modified().stream().map(e -> flatEntry(categoryDiff.category(), e, "MODIFIED")).toList());
            categoryResult.put("unchanged", categoryDiff.unchanged().stream().map(e -> flatEntry(categoryDiff.category(), e, "UNCHANGED")).toList());
            categories.put(categoryDiff.category(), categoryResult);
        }
        result.put("diff", categories);
        return result;
    }

    // ------------------------------------------------------------------ writes

    private void writeEntry(String category, Map<String, Object> entry, String operator) {
        switch (category) {
            case CATEGORY_DICTIONARY -> writeDictionary(entry, operator);
            case CATEGORY_MONITORING_RULE -> upsertRow("li_isup_indicator", List.of("IND_ID"),
                    normalizeRowKeys(entry), operator);
            case CATEGORY_REPORT_TEMPLATE -> upsertRow("tm_custom_template", List.of("ID"),
                    normalizeRowKeys(entry), operator);
            case CATEGORY_SEMANTIC_VIEW -> writeSemanticView(entry, operator);
            default -> throw new PlatformException(ErrorCode.INVALID_PARAMETER, "未知配置包分类: " + category);
        }
    }

    private void deleteEntry(String category, String key) {
        switch (category) {
            case CATEGORY_DICTIONARY -> {
                String[] parts = key.split(":", 2);
                deleteDictionary(parts[0], parts[1]);
            }
            case CATEGORY_MONITORING_RULE -> {
                if (tableExists("li_isup_indicator")) {
                    jdbc.update("DELETE FROM li_isup_indicator WHERE IND_ID = ?", key);
                }
            }
            case CATEGORY_REPORT_TEMPLATE -> {
                if (tableExists("tm_custom_template")) {
                    jdbc.update("DELETE FROM tm_custom_template WHERE ID = ?", key);
                }
            }
            case CATEGORY_SEMANTIC_VIEW -> deleteSemanticView(key);
            default -> throw new PlatformException(ErrorCode.INVALID_PARAMETER, "未知配置包分类: " + category);
        }
    }

    private void writeDictionary(Map<String, Object> entry, String operator) {
        String source = String.valueOf(entry.get("source"));
        String dictCode = String.valueOf(entry.get("dictCode"));
        deleteDictionary(source, dictCode);
        Object itemsObj = entry.get("items");
        if (!(itemsObj instanceof List<?> items)) {
            return;
        }
        if ("sys".equals(source) && tableExists("sys_datadict_list")) {
            for (Object element : items) {
                if (!(element instanceof Map<?, ?> item)) {
                    continue;
                }
                Map<String, Object> values = new LinkedHashMap<>();
                values.put("DICT_CODE", dictCode);
                values.put("ITEM_CODE", stringValue(item.get("code")));
                values.put("ITEM_VALUE", stringValue(item.get("label")));
                values.put("ORDER_NO", intValue(item.get("orderNo")) == null ? 0 : intValue(item.get("orderNo")));
                values.put("DEFAULT_VALUE", stringValue(item.get("defaultValue")));
                insertRow("sys_datadict_list", values, operator);
            }
        } else if ("upms".equals(source) && tableExists("tm_sttc_datadict")) {
            for (Object element : items) {
                if (!(element instanceof Map<?, ?> item)) {
                    continue;
                }
                Map<String, Object> values = new LinkedHashMap<>();
                values.put("CLSNO", dictCode);
                values.put("ITEMCODE", stringValue(item.get("code")));
                values.put("CNNAME", stringValue(item.get("label")));
                values.put("ORDERNO", intValue(item.get("orderNo")) == null ? 0 : intValue(item.get("orderNo")));
                values.put("DEFAULTVALUE", stringValue(item.get("defaultValue")));
                values.put("TM_FLAG", "E");
                values.put("EFFECTFLAG", "E");
                insertRow("tm_sttc_datadict", values, operator);
            }
        } else if ("jxu".equals(source) && tableExists("jxu_datadict_list")) {
            int index = 0;
            for (Object element : items) {
                if (!(element instanceof Map<?, ?> item)) {
                    continue;
                }
                Map<String, Object> values = new LinkedHashMap<>();
                values.put("DICT_ID", dictCode + "-" + index++ + "-" + UUID.randomUUID().toString().substring(0, 8));
                values.put("DICT_CODE", dictCode);
                values.put("ITEM_CODE", stringValue(item.get("code")));
                values.put("ITEM_VALUE", stringValue(item.get("label")));
                values.put("ORDER_NO", intValue(item.get("orderNo")) == null ? 0 : intValue(item.get("orderNo")));
                values.put("DEFAULT_VALUE", stringValue(item.get("defaultValue")));
                insertRow("jxu_datadict_list", values, operator);
            }
        }
    }

    private void deleteDictionary(String source, String dictCode) {
        if ("sys".equals(source) && tableExists("sys_datadict_list")) {
            jdbc.update("DELETE FROM sys_datadict_list WHERE DICT_CODE = ?", dictCode);
        } else if ("upms".equals(source) && tableExists("tm_sttc_datadict")) {
            jdbc.update("DELETE FROM tm_sttc_datadict WHERE CLSNO = ?", dictCode);
        } else if ("jxu".equals(source) && tableExists("jxu_datadict_list")) {
            jdbc.update("DELETE FROM jxu_datadict_list WHERE DICT_CODE = ?", dictCode);
        }
    }

    private void writeSemanticView(Map<String, Object> view, String operator) {
        String viewCode = stringValue(view.get("viewCode"));
        if (viewCode == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "语义视图缺少 viewCode");
        }
        if (tableExists("dm_semantic_view")) {
            Map<String, Object> values = new LinkedHashMap<>();
            values.put("view_code", viewCode);
            values.put("view_name", view.get("viewName"));
            values.put("description", view.get("description"));
            values.put("datasource", view.get("datasource"));
            values.put("table_name", view.get("tableName"));
            values.put("default_sort", view.get("defaultSort"));
            values.put("required_permission", view.get("requiredPermission"));
            values.put("export_enabled", boolValue(view.get("exportEnabled"), true) ? 1 : 0);
            values.put("status", view.get("status"));
            values.put("version_no", intValue(view.get("versionNo")) == null ? 1 : intValue(view.get("versionNo")));
            values.put("base_filter", view.get("baseFilter"));
            values.put("deleted", 0);
            upsertRow("dm_semantic_view", List.of("view_code"), values, operator);
        }
        if (tableExists("dm_semantic_field")) {
            jdbc.update("DELETE FROM dm_semantic_field WHERE view_code = ?", viewCode);
            Object fieldsObj = view.get("fields");
            if (fieldsObj instanceof List<?> fields) {
                for (Object element : fields) {
                    if (!(element instanceof Map<?, ?> field)) {
                        continue;
                    }
                    Map<String, Object> values = new LinkedHashMap<>();
                    values.put("view_code", viewCode);
                    values.put("field_code", stringValue(field.get("fieldCode")));
                    values.put("physical_column", stringValue(field.get("physicalColumn")));
                    values.put("display_name", stringValue(field.get("displayName")));
                    values.put("field_type", stringValue(field.get("fieldType")));
                    values.put("aggregate_expr", stringValue(field.get("aggregateExpr")));
                    values.put("dict_code", stringValue(field.get("dictCode")));
                    values.put("filterable", boolValue(field.get("filterable"), true) ? 1 : 0);
                    values.put("scale_no", intValue(field.get("scale")) == null ? 0 : intValue(field.get("scale")));
                    values.put("column_width", intValue(field.get("columnWidth")) == null ? 120 : intValue(field.get("columnWidth")));
                    values.put("sort_no", intValue(field.get("sortNo")) == null ? 0 : intValue(field.get("sortNo")));
                    insertRow("dm_semantic_field", values, operator);
                }
            }
        }
    }

    private void deleteSemanticView(String viewCode) {
        if (tableExists("dm_semantic_field")) {
            jdbc.update("DELETE FROM dm_semantic_field WHERE view_code = ?", viewCode);
        }
        if (tableExists("dm_semantic_view")) {
            jdbc.update("DELETE FROM dm_semantic_view WHERE view_code = ?", viewCode);
        }
    }

    private void upsertRow(String table, List<String> keyColumns, Map<String, Object> row,
                           String operator) {
        Map<String, ColumnMeta> columns = tableColumns(table);
        if (columns.isEmpty()) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR, "目标表不存在或无法读取列信息: " + table);
        }
        Map<String, Object> prepared = prepareRow(columns, keyColumns, row, operator);
        List<String> keys = new ArrayList<>();
        for (String keyColumn : keyColumns) {
            String actual = findColumn(columns, keyColumn);
            if (actual == null) {
                throw new PlatformException(ErrorCode.SYSTEM_ERROR, "目标表缺少主键列 " + keyColumn + ": " + table);
            }
            keys.add(actual);
        }
        StringBuilder where = new StringBuilder();
        List<Object> whereArgs = new ArrayList<>();
        for (String key : keys) {
            if (where.length() > 0) {
                where.append(" AND ");
            }
            where.append(key).append(" = ?");
            whereArgs.add(prepared.get(key));
        }
        Integer existing = jdbc.queryForObject(
                "SELECT COUNT(*) FROM " + table + " WHERE " + where, Integer.class, whereArgs.toArray());
        if (existing != null && existing > 0) {
            List<String> setColumns = new ArrayList<>();
            List<Object> args = new ArrayList<>();
            for (Map.Entry<String, Object> entry : prepared.entrySet()) {
                if (keys.contains(entry.getKey())) {
                    continue;
                }
                setColumns.add(entry.getKey() + " = ?");
                args.add(entry.getValue());
            }
            if (!setColumns.isEmpty()) {
                args.addAll(whereArgs);
                jdbc.update("UPDATE " + table + " SET " + String.join(", ", setColumns)
                        + " WHERE " + where, args.toArray());
            }
        } else {
            List<String> columnNames = new ArrayList<>(prepared.keySet());
            String placeholders = String.join(", ", java.util.Collections.nCopies(columnNames.size(), "?"));
            jdbc.update("INSERT INTO " + table + " (" + String.join(", ", columnNames)
                    + ") VALUES (" + placeholders + ")", prepared.values().toArray());
        }
    }

    private void insertRow(String table, Map<String, Object> row, String operator) {
        Map<String, ColumnMeta> columns = tableColumns(table);
        if (columns.isEmpty()) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR, "目标表不存在或无法读取列信息: " + table);
        }
        Map<String, Object> prepared = prepareRow(columns, List.of(), row, operator);
        if (prepared.isEmpty()) {
            return;
        }
        List<String> columnNames = new ArrayList<>(prepared.keySet());
        String placeholders = String.join(", ", java.util.Collections.nCopies(columnNames.size(), "?"));
        jdbc.update("INSERT INTO " + table + " (" + String.join(", ", columnNames)
                + ") VALUES (" + placeholders + ")", prepared.values().toArray());
    }

    private Map<String, Object> prepareRow(Map<String, ColumnMeta> columns, List<String> keyColumns,
                                           Map<String, Object> row, String operator) {
        Map<String, Object> prepared = new LinkedHashMap<>();
        Set<String> lowerKeys = new LinkedHashSet<>();
        for (String keyColumn : keyColumns) {
            lowerKeys.add(keyColumn.toLowerCase(Locale.ROOT));
        }
        for (Map.Entry<String, Object> entry : row.entrySet()) {
            String actual = findColumn(columns, entry.getKey());
            if (actual == null) {
                continue;
            }
            ColumnMeta meta = columns.get(actual);
            if (meta.autoIncrement() && entry.getValue() == null) {
                continue;
            }
            lowerKeys.add(entry.getKey().toLowerCase(Locale.ROOT));
            prepared.put(actual, convertForColumn(entry.getValue(), meta));
        }
        LocalDateTime now = LocalDateTime.now();
        for (ColumnMeta meta : columns.values()) {
            if (meta.autoIncrement() || prepared.containsKey(meta.name())) {
                continue;
            }
            String upper = meta.name().toUpperCase(Locale.ROOT);
            String lower = meta.name().toLowerCase(Locale.ROOT);
            if (lowerKeys.contains(lower)) {
                continue;
            }
            if (upper.equals("CREATED_BY") || upper.equals("UPDATED_BY") || upper.equals("CREATE_USER")
                    || upper.equals("UPDATE_USER") || upper.equals("TM_CREATER") || upper.equals("TM_UPDATER")
                    || upper.equals("CREATEUSER") || upper.equals("LSTMNTUSER")) {
                if (meta.nullable() || !prepared.containsKey(meta.name())) {
                    prepared.put(meta.name(), operator);
                }
            } else if (upper.equals("CREATED_AT") || upper.equals("UPDATED_AT") || upper.equals("CREATE_TIME")
                    || upper.equals("UPDATE_TIME") || upper.equals("TM_CREATETIME") || upper.equals("TM_UPDATETIME")
                    || upper.equals("CREATEDATE") || upper.equals("LSTMNTDATE")) {
                if (!prepared.containsKey(meta.name())) {
                    prepared.put(meta.name(), convertForColumn(now.format(DATE_TIME), meta));
                }
            }
        }
        return prepared;
    }

    private Object convertForColumn(Object value, ColumnMeta meta) {
        if (value == null) {
            return null;
        }
        if (value instanceof JsonNode node) {
            if (node.isNull()) {
                return null;
            }
            if (node.isNumber()) {
                value = node.decimalValue();
            } else if (node.isBoolean()) {
                value = node.asBoolean();
            } else {
                value = node.asText();
            }
        }
        if (value instanceof Boolean bool) {
            return meta.isBooleanLike() ? (bool ? 1 : 0) : bool;
        }
        if (value instanceof Number number) {
            if (meta.isBooleanLike()) {
                return number.intValue() != 0 ? 1 : 0;
            }
            if (meta.isDecimal()) {
                return new BigDecimal(number.toString());
            }
            if (meta.isInteger()) {
                return number.longValue();
            }
            return number;
        }
        String text = String.valueOf(value);
        if (meta.isString()) {
            return text;
        }
        if (meta.isBooleanLike()) {
            return ("true".equalsIgnoreCase(text) || "1".equals(text)) ? 1 : 0;
        }
        if (meta.isTemporal()) {
            return parseTemporal(text, meta);
        }
        if (meta.isInteger()) {
            try {
                return new BigDecimal(text).longValue();
            } catch (NumberFormatException ignored) {
                return text;
            }
        }
        if (meta.isDecimal()) {
            try {
                return new BigDecimal(text);
            } catch (NumberFormatException ignored) {
                return text;
            }
        }
        return value;
    }

    private Object parseTemporal(String text, ColumnMeta meta) {
        String trimmed = text.trim();
        try {
            if (trimmed.length() == 10) {
                return java.sql.Date.valueOf(LocalDate.parse(trimmed));
            }
            if (trimmed.contains("T")) {
                return Timestamp.valueOf(LocalDateTime.parse(trimmed));
            }
            return Timestamp.valueOf(trimmed);
        } catch (RuntimeException ex) {
            return trimmed;
        }
    }

    private Map<String, ColumnMeta> tableColumns(String table) {
        Map<String, ColumnMeta> result = jdbc.execute((ConnectionCallback<Map<String, ColumnMeta>>) conn -> {
            Map<String, ColumnMeta> columns = new LinkedHashMap<>();
            if (conn == null) {
                return columns;
            }
            String actualTable = table;
            try (ResultSet tables = conn.getMetaData().getTables(
                    conn.getCatalog(), null, "%", new String[]{"TABLE"})) {
                while (tables.next()) {
                    String candidate = tables.getString("TABLE_NAME");
                    if (candidate != null && candidate.equalsIgnoreCase(table)) {
                        actualTable = candidate;
                        break;
                    }
                }
            }
            try (ResultSet rs = conn.getMetaData().getColumns(
                    conn.getCatalog(), null, actualTable, null)) {
                while (rs.next()) {
                    String name = rs.getString("COLUMN_NAME");
                    String typeName = rs.getString("TYPE_NAME");
                    int dataType = rs.getInt("DATA_TYPE");
                    boolean nullable = rs.getInt("NULLABLE") == java.sql.DatabaseMetaData.columnNullable;
                    String autoInc = null;
                    try {
                        autoInc = rs.getString("IS_AUTOINCREMENT");
                    } catch (RuntimeException ignored) {
                        autoInc = null;
                    }
                    boolean autoIncrement = "YES".equalsIgnoreCase(autoInc);
                    String upperType = typeName == null ? "" : typeName.toUpperCase(Locale.ROOT);
                    boolean booleanLike = dataType == Types.BOOLEAN || dataType == Types.BIT
                            || (upperType.startsWith("TINYINT") && upperType.contains("(1)"));
                    boolean decimal = dataType == Types.DECIMAL || dataType == Types.NUMERIC
                            || upperType.startsWith("DECIMAL") || upperType.startsWith("NUMERIC");
                    boolean integer = dataType == Types.INTEGER || dataType == Types.BIGINT
                            || dataType == Types.SMALLINT || dataType == Types.TINYINT;
                    boolean temporal = dataType == Types.TIMESTAMP || dataType == Types.DATE
                            || dataType == Types.TIME || dataType == Types.TIMESTAMP_WITH_TIMEZONE;
                    boolean string = dataType == Types.VARCHAR || dataType == Types.CHAR
                            || dataType == Types.LONGVARCHAR || dataType == Types.CLOB
                            || dataType == Types.NVARCHAR || dataType == Types.NCHAR;
                    columns.put(name, new ColumnMeta(name, upperType, dataType, nullable,
                            autoIncrement, booleanLike, decimal, integer, temporal, string));
                }
            }
            return columns;
        });
        return result == null ? Map.of() : result;
    }

    private static String findColumn(Map<String, ColumnMeta> columns, String name) {
        if (name == null) {
            return null;
        }
        for (String candidate : columns.keySet()) {
            if (candidate.equalsIgnoreCase(name)) {
                return candidate;
            }
        }
        return null;
    }

    private boolean tableExists(String table) {
        try {
            jdbc.query("SELECT 1 FROM " + table + " WHERE 1 = 0", rs -> null);
            return true;
        } catch (RuntimeException ex) {
            return false;
        }
    }

    // ------------------------------------------------------------------ helpers

    private Map<String, Object> snapshotEntry(String category, String key, Map<String, Object> before) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("category", category);
        entry.put("key", key);
        entry.put("before", before);
        return entry;
    }

    private Map<String, Object> flatEntry(String category, Map<String, Object> entry, String status) {
        Map<String, Object> flat = new LinkedHashMap<>();
        flat.put("category", category);
        flat.put("key", entryKey(category, entry));
        flat.put("status", status);
        flat.put("value", entry);
        return flat;
    }

    private static String entryKey(String category, Map<String, Object> entry) {
        return switch (category) {
            case CATEGORY_DICTIONARY -> String.valueOf(entry.get("key"));
            case CATEGORY_MONITORING_RULE -> stringValue(entry.get("IND_ID"));
            case CATEGORY_REPORT_TEMPLATE -> stringValue(entry.get("ID"));
            case CATEGORY_SEMANTIC_VIEW -> stringValue(entry.get("viewCode"));
            default -> "";
        };
    }

    private String packNameOf(JsonNode pack) {
        if (pack.hasNonNull("packName")) {
            return pack.get("packName").asText();
        }
        if (pack.hasNonNull("name")) {
            return pack.get("name").asText();
        }
        return "standard-config-pack";
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR, "配置包序列化失败: " + ex.getMessage(), ex);
        }
    }

    private JsonNode readTree(String json) {
        try {
            return objectMapper.readTree(json);
        } catch (Exception ex) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "JSON 解析失败: " + ex.getMessage(), ex);
        }
    }

    private String canonicalizeJsonString(String json) {
        return canonicalizeNode(readTree(json));
    }

    private String canonicalizeNode(JsonNode node) {
        try {
            Object raw = objectMapper.convertValue(node, Object.class);
            return canonicalMapper.writeValueAsString(raw);
        } catch (Exception ex) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "配置包规范化失败: " + ex.getMessage(), ex);
        }
    }

    private static String sha256(String content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(content.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte value : hash) {
                hex.append(String.format("%02x", value));
            }
            return hex.toString();
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private static Map<String, Object> toMap(JsonNode node) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (node == null || !node.isObject()) {
            return result;
        }
        node.fields().forEachRemaining(entry -> result.put(entry.getKey(), convertNode(entry.getValue())));
        return result;
    }

    private static Object convertNode(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        if (node.isObject()) {
            return toMap(node);
        }
        if (node.isArray()) {
            List<Object> list = new ArrayList<>();
            for (JsonNode element : node) {
                list.add(convertNode(element));
            }
            return list;
        }
        if (node.isBoolean()) {
            return node.asBoolean();
        }
        if (node.isIntegralNumber()) {
            return node.asLong();
        }
        if (node.isFloatingPointNumber()) {
            return node.decimalValue();
        }
        return node.asText();
    }

    private static Object jsonFriendly(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof java.sql.Clob clob) {
            try {
                long length = clob.length();
                return clob.getSubString(1, (int) Math.min(length, Integer.MAX_VALUE));
            } catch (java.sql.SQLException ex) {
                throw new PlatformException(ErrorCode.SYSTEM_ERROR, "读取大文本字段失败: " + ex.getMessage(), ex);
            }
        }
        if (value instanceof java.sql.Blob blob) {
            try {
                return java.util.Base64.getEncoder().encodeToString(
                        blob.getBytes(1, (int) Math.min(blob.length(), Integer.MAX_VALUE)));
            } catch (java.sql.SQLException ex) {
                throw new PlatformException(ErrorCode.SYSTEM_ERROR, "读取二进制字段失败: " + ex.getMessage(), ex);
            }
        }
        if (value instanceof Timestamp timestamp) {
            return timestamp.toLocalDateTime().format(DATE_TIME);
        }
        if (value instanceof java.sql.Date date) {
            return date.toLocalDate().toString();
        }
        if (value instanceof java.sql.Time time) {
            return time.toString();
        }
        if (value instanceof LocalDateTime dateTime) {
            return dateTime.format(DATE_TIME);
        }
        if (value instanceof LocalDate date) {
            return date.toString();
        }
        if (value instanceof byte[] bytes) {
            return java.util.Base64.getEncoder().encodeToString(bytes);
        }
        if (value instanceof Number || value instanceof Boolean || value instanceof String) {
            return value;
        }
        return String.valueOf(value);
    }

    private static String stringValue(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof JsonNode node) {
            if (node.isNull()) {
                return null;
            }
            String text = node.asText();
            return text == null || text.isBlank() ? null : text.trim();
        }
        String text = String.valueOf(value);
        return text.isBlank() ? null : text.trim();
    }

    private static Integer intValue(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        try {
            String text = String.valueOf(value).trim();
            if (text.isEmpty()) {
                return null;
            }
            return new BigDecimal(text).intValue();
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private static boolean boolValue(Object value, boolean defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value instanceof Number number) {
            return number.intValue() != 0;
        }
        String text = String.valueOf(value).trim();
        if (text.isEmpty()) {
            return defaultValue;
        }
        return "true".equalsIgnoreCase(text) || "1".equals(text) || "Y".equalsIgnoreCase(text)
                || "yes".equalsIgnoreCase(text);
    }

    private static String defaultString(String value, String defaultValue) {
        return value == null || value.isBlank() ? defaultValue : value;
    }

    private static String normalizeOperator(String operator) {
        return operator == null || operator.isBlank() ? "system" : operator.trim();
    }

    // ------------------------------------------------------------------ records

    private record PackState(List<Map<String, Object>> dictionaries,
                             List<Map<String, Object>> monitoringRules,
                             List<Map<String, Object>> reportTemplates,
                             List<Map<String, Object>> semanticViews) {
    }

    private record CategoryDiff(String category,
                                List<Map<String, Object>> added,
                                List<Map<String, Object>> modified,
                                List<Map<String, Object>> unchanged,
                                Map<String, Map<String, Object>> beforeByKey) {
    }

    private record DiffResult(List<CategoryDiff> categories) {

        private Map<String, Object> summary() {
            int added = 0;
            int modified = 0;
            int unchanged = 0;
            for (CategoryDiff category : categories) {
                added += category.added().size();
                modified += category.modified().size();
                unchanged += category.unchanged().size();
            }
            Map<String, Object> summary = new LinkedHashMap<>();
            summary.put("added", added);
            summary.put("modified", modified);
            summary.put("unchanged", unchanged);
            summary.put("total", added + modified + unchanged);
            return summary;
        }

        private List<Map<String, Object>> flatAdded() {
            List<Map<String, Object>> result = new ArrayList<>();
            for (CategoryDiff category : categories) {
                for (Map<String, Object> entry : category.added()) {
                    result.add(flatItem(category.category(), entry, "ADDED"));
                }
            }
            return result;
        }

        private List<Map<String, Object>> flatModified() {
            List<Map<String, Object>> result = new ArrayList<>();
            for (CategoryDiff category : categories) {
                for (Map<String, Object> entry : category.modified()) {
                    result.add(flatItem(category.category(), entry, "MODIFIED"));
                }
            }
            return result;
        }

        private List<Map<String, Object>> flatUnchanged() {
            List<Map<String, Object>> result = new ArrayList<>();
            for (CategoryDiff category : categories) {
                for (Map<String, Object> entry : category.unchanged()) {
                    result.add(flatItem(category.category(), entry, "UNCHANGED"));
                }
            }
            return result;
        }

        private static Map<String, Object> flatItem(String category, Map<String, Object> entry, String status) {
            Map<String, Object> flat = new LinkedHashMap<>();
            flat.put("category", category);
            flat.put("key", entryKey(category, entry));
            flat.put("status", status);
            return flat;
        }
    }

    @FunctionalInterface
    private interface KeyExtractor {
        String key(Map<String, Object> entry);
    }

    private record ColumnMeta(String name, String typeName, int dataType, boolean nullable,
                              boolean autoIncrement, boolean booleanLike, boolean decimal,
                              boolean integer, boolean temporal, boolean string) {
        boolean isBooleanLike() {
            return booleanLike;
        }

        boolean isDecimal() {
            return decimal;
        }

        boolean isInteger() {
            return integer;
        }

        boolean isTemporal() {
            return temporal;
        }

        boolean isString() {
            return string;
        }
    }
}
