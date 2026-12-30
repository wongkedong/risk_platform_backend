package com.jxrisk.app.datamid.semantic;

import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.app.platform.config.PlatformDataSource;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Repository for {@code dm_semantic_view} and {@code dm_semantic_field}. All metadata
 * mutations happen in MySQL through precompiled statements; no user-provided identifier
 * is interpolated into SQL here.
 */
@Repository
public class SemanticViewRepository {

    private static final Pattern VIEW_CODE = Pattern.compile("^[A-Za-z_][A-Za-z0-9_]{1,63}$");
    private static final Pattern IDENTIFIER = Pattern.compile("^[A-Za-z_][A-Za-z0-9_]*$");
    private static final Pattern TABLE_NAME = Pattern.compile("^[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)?$");
    private static final List<String> ALLOWED_DATA_SOURCES = List.of("mysql", "clickhouse");
    private static final List<String> ALLOWED_FIELD_TYPES = List.of("STRING", "DECIMAL", "DATE", "ENUM");

    private final JdbcTemplate jdbc;

    public SemanticViewRepository(PlatformDataSource platformDataSource) {
        this.jdbc = platformDataSource.jdbcTemplate();
    }

    public List<SemanticViewDefinition> listViews() {
        List<SemanticViewDefinition> views = jdbc.query(
                "SELECT id, view_code, view_name, description, datasource, table_name, default_sort, "
                        + "required_permission, export_enabled, status, version_no, base_filter "
                        + "FROM dm_semantic_view WHERE deleted = 0 ORDER BY view_code",
                (rs, rowNum) -> mapView(rs));
        List<SemanticViewDefinition> result = new ArrayList<>(views.size());
        for (SemanticViewDefinition view : views) {
            result.add(new SemanticViewDefinition(view.id(), view.viewCode(), view.viewName(),
                    view.description(), view.datasource(), view.tableName(), view.defaultSort(),
                    view.requiredPermission(), view.exportEnabled(), view.status(), view.versionNo(),
                    view.baseFilter(), findFields(view.viewCode())));
        }
        return List.copyOf(result);
    }

    public Optional<SemanticViewDefinition> findView(String viewCode) {
        if (viewCode == null || viewCode.isBlank()) {
            return Optional.empty();
        }
        List<SemanticViewDefinition> rows = jdbc.query(
                "SELECT id, view_code, view_name, description, datasource, table_name, default_sort, "
                        + "required_permission, export_enabled, status, version_no, base_filter "
                        + "FROM dm_semantic_view WHERE view_code = ? AND deleted = 0",
                (rs, rowNum) -> mapView(rs), viewCode.trim());
        if (rows.isEmpty()) {
            return Optional.empty();
        }
        SemanticViewDefinition view = rows.get(0);
        return Optional.of(new SemanticViewDefinition(view.id(), view.viewCode(), view.viewName(),
                view.description(), view.datasource(), view.tableName(), view.defaultSort(),
                view.requiredPermission(), view.exportEnabled(), view.status(), view.versionNo(),
                view.baseFilter(), findFields(view.viewCode())));
    }

    public List<SemanticField> findFields(String viewCode) {
        List<SemanticField> fields = new ArrayList<>(jdbc.query(
                "SELECT field_code, physical_column, display_name, field_type, aggregate_expr, "
                        + "dict_code, filterable, scale_no, column_width, sort_no "
                        + "FROM dm_semantic_field WHERE view_code = ? ORDER BY sort_no, id",
                (rs, rowNum) -> mapField(rs), viewCode));
        fields.sort(Comparator.comparingInt(SemanticField::effectiveSortNo));
        return List.copyOf(fields);
    }

    public SemanticViewDefinition create(SemanticViewDefinition request, String operator) {
        SemanticViewDefinition normalized = validate(request, null);
        Integer existing = jdbc.queryForObject(
                "SELECT COUNT(*) FROM dm_semantic_view WHERE view_code = ?",
                Integer.class, normalized.viewCode());
        if (existing != null && existing > 0) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                    "语义视图编码已存在: " + normalized.viewCode());
        }
        Timestamp now = Timestamp.valueOf(LocalDateTime.now());
        String user = normalizeOperator(operator);
        jdbc.update("INSERT INTO dm_semantic_view "
                        + "(view_code, view_name, description, datasource, table_name, default_sort, "
                        + "required_permission, export_enabled, status, version_no, base_filter, "
                        + "created_by, created_at, updated_by, updated_at, deleted) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 1, ?, ?, ?, ?, ?, 0)",
                normalized.viewCode(), normalized.viewName(), normalized.description(),
                normalized.datasource(), normalized.tableName(), normalized.defaultSort(),
                normalized.requiredPermission(), normalized.exportEnabled() ? 1 : 0,
                normalized.status(), normalized.baseFilter(), user, now, user, now);
        insertFields(normalized.viewCode(), normalized.fields(), user, now);
        return findView(normalized.viewCode()).orElseThrow();
    }

    public SemanticViewDefinition update(String viewCode, SemanticViewDefinition request, String operator) {
        if (viewCode == null || viewCode.isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "语义视图编码不能为空");
        }
        String code = viewCode.trim();
        Integer existing = jdbc.queryForObject(
                "SELECT COUNT(*) FROM dm_semantic_view WHERE view_code = ? AND deleted = 0",
                Integer.class, code);
        if (existing == null || existing == 0) {
            throw new PlatformException(ErrorCode.MODEL_NOT_FOUND, "语义视图不存在: " + code);
        }
        SemanticViewDefinition normalized = validate(request, code);
        Timestamp now = Timestamp.valueOf(LocalDateTime.now());
        String user = normalizeOperator(operator);
        jdbc.update("UPDATE dm_semantic_view SET view_name = ?, description = ?, datasource = ?, "
                        + "table_name = ?, default_sort = ?, required_permission = ?, export_enabled = ?, "
                        + "status = ?, base_filter = ?, version_no = version_no + 1, "
                        + "updated_by = ?, updated_at = ? WHERE view_code = ? AND deleted = 0",
                normalized.viewName(), normalized.description(), normalized.datasource(),
                normalized.tableName(), normalized.defaultSort(), normalized.requiredPermission(),
                normalized.exportEnabled() ? 1 : 0, normalized.status(), normalized.baseFilter(),
                user, now, code);
        jdbc.update("DELETE FROM dm_semantic_field WHERE view_code = ?", code);
        insertFields(code, normalized.fields(), user, now);
        return findView(code).orElseThrow();
    }

    public boolean delete(String viewCode, String operator) {
        if (viewCode == null || viewCode.isBlank()) {
            return false;
        }
        Timestamp now = Timestamp.valueOf(LocalDateTime.now());
        int updated = jdbc.update("UPDATE dm_semantic_view SET deleted = 1, updated_by = ?, updated_at = ? "
                        + "WHERE view_code = ? AND deleted = 0",
                normalizeOperator(operator), now, viewCode.trim());
        return updated > 0;
    }

    private void insertFields(String viewCode, List<SemanticField> fields, String user, Timestamp now) {
        for (SemanticField field : fields) {
            jdbc.update("INSERT INTO dm_semantic_field "
                            + "(view_code, field_code, physical_column, display_name, field_type, "
                            + "aggregate_expr, dict_code, filterable, scale_no, column_width, sort_no, "
                            + "created_by, created_at, updated_by, updated_at) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    viewCode, field.fieldCode().trim(), field.physicalColumn().trim(),
                    field.effectiveLabel(), field.normalizedFieldType(), trimToNull(field.aggregateExpr()),
                    trimToNull(field.dictCode()), field.isFilterable() ? 1 : 0,
                    field.effectiveScale(), field.effectiveWidth(), field.effectiveSortNo(),
                    user, now, user, now);
        }
    }

    private SemanticViewDefinition validate(SemanticViewDefinition request, String pathViewCode) {
        if (request == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "语义视图定义不能为空");
        }
        String code = firstNonBlank(pathViewCode, request.viewCode());
        if (code == null || !VIEW_CODE.matcher(code).matches()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                    "语义视图编码非法（仅允许字母、数字、下划线）: " + request.viewCode());
        }
        String name = trimToNull(request.viewName());
        if (name == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "语义视图名称不能为空");
        }
        String datasource = request.datasource() == null ? "mysql"
                : request.datasource().trim().toLowerCase(Locale.ROOT);
        if (!ALLOWED_DATA_SOURCES.contains(datasource)) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                    "语义视图数据源仅支持 mysql 或 clickhouse: " + request.datasource());
        }
        String table = trimToNull(request.tableName());
        if (table == null || !TABLE_NAME.matcher(table).matches()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "语义视图目标表名非法: " + request.tableName());
        }
        String baseFilter = trimToNull(request.baseFilter());
        if (baseFilter != null) {
            validateBaseFilter(baseFilter);
        }
        String status = trimToNull(request.status());
        status = status == null ? SemanticView.STATUS_ACTIVE : status.toUpperCase(Locale.ROOT);
        List<SemanticField> fields = request.fields() == null ? List.of() : request.fields();
        if (fields.isEmpty()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "语义视图至少需要配置一个字段");
        }
        List<SemanticField> normalizedFields = new ArrayList<>();
        Map<String, Boolean> seen = new LinkedHashMap<>();
        for (SemanticField field : fields) {
            if (field == null) {
                continue;
            }
            String fieldCode = trimToNull(field.fieldCode());
            String physical = trimToNull(firstNonBlank(field.physicalColumn(), field.fieldCode()));
            if (fieldCode == null || !IDENTIFIER.matcher(fieldCode).matches()) {
                throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                        "语义字段编码非法: " + field.fieldCode());
            }
            if (physical == null || !IDENTIFIER.matcher(physical).matches()) {
                throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                        "语义字段物理列名非法: " + field.physicalColumn());
            }
            String type = field.normalizedFieldType();
            if (!ALLOWED_FIELD_TYPES.contains(type)) {
                throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                        "语义字段类型仅支持 STRING/DECIMAL/DATE/ENUM: " + field.fieldType());
            }
            if (seen.put(fieldCode.toLowerCase(Locale.ROOT), Boolean.TRUE) != null) {
                throw new PlatformException(ErrorCode.INVALID_PARAMETER, "语义字段编码重复: " + fieldCode);
            }
            String displayName = firstNonBlank(field.displayName(), fieldCode);
            String aggregateExpr = trimToNull(field.aggregateExpr());
            if (aggregateExpr != null) {
                validateExpression(aggregateExpr);
            }
            normalizedFields.add(new SemanticField(fieldCode, physical, displayName, type,
                    aggregateExpr, trimToNull(field.dictCode()), field.isFilterable(),
                    field.effectiveScale(), field.effectiveWidth(), field.effectiveSortNo()));
        }
        if (normalizedFields.isEmpty()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "语义视图至少需要配置一个字段");
        }
        return new SemanticViewDefinition(request.id(), code, name, trimToNull(request.description()),
                datasource, table, trimToNull(request.defaultSort()),
                trimToNull(request.requiredPermission()),
                request.exportEnabled() == null || request.exportEnabled(), status,
                request.versionNo() == null ? 1 : request.versionNo(), baseFilter,
                List.copyOf(normalizedFields));
    }

    private void validateBaseFilter(String baseFilter) {
        String upper = baseFilter.toUpperCase(Locale.ROOT);
        if (baseFilter.contains(";") || baseFilter.contains("--") || baseFilter.contains("/*")
                || baseFilter.contains("*/")) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "baseFilter 包含非法字符");
        }
        if (upper.matches(".*\\b(DROP|DELETE|UPDATE|INSERT|ALTER|TRUNCATE|CREATE|GRANT|REVOKE|MERGE|REPLACE)\\b.*")) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "baseFilter 仅允许只读过滤条件");
        }
    }

    private void validateExpression(String expression) {
        if (expression.contains(";") || expression.contains("--") || expression.contains("/*")
                || expression.contains("*/")) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "聚合/表达式口径包含非法字符");
        }
        String upper = expression.toUpperCase(Locale.ROOT);
        if (upper.matches(".*\\b(DROP|DELETE|UPDATE|INSERT|ALTER|TRUNCATE|CREATE|GRANT|REVOKE|MERGE|REPLACE)\\b.*")) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "聚合/表达式口径仅允许只读计算表达式");
        }
    }

    private static SemanticViewDefinition mapView(ResultSet rs) throws java.sql.SQLException {
        return new SemanticViewDefinition(
                rs.getLong("id"),
                rs.getString("view_code"),
                rs.getString("view_name"),
                rs.getString("description"),
                rs.getString("datasource"),
                rs.getString("table_name"),
                rs.getString("default_sort"),
                rs.getString("required_permission"),
                rs.getInt("export_enabled") == 1,
                rs.getString("status"),
                rs.getInt("version_no"),
                rs.getString("base_filter"),
                List.of());
    }

    private static SemanticField mapField(ResultSet rs) throws java.sql.SQLException {
        return new SemanticField(
                rs.getString("field_code"),
                rs.getString("physical_column"),
                rs.getString("display_name"),
                rs.getString("field_type"),
                rs.getString("aggregate_expr"),
                rs.getString("dict_code"),
                rs.getInt("filterable") != 0,
                rs.getInt("scale_no"),
                rs.getInt("column_width"),
                rs.getInt("sort_no"));
    }

    private static String normalizeOperator(String operator) {
        return operator == null || operator.isBlank() ? "system" : operator.trim();
    }

    private static String firstNonBlank(String first, String second) {
        if (first != null && !first.isBlank()) {
            return first.trim();
        }
        return second != null && !second.isBlank() ? second.trim() : null;
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
