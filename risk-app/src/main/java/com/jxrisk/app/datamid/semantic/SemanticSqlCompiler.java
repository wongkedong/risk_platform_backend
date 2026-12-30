package com.jxrisk.app.datamid.semantic;

import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.stereotype.Component;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Safe SQL push-down compiler for declarative semantic views.
 *
 * <p>Only identifiers declared in {@code dm_semantic_field} metadata can enter the SQL
 * text (strict whitelist); sort directions and filter operators are mapped from fixed
 * enums; every user value is bound through {@code ?} placeholders. User input is never
 * concatenated into SQL, and write statements are impossible because only SELECT
 * statements are generated.</p>
 */
@Component
public class SemanticSqlCompiler {

    private static final Pattern IDENTIFIER = Pattern.compile("^[A-Za-z_][A-Za-z0-9_]*$");
    private static final Pattern TABLE_NAME =
            Pattern.compile("^[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)?$");
    private static final Pattern BANNED_METADATA_SQL = Pattern.compile(
            "(?is)(--|;|/\\*|\\*/|\\b(DROP|DELETE|UPDATE|INSERT|ALTER|TRUNCATE|CREATE|GRANT|REVOKE|MERGE|REPLACE)\\b)");
    private static final Pattern SAFE_EXPRESSION = Pattern.compile("^[A-Za-z0-9_(),.\\s+\\-*/=<>!']+$");

    public static final int DEFAULT_PAGE_NO = 1;
    public static final int DEFAULT_PAGE_SIZE = 20;
    public static final int MAX_PAGE_SIZE = 500;

    public record FilterCondition(String field, String operator, Object value) {
    }

    public record SortCondition(String field, String direction) {
    }

    public record QuerySpec(
            List<FilterCondition> filters,
            List<SortCondition> sorts,
            Integer pageNo,
            Integer pageSize,
            List<String> selectedFields,
            boolean forExport) {

        public static QuerySpec empty() {
            return new QuerySpec(List.of(), List.of(), DEFAULT_PAGE_NO, DEFAULT_PAGE_SIZE, List.of(), false);
        }
    }

    public record CompiledQuery(
            String tableName,
            String countSql,
            List<Object> countParams,
            String dataSql,
            List<Object> dataParams,
            int pageNo,
            int pageSize,
            int offset,
            List<SemanticField> selectedFields) {
    }

    public CompiledQuery compile(SemanticView view, List<SemanticField> fields, QuerySpec spec) {
        if (view == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "语义视图不存在");
        }
        if (fields == null || fields.isEmpty()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "语义视图未配置字段");
        }
        validateTable(view.tableName());
        QuerySpec effectiveSpec = spec == null ? QuerySpec.empty() : spec;

        Map<String, SemanticField> whitelist = new LinkedHashMap<>();
        for (SemanticField field : fields) {
            if (field == null) {
                continue;
            }
            validateFieldMetadata(field);
            whitelist.put(field.fieldCode().toLowerCase(Locale.ROOT), field);
            whitelist.putIfAbsent(field.physicalColumn().toLowerCase(Locale.ROOT), field);
        }

        List<SemanticField> selected = resolveSelectedFields(effectiveSpec.selectedFields(), fields, whitelist);
        List<Object> whereParams = new ArrayList<>();
        String where = buildWhere(view, whitelist, effectiveSpec.filters(), whereParams);
        List<Object> countParams = List.copyOf(whereParams);

        String orderBy = buildOrderBy(view, whitelist, effectiveSpec.sorts());
        int pageNo = effectiveSpec.pageNo() == null ? DEFAULT_PAGE_NO : Math.max(1, effectiveSpec.pageNo());
        int pageSize = effectiveSpec.pageSize() == null ? DEFAULT_PAGE_SIZE : effectiveSpec.pageSize();
        int maxSize = effectiveSpec.forExport() ? 100_000 : MAX_PAGE_SIZE;
        pageSize = Math.max(1, Math.min(maxSize, pageSize));
        int offset = (pageNo - 1) * pageSize;

        StringBuilder select = new StringBuilder("SELECT ");
        for (int i = 0; i < selected.size(); i++) {
            if (i > 0) {
                select.append(", ");
            }
            SemanticField field = selected.get(i);
            select.append(columnExpression(field)).append(" AS ").append(field.fieldCode());
        }
        select.append(" FROM ").append(view.tableName()).append(where)
                .append(orderBy)
                .append(" LIMIT ? OFFSET ?");

        List<Object> dataParams = new ArrayList<>(whereParams);
        dataParams.add(pageSize);
        dataParams.add(offset);

        String countSql = "SELECT COUNT(*) FROM " + view.tableName() + where;
        return new CompiledQuery(view.tableName(), countSql, countParams, select.toString(),
                List.copyOf(dataParams), pageNo, pageSize, offset, List.copyOf(selected));
    }

    private static void validateTable(String tableName) {
        if (tableName == null || !TABLE_NAME.matcher(tableName.trim()).matches()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "语义视图目标表名非法: " + tableName);
        }
    }

    private static void validateFieldMetadata(SemanticField field) {
        if (field.fieldCode() == null || !IDENTIFIER.matcher(field.fieldCode().trim()).matches()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "语义字段编码非法: " + field.fieldCode());
        }
        if (field.physicalColumn() == null || !IDENTIFIER.matcher(field.physicalColumn().trim()).matches()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                    "语义字段物理列名非法: " + field.physicalColumn());
        }
        String expr = field.aggregateExpr();
        if (expr != null && !expr.isBlank()) {
            if (!SAFE_EXPRESSION.matcher(expr.trim()).matches() || BANNED_METADATA_SQL.matcher(expr).find()) {
                throw new PlatformException(ErrorCode.INVALID_PARAMETER, "聚合/表达式口径非法: " + expr);
            }
        }
    }

    private static List<SemanticField> resolveSelectedFields(List<String> requested,
                                                             List<SemanticField> fields,
                                                             Map<String, SemanticField> whitelist) {
        if (requested == null || requested.isEmpty()) {
            return List.copyOf(fields);
        }
        List<SemanticField> selected = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (String name : requested) {
            SemanticField field = resolveField(whitelist, name);
            if (field == null) {
                throw new PlatformException(ErrorCode.INVALID_PARAMETER, "非法的查询列名: " + name);
            }
            String key = field.fieldCode().toLowerCase(Locale.ROOT);
            if (seen.add(key)) {
                selected.add(field);
            }
        }
        return List.copyOf(selected);
    }

    private static String buildWhere(SemanticView view,
                                     Map<String, SemanticField> whitelist,
                                     List<FilterCondition> filters,
                                     List<Object> params) {
        StringBuilder where = new StringBuilder();
        List<String> predicates = new ArrayList<>();
        String baseFilter = view.baseFilter();
        if (baseFilter != null && !baseFilter.isBlank()) {
            String trimmed = baseFilter.trim();
            if (!SAFE_EXPRESSION.matcher(trimmed).matches() || BANNED_METADATA_SQL.matcher(trimmed).find()) {
                throw new PlatformException(ErrorCode.INVALID_PARAMETER, "语义视图 baseFilter 非法");
            }
            predicates.add("(" + trimmed + ")");
        }
        if (filters != null) {
            for (FilterCondition filter : filters) {
                if (filter == null) {
                    continue;
                }
                SemanticField field = resolveField(whitelist, filter.field());
                if (field == null) {
                    throw new PlatformException(ErrorCode.INVALID_PARAMETER, "非法的筛选字段: " + filter.field());
                }
                if (!field.isFilterable()) {
                    throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                            "字段不允许筛选: " + filter.field());
                }
                String column = safeIdentifier(field.physicalColumn());
                applyFilter(column, filter.operator(), filter.value(), predicates, params);
            }
        }
        if (!predicates.isEmpty()) {
            where.append(" WHERE ").append(String.join(" AND ", predicates));
        }
        return where.toString();
    }

    private static void applyFilter(String column,
                                    String rawOperator,
                                    Object value,
                                    List<String> predicates,
                                    List<Object> params) {
        String operator = rawOperator == null || rawOperator.isBlank()
                ? "=" : rawOperator.trim().toUpperCase(Locale.ROOT);
        switch (operator) {
            case "=", "EQ", "==" -> {
                if (value == null) {
                    predicates.add(column + " IS NULL");
                } else if (value instanceof Collection<?> collection) {
                    if (collection.isEmpty()) {
                        predicates.add("1 = 0");
                    } else {
                        appendIn(column, collection, false, predicates, params);
                    }
                } else {
                    predicates.add(column + " = ?");
                    params.add(value);
                }
            }
            case "!=", "<>", "NE" -> {
                if (value == null) {
                    predicates.add(column + " IS NOT NULL");
                } else {
                    predicates.add(column + " <> ?");
                    params.add(value);
                }
            }
            case ">", "GT" -> bindComparison(column, ">", value, predicates, params);
            case ">=", "GTE" -> bindComparison(column, ">=", value, predicates, params);
            case "<", "LT" -> bindComparison(column, "<", value, predicates, params);
            case "<=", "LTE" -> bindComparison(column, "<=", value, predicates, params);
            case "LIKE" -> bindComparison(column, "LIKE", value, predicates, params);
            case "CONTAINS" -> bindComparison(column, "LIKE", value == null ? null : "%" + value + "%",
                    predicates, params);
            case "STARTS_WITH" -> bindComparison(column, "LIKE", value == null ? null : value + "%",
                    predicates, params);
            case "ENDS_WITH" -> bindComparison(column, "LIKE", value == null ? null : "%" + value,
                    predicates, params);
            case "IN" -> {
                List<Object> values = asList(value);
                if (values.isEmpty()) {
                    predicates.add("1 = 0");
                } else {
                    appendIn(column, values, false, predicates, params);
                }
            }
            case "NOT_IN" -> {
                List<Object> values = asList(value);
                if (values.isEmpty()) {
                    predicates.add("1 = 1");
                } else {
                    appendIn(column, values, true, predicates, params);
                }
            }
            case "BETWEEN" -> {
                List<Object> values = asList(value);
                if (values.size() != 2) {
                    throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                            "BETWEEN 需要两个边界值");
                }
                predicates.add(column + " BETWEEN ? AND ?");
                params.add(values.get(0));
                params.add(values.get(1));
            }
            case "IS_NULL", "ISNULL" -> predicates.add(column + " IS NULL");
            case "IS_NOT_NULL", "ISNOTNULL" -> predicates.add(column + " IS NOT NULL");
            default -> throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                    "不支持的筛选操作符: " + rawOperator);
        }
    }

    private static void bindComparison(String column,
                                       String sqlOperator,
                                       Object value,
                                       List<String> predicates,
                                       List<Object> params) {
        if (value == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                    "筛选条件 " + column + " 缺少比较值");
        }
        predicates.add(column + " " + sqlOperator + " ?");
        params.add(value);
    }

    private static void appendIn(String column,
                                 Collection<?> values,
                                 boolean negated,
                                 List<String> predicates,
                                 List<Object> params) {
        List<String> placeholders = new ArrayList<>(values.size());
        for (Object ignored : values) {
            placeholders.add("?");
        }
        predicates.add(column + (negated ? " NOT IN (" : " IN (")
                + String.join(", ", placeholders) + ")");
        params.addAll(values);
    }

    private static List<Object> asList(Object value) {
        List<Object> result = new ArrayList<>();
        if (value == null) {
            return result;
        }
        if (value instanceof Collection<?> collection) {
            result.addAll(collection);
            return result;
        }
        if (value.getClass().isArray()) {
            int length = Array.getLength(value);
            for (int i = 0; i < length; i++) {
                result.add(Array.get(value, i));
            }
            return result;
        }
        if (value instanceof String text && text.contains(",")) {
            for (String part : text.split(",")) {
                if (!part.isBlank()) {
                    result.add(part.trim());
                }
            }
            return result;
        }
        result.add(value);
        return result;
    }

    private static String buildOrderBy(SemanticView view,
                                       Map<String, SemanticField> whitelist,
                                       List<SortCondition> sorts) {
        List<String> orderItems = new ArrayList<>();
        List<SortCondition> effective = sorts == null ? List.of() : sorts;
        if (effective.isEmpty() && view.defaultSort() != null && !view.defaultSort().isBlank()) {
            for (String part : view.defaultSort().split(",")) {
                String token = part.trim();
                if (token.isEmpty()) {
                    continue;
                }
                String[] pieces = token.split("\\s+");
                String fieldName = pieces[0];
                String direction = pieces.length > 1 ? pieces[1] : "ASC";
                orderItems.add(resolveOrderItem(whitelist, fieldName, direction));
            }
        } else {
            for (SortCondition sort : effective) {
                if (sort == null) {
                    continue;
                }
                orderItems.add(resolveOrderItem(whitelist, sort.field(), sort.direction()));
            }
        }
        if (orderItems.isEmpty()) {
            SemanticField first = whitelist.values().iterator().next();
            orderItems.add(safeIdentifier(first.physicalColumn()) + " ASC");
        }
        return " ORDER BY " + String.join(", ", orderItems);
    }

    private static String resolveOrderItem(Map<String, SemanticField> whitelist,
                                           String fieldName,
                                           String direction) {
        SemanticField field = resolveField(whitelist, fieldName);
        if (field == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "非法的排序字段: " + fieldName);
        }
        String normalizedDirection = direction == null || direction.isBlank()
                ? "ASC" : direction.trim().toUpperCase(Locale.ROOT);
        if (!"ASC".equals(normalizedDirection) && !"DESC".equals(normalizedDirection)) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                    "非法的排序方向: " + direction);
        }
        return safeIdentifier(field.physicalColumn()) + " " + normalizedDirection;
    }

    private static SemanticField resolveField(Map<String, SemanticField> whitelist, String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        String trimmed = name.trim();
        if (!IDENTIFIER.matcher(trimmed).matches()) {
            return null;
        }
        return whitelist.get(trimmed.toLowerCase(Locale.ROOT));
    }

    private static String columnExpression(SemanticField field) {
        if (field.aggregateExpr() != null && !field.aggregateExpr().isBlank()) {
            return field.aggregateExpr().trim();
        }
        return safeIdentifier(field.physicalColumn());
    }

    private static String safeIdentifier(String identifier) {
        if (identifier == null || !IDENTIFIER.matcher(identifier).matches()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "非法标识符: " + identifier);
        }
        return identifier;
    }
}
