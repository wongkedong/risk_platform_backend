package com.jxrisk.app.datamid.semantic;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxdatamid.spi.model.AsyncReceipt;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.app.platform.auth.CurrentUserContext;
import com.jxrisk.app.platform.config.PlatformDataSource;
import com.jxrisk.app.platform.dict.UnifiedDictRepository;
import com.jxrisk.app.platform.dict.UnifiedDictService;
import com.jxrisk.app.platform.export.StreamExportWriter;
import com.jxrisk.app.platform.resilience.BulkheadExecutor;
import com.jxrisk.ext.api.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Declarative semantic view query/export service. Metadata lives in MySQL; queries are
 * compiled by {@link SemanticSqlCompiler} into parameterized read-only SQL and executed
 * inside the {@code query-fast} bulkhead after permission verification.
 */
@Service
public class SemanticQueryService {

    private static final Logger log = LoggerFactory.getLogger(SemanticQueryService.class);
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final String EXPORT_FUNCTION_CODE = "SEMANTIC_VIEW_EXPORT";
    private static final int EXPORT_MAX_ROWS = 100_000;
    private static final List<String> DICT_SOURCES = List.of("sys", "upms", "jxu");

    private final SemanticViewRepository repository;
    private final SemanticSqlCompiler compiler;
    private final UnifiedDictService dictService;
    private final BulkheadExecutor bulkheadExecutor;
    private final JdbcTemplate mysqlJdbc;
    private final JdbcTemplate clickHouseJdbc;
    private final ObjectMapper objectMapper;

    public SemanticQueryService(SemanticViewRepository repository,
                                SemanticSqlCompiler compiler,
                                UnifiedDictService dictService,
                                BulkheadExecutor bulkheadExecutor,
                                PlatformDataSource platformDataSource,
                                @Qualifier("clickHouseJdbcTemplate") JdbcTemplate clickHouseJdbc,
                                ObjectMapper objectMapper) {
        this.repository = repository;
        this.compiler = compiler;
        this.dictService = dictService;
        this.bulkheadExecutor = bulkheadExecutor;
        this.mysqlJdbc = platformDataSource.jdbcTemplate();
        this.clickHouseJdbc = clickHouseJdbc;
        this.objectMapper = objectMapper;
    }

    // ------------------------------------------------------------------ metadata

    public List<SemanticViewDefinition> listViews() {
        return repository.listViews();
    }

    public SemanticViewDefinition getView(String viewCode) {
        return repository.findView(viewCode)
                .orElseThrow(() -> new PlatformException(ErrorCode.MODEL_NOT_FOUND,
                        "语义视图不存在: " + viewCode));
    }

    public SemanticViewDefinition createView(SemanticViewDefinition request, String operator) {
        return repository.create(request, operator);
    }

    public SemanticViewDefinition updateView(String viewCode, SemanticViewDefinition request, String operator) {
        return repository.update(viewCode, request, operator);
    }

    public boolean deleteView(String viewCode, String operator) {
        return repository.delete(viewCode, operator);
    }

    // ------------------------------------------------------------------ query

    public SemanticQueryResult query(String viewCode, Map<String, Object> body) {
        SemanticViewDefinition definition = getView(viewCode);
        requirePermission(definition);
        SemanticSqlCompiler.QuerySpec spec = parseSpec(body, false);
        return bulkheadExecutor.execute(BulkheadExecutor.Workload.QUERY_FAST,
                () -> executeQuery(definition, spec));
    }

    private SemanticQueryResult executeQuery(SemanticViewDefinition definition,
                                             SemanticSqlCompiler.QuerySpec spec) {
        SemanticView view = toView(definition);
        SemanticSqlCompiler.CompiledQuery compiled = compiler.compile(view, definition.fields(), spec);
        JdbcTemplate jdbc = view.isClickHouse() ? clickHouseJdbc : mysqlJdbc;
        Long total = jdbc.queryForObject(compiled.countSql(), Long.class, compiled.countParams().toArray());
        long safeTotal = total == null ? 0L : total;
        List<SemanticField> fields = compiled.selectedFields();
        List<Object[]> rawRows = jdbc.query(compiled.dataSql(),
                (rs, rowNum) -> {
                    Object[] row = new Object[fields.size()];
                    for (int i = 0; i < fields.size(); i++) {
                        row[i] = rs.getObject(i + 1);
                    }
                    return row;
                }, compiled.dataParams().toArray());
        Map<String, Map<String, String>> dictMaps = loadDictMaps(fields);
        List<Map<String, Object>> items = new ArrayList<>(rawRows.size());
        for (Object[] rawRow : rawRows) {
            items.add(formatRow(fields, dictMaps, rawRow));
        }
        List<ColumnMeta> columns = new ArrayList<>(fields.size());
        for (SemanticField field : fields) {
            columns.add(new ColumnMeta(
                    field.fieldCode(),
                    field.fieldCode(),
                    field.effectiveLabel(),
                    field.normalizedFieldType(),
                    field.dictCode(),
                    field.effectiveScale(),
                    field.effectiveWidth(),
                    field.isFilterable()));
        }
        boolean hasMore = compiled.offset() + items.size() < safeTotal;
        return new SemanticQueryResult(List.copyOf(items), safeTotal, compiled.pageNo(),
                compiled.pageSize(), hasMore, List.copyOf(columns));
    }

    // ------------------------------------------------------------------ export

    public AsyncReceipt exportView(String viewCode, Map<String, Object> body, String operator) {
        SemanticViewDefinition definition = getView(viewCode);
        requirePermission(definition);
        if (!definition.exportEnabled()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                    "语义视图未开启导出: " + viewCode);
        }
        Map<String, Object> input = body == null ? Map.of() : body;
        String rawFileType = text(input.get("fileType"));
        boolean xlsx = rawFileType != null
                && ("XLSX".equalsIgnoreCase(rawFileType) || "XLS".equalsIgnoreCase(rawFileType));
        String fileType = xlsx ? "XLSX" : "CSV";
        String extension = xlsx ? "xlsx" : "csv";
        String exportName = text(input.get("exportName"));
        if (exportName == null || exportName.isBlank()) {
            exportName = definition.viewName() == null || definition.viewName().isBlank()
                    ? definition.viewCode() : definition.viewName();
        }

        SemanticSqlCompiler.QuerySpec spec = parseSpec(input, true);
        if (spec.pageSize() == null || spec.pageSize() <= 0) {
            spec = new SemanticSqlCompiler.QuerySpec(spec.filters(), spec.sorts(),
                    SemanticSqlCompiler.DEFAULT_PAGE_NO, EXPORT_MAX_ROWS,
                    spec.selectedFields(), true);
        }
        SemanticSqlCompiler.QuerySpec exportSpec = spec;
        ExportPayload payload = bulkheadExecutor.execute(BulkheadExecutor.Workload.EXPORT_STREAM,
                () -> buildExportPayload(toView(definition), definition, exportSpec));

        String taskId = "semx-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        String instanceId = "inst-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        String user = operator == null || operator.isBlank() ? "system" : operator.trim();
        Path file;
        try {
            Path dir = Path.of("target", "semantic-exports");
            Files.createDirectories(dir);
            file = dir.resolve(taskId + "." + extension);
            try (OutputStream out = Files.newOutputStream(file)) {
                if (xlsx) {
                    StreamExportWriter.writeXlsx(out, definition.viewName(), payload.headers(), payload.rows());
                } else {
                    StreamExportWriter.writeCsv(out, payload.headers(), payload.rows(), true);
                }
            }
        } catch (IOException ex) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR,
                    "语义视图导出写入失败: " + ex.getMessage(), ex);
        }
        String resultFile = file.toAbsolutePath().toString();
        String storedFileName = sanitizeFileName(exportName) + "." + extension;
        registerExportTask(taskId, user, exportName, fileType, storedFileName, resultFile,
                payload.rows().size(), viewCode, input);
        return AsyncReceipt.queued(taskId, instanceId, "SEMANTIC_EXPORT", Instant.now());
    }

    private ExportPayload buildExportPayload(SemanticView view,
                                             SemanticViewDefinition definition,
                                             SemanticSqlCompiler.QuerySpec spec) {
        SemanticSqlCompiler.CompiledQuery compiled = compiler.compile(view, definition.fields(), spec);
        JdbcTemplate jdbc = view.isClickHouse() ? clickHouseJdbc : mysqlJdbc;
        List<SemanticField> fields = compiled.selectedFields();
        List<Object[]> rawRows = jdbc.query(compiled.dataSql(),
                (rs, rowNum) -> {
                    Object[] row = new Object[fields.size()];
                    for (int i = 0; i < fields.size(); i++) {
                        row[i] = rs.getObject(i + 1);
                    }
                    return row;
                }, compiled.dataParams().toArray());
        Map<String, Map<String, String>> dictMaps = loadDictMaps(fields);
        List<String> headers = new ArrayList<>(fields.size());
        for (SemanticField field : fields) {
            headers.add(field.effectiveLabel());
        }
        List<List<?>> rows = new ArrayList<>(rawRows.size());
        for (Object[] rawRow : rawRows) {
            Map<String, Object> formatted = formatRow(fields, dictMaps, rawRow);
            List<Object> row = new ArrayList<>(fields.size());
            for (SemanticField field : fields) {
                Object value = formatted.get(field.fieldCode());
                Object label = formatted.get(field.fieldCode() + "Label");
                if (field.dictCode() != null && !field.dictCode().isBlank() && label != null) {
                    row.add(label);
                } else {
                    row.add(value);
                }
            }
            rows.add(row);
        }
        return new ExportPayload(headers, List.copyOf(rows));
    }

    private void registerExportTask(String taskId,
                                    String operator,
                                    String exportName,
                                    String fileType,
                                    String fileName,
                                    String resultFile,
                                    long totalRows,
                                    String viewCode,
                                    Map<String, Object> params) {
        Timestamp now = Timestamp.valueOf(LocalDateTime.now());
        String paramsJson = writeJson(Map.of("viewCode", viewCode, "params", params));
        try {
            mysqlJdbc.update("INSERT INTO export_task "
                            + "(TASK_ID, FUNCTION_NAME, FUNCTION_CODE, USER_ID, USER_NAME, FILE_TYPE, "
                            + "BUSINESS_PARAMS, VIEW_PARAMS, PARAM_MD5, STATUS, RETRY_COUNT, "
                            + "REUSLT_FILE, FILE_NAME, TOTAL_ROWS, CREATED_TIME, UPDATE_TIME, "
                            + "LOCK_VERSION, DEL_FLAG) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    taskId, exportName, EXPORT_FUNCTION_CODE, operator, operator, fileType,
                    paramsJson, paramsJson, "0", "QUEUED", 0,
                    resultFile, fileName, totalRows, now, now, 0, 0);
        } catch (RuntimeException ignored) {
            // export_task is optional outside the full download-center schema.
        }
        try {
            mysqlJdbc.update("INSERT INTO user_download_task "
                            + "(REQUEST_ID, USER_ID, FILE_NAME, FILE_DATA_SIZE, TOTAL_DATA_SIZE, "
                            + "CURRENT_PROGRESS, STATUS, CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    taskId, operator, fileName, 0, totalRows, BigDecimal.ZERO, "queued",
                    operator, now, operator, now);
        } catch (RuntimeException ignored) {
            // user_download_task is optional outside the full download-center schema.
        }
    }

    // ------------------------------------------------------------------ permissions & parsing

    private void requirePermission(SemanticViewDefinition definition) {
        String required = definition.requiredPermission();
        if (required == null || required.isBlank()) {
            return;
        }
        CurrentUserContext.CurrentUser user = CurrentUserContext.require();
        if (user.isAdmin() || user.permissions().contains(required.trim())) {
            return;
        }
        throw new PlatformException(ErrorCode.FORBIDDEN, "无权限访问该语义视图: " + required);
    }

    private SemanticSqlCompiler.QuerySpec parseSpec(Map<String, Object> body, boolean forExport) {
        if (body == null || body.isEmpty()) {
            return new SemanticSqlCompiler.QuerySpec(List.of(), List.of(),
                    SemanticSqlCompiler.DEFAULT_PAGE_NO,
                    forExport ? EXPORT_MAX_ROWS : SemanticSqlCompiler.DEFAULT_PAGE_SIZE,
                    List.of(), forExport);
        }
        List<SemanticSqlCompiler.FilterCondition> filters = parseFilters(body.get("filters"));
        List<SemanticSqlCompiler.SortCondition> sorts = parseSorts(body.get("sorts"));
        List<String> selectedFields = parseSelectedFields(body);
        Integer pageNo = forExport ? Integer.valueOf(1) : parseInteger(firstValue(body, "pageNo", "page"), null);
        Integer pageSize = forExport ? Integer.valueOf(EXPORT_MAX_ROWS)
                : parseInteger(firstValue(body, "pageSize", "size"), null);
        return new SemanticSqlCompiler.QuerySpec(filters, sorts, pageNo, pageSize, selectedFields, forExport);
    }

    private List<SemanticSqlCompiler.FilterCondition> parseFilters(Object rawFilters) {
        List<SemanticSqlCompiler.FilterCondition> filters = new ArrayList<>();
        if (rawFilters == null) {
            return filters;
        }
        if (rawFilters instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                String field = entry.getKey() == null ? null : String.valueOf(entry.getKey());
                Object value = entry.getValue();
                if (value instanceof Map<?, ?> nested) {
                    String operator = text(firstValue(nested, "operator", "op", "condition"));
                    Object operatorValue = nested.containsKey("value") ? nested.get("value")
                            : nested.get("values");
                    filters.add(new SemanticSqlCompiler.FilterCondition(field,
                            operator == null ? "=" : operator, operatorValue));
                } else {
                    filters.add(new SemanticSqlCompiler.FilterCondition(field, "=", value));
                }
            }
            return filters;
        }
        if (rawFilters instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> map) {
                    String field = text(firstValue(map, "field", "column", "fieldCode", "name", "key"));
                    String operator = text(firstValue(map, "operator", "op", "condition", "type"));
                    Object value = map.containsKey("value") ? map.get("value") : map.get("values");
                    filters.add(new SemanticSqlCompiler.FilterCondition(field,
                            operator == null ? "=" : operator, value));
                } else if (item instanceof String text && !text.isBlank()) {
                    throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                            "筛选条件格式非法: " + text);
                }
            }
            return filters;
        }
        throw new PlatformException(ErrorCode.INVALID_PARAMETER, "filters 参数格式非法");
    }

    private List<SemanticSqlCompiler.SortCondition> parseSorts(Object rawSorts) {
        List<SemanticSqlCompiler.SortCondition> sorts = new ArrayList<>();
        if (rawSorts == null) {
            return sorts;
        }
        if (rawSorts instanceof Map<?, ?> map) {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                String field = entry.getKey() == null ? null : String.valueOf(entry.getKey());
                String direction = entry.getValue() == null ? "ASC" : String.valueOf(entry.getValue());
                sorts.add(new SemanticSqlCompiler.SortCondition(field, direction));
            }
            return sorts;
        }
        if (rawSorts instanceof String text) {
            parseSortString(text, sorts);
            return sorts;
        }
        if (rawSorts instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> map) {
                    String field = text(firstValue(map, "field", "column", "fieldCode", "name", "key"));
                    Object desc = map.get("desc");
                    String direction = text(firstValue(map, "direction", "order", "dir"));
                    if (direction == null && desc != null) {
                        direction = Boolean.parseBoolean(String.valueOf(desc)) ? "DESC" : "ASC";
                    }
                    sorts.add(new SemanticSqlCompiler.SortCondition(field,
                            direction == null ? "ASC" : direction));
                } else if (item instanceof String text) {
                    parseSortString(text, sorts);
                }
            }
            return sorts;
        }
        throw new PlatformException(ErrorCode.INVALID_PARAMETER, "sorts 参数格式非法");
    }

    private static void parseSortString(String text, List<SemanticSqlCompiler.SortCondition> sorts) {
        if (text == null || text.isBlank()) {
            return;
        }
        for (String part : text.split(",")) {
            String token = part.trim();
            if (token.isEmpty()) {
                continue;
            }
            String[] pieces = token.split("\\s+");
            String field = pieces[0];
            String direction = pieces.length > 1 ? pieces[1] : "ASC";
            sorts.add(new SemanticSqlCompiler.SortCondition(field, direction));
        }
    }

    private List<String> parseSelectedFields(Map<String, Object> body) {
        Object raw = body.containsKey("selectedFields") ? body.get("selectedFields")
                : body.containsKey("columns") ? body.get("columns") : null;
        if (raw == null) {
            return List.of();
        }
        if (raw instanceof Collection<?> collection) {
            List<String> result = new ArrayList<>();
            for (Object item : collection) {
                if (item instanceof String text && !text.isBlank()) {
                    result.add(text.trim());
                } else if (item instanceof Map<?, ?> map) {
                    String field = text(firstValue(map, "field", "fieldCode", "column", "name"));
                    if (field != null) {
                        result.add(field);
                    }
                }
            }
            return List.copyOf(result);
        }
        if (raw instanceof String text && !text.isBlank()) {
            List<String> result = new ArrayList<>();
            for (String part : text.split(",")) {
                if (!part.isBlank()) {
                    result.add(part.trim());
                }
            }
            return List.copyOf(result);
        }
        return List.of();
    }

    private static Object firstValue(Map<?, ?> map, String... keys) {
        for (String key : keys) {
            if (map.containsKey(key) && map.get(key) != null) {
                return map.get(key);
            }
        }
        return null;
    }

    private static Integer parseInteger(Object value, Integer defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (NumberFormatException ex) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "分页参数非法: " + value);
        }
    }

    private static String text(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : text;
    }

    // ------------------------------------------------------------------ formatting & dictionary

    private Map<String, Map<String, String>> loadDictMaps(List<SemanticField> fields) {
        Map<String, Map<String, String>> result = new LinkedHashMap<>();
        for (SemanticField field : fields) {
            if (field.dictCode() == null || field.dictCode().isBlank()) {
                continue;
            }
            result.put(field.fieldCode(), resolveDict(field.dictCode()));
        }
        return result;
    }

    private Map<String, String> resolveDict(String dictCode) {
        String raw = dictCode.trim();
        Map<String, String> labels = new LinkedHashMap<>();
        if (raw.contains(":")) {
            String[] parts = raw.split(":", 2);
            loadDictInto(parts[0], parts[1], labels);
            return labels;
        }
        for (String source : DICT_SOURCES) {
            if (loadDictInto(source, raw, labels)) {
                break;
            }
        }
        return labels;
    }

    private boolean loadDictInto(String source, String code, Map<String, String> labels) {
        try {
            List<UnifiedDictRepository.DictItem> items = dictService.getDict(source, code);
            if (items == null || items.isEmpty()) {
                return false;
            }
            for (UnifiedDictRepository.DictItem item : items) {
                if (item != null && item.code() != null) {
                    labels.put(item.code(), item.label() == null ? item.code() : item.label());
                }
            }
            return !labels.isEmpty();
        } catch (RuntimeException ex) {
            log.debug("Semantic dict lookup failed for {}:{}: {}", source, code, ex.getMessage());
            return false;
        }
    }

    private Map<String, Object> formatRow(List<SemanticField> fields,
                                          Map<String, Map<String, String>> dictMaps,
                                          Object[] rawRow) {
        Map<String, Object> row = new LinkedHashMap<>();
        for (int i = 0; i < fields.size(); i++) {
            SemanticField field = fields.get(i);
            Object raw = i < rawRow.length ? rawRow[i] : null;
            row.put(field.fieldCode(), formatValue(field, raw));
            Map<String, String> dict = dictMaps.get(field.fieldCode());
            if (dict != null) {
                String key = raw == null ? null : String.valueOf(raw);
                row.put(field.fieldCode() + "Label",
                        key == null ? null : dict.getOrDefault(key, key));
            }
        }
        return row;
    }

    private Object formatValue(SemanticField field, Object raw) {
        if (raw == null) {
            return null;
        }
        return switch (field.normalizedFieldType()) {
            case SemanticField.TYPE_DECIMAL -> formatDecimal(raw, field.effectiveScale());
            case SemanticField.TYPE_DATE -> formatDate(raw);
            case SemanticField.TYPE_ENUM, SemanticField.TYPE_STRING -> String.valueOf(raw);
            default -> raw;
        };
    }

    private static BigDecimal formatDecimal(Object raw, int scale) {
        BigDecimal value;
        if (raw instanceof BigDecimal decimal) {
            value = decimal;
        } else if (raw instanceof Number number) {
            value = new BigDecimal(number.toString());
        } else {
            value = new BigDecimal(String.valueOf(raw).trim());
        }
        return value.setScale(scale, RoundingMode.HALF_UP);
    }

    private static String formatDate(Object raw) {
        if (raw instanceof Timestamp timestamp) {
            return timestamp.toLocalDateTime().toLocalDate().format(DATE_FORMAT);
        }
        if (raw instanceof LocalDateTime dateTime) {
            return dateTime.toLocalDate().format(DATE_FORMAT);
        }
        if (raw instanceof LocalDate date) {
            return date.format(DATE_FORMAT);
        }
        if (raw instanceof Date date) {
            return date.toLocalDate().format(DATE_FORMAT);
        }
        String text = String.valueOf(raw).trim();
        return text.length() > 10 ? text.substring(0, 10) : text;
    }

    private SemanticView toView(SemanticViewDefinition definition) {
        return new SemanticView(
                definition.viewCode(),
                definition.viewName(),
                definition.description(),
                definition.datasource(),
                definition.tableName(),
                definition.defaultSort(),
                definition.requiredPermission(),
                definition.exportEnabled(),
                definition.status(),
                definition.versionNo(),
                definition.baseFilter());
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            return "{}";
        }
    }

    private static String sanitizeFileName(String name) {
        String sanitized = name == null ? "export" : name.trim();
        sanitized = sanitized.replaceAll("[\\\\/:*?\"<>|\\r\\n]+", "_");
        return sanitized.isBlank() ? "export" : sanitized;
    }

    private record ExportPayload(List<String> headers, List<List<?>> rows) {
    }

    public record ColumnMeta(
            String name,
            String field,
            String label,
            String type,
            String dictCode,
            int scale,
            int width,
            boolean filterable) {
    }

    public record SemanticQueryResult(
            List<Map<String, Object>> items,
            long total,
            int pageNo,
            int pageSize,
            boolean hasMore,
            List<ColumnMeta> columns) {
    }
}
