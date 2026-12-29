package com.jxrisk.app.datamid.model;

import com.jxrisk.app.datamid.security.SqlSafetyValidator;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.stereotype.Component;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * SQL template renderer for SQL unit models.
 * Supports:
 * <ul>
 *     <li>{@code {param}} named placeholder to JDBC {@code ?} parameter binding;</li>
 *     <li>{@code ${param}} trusted identifier placeholder (only when param type is TRUSTED_IDENTIFIER);</li>
 *     <li>{@code sqlFields[*]} / {@code sqlFields[a,b]} dynamic projection;</li>
 *     <li>{@code sql_} parameter prefix stripping and empty-value ignoring;</li>
 *     <li>{@code appParamList} safe WHERE condition appending (criteriaLeft + calcMethod);</li>
 *     <li>IN-list expansion for multi-value parameters and empty IN safe handling.</li>
 * </ul>
 */
@Component
public class SqlTemplateRenderer {

    private static final Pattern MARKER = Pattern.compile("__JX_BIND_(\\d+)__");
    private static final Pattern PLACEHOLDER_NAME = Pattern.compile("^[A-Za-z_][A-Za-z0-9_]*$");
    private static final Pattern IDENTIFIER_EXPR = Pattern.compile(
            "^[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)?(\\s+[Aa][Ss]\\s+[A-Za-z_][A-Za-z0-9_]*)?$");
    private static final Pattern TRUSTED_IDENTIFIER_VALUE = Pattern.compile("^[A-Za-z0-9_]+$");
    private static final String PARAM_PREFIX = "sql_";
    private static final Set<String> ALLOWED_COMPARATORS = Set.of("=", "!=", "<>", ">", ">=", "<", "<=", "LIKE", "IN");

    private final SqlSafetyValidator safetyValidator;

    public SqlTemplateRenderer(SqlSafetyValidator safetyValidator) {
        this.safetyValidator = safetyValidator;
    }

    public SqlTemplateRenderer() {
        this(new SqlSafetyValidator());
    }

    public record ParamSpec(
            String name,
            String paramType,
            String criteriaLeft,
            String calcMethod,
            String defaultValue,
            boolean mustNotEmpty) {
    }

    public record RenderedSql(
            String sql,
            Map<String, Object> boundParams,
            List<Object> positionalParams,
            List<String> projectedFields) {

        public RenderedSql {
            boundParams = Collections.unmodifiableMap(new LinkedHashMap<>(boundParams));
            positionalParams = List.copyOf(positionalParams);
            projectedFields = List.copyOf(projectedFields);
        }
    }

    public RenderedSql render(String templateSql, Map<String, Object> requestParams) {
        return render(templateSql, requestParams, List.of(), List.of(), false);
    }

    public RenderedSql render(String templateSql, Map<String, Object> requestParams,
                              List<ParamSpec> paramSpecs, List<String> selectedFields) {
        return render(templateSql, requestParams, paramSpecs, selectedFields, false);
    }

    public RenderedSql render(String templateSql,
                              Map<String, Object> requestParams,
                              List<ParamSpec> paramSpecs,
                              List<String> selectedFields,
                              boolean appendCriteria) {
        if (templateSql == null || templateSql.isBlank()) {
            throw new PlatformException(ErrorCode.SQL_SAFETY_REJECTED, "SQL 模板不能为空");
        }
        List<ParamSpec> specs = paramSpecs == null ? List.of() : paramSpecs;
        // 1. normalize params: ignore empty strings, strip sql_ prefix, validate values
        NormalizedParams normalizedParams = normalizeParams(requestParams);

        // 2. resolve sqlFields[...] projection
        List<String> projected = new ArrayList<>();
        String withProjection = resolveSqlFields(templateSql, selectedFields, projected);

        // 3. scan placeholders & IN-list expansion
        PlaceholderScan scan = scanPlaceholders(withProjection, normalizedParams, specs);

        // 4. append appParamList criteria conditions when enabled
        String finalSql = scan.sql;
        if (appendCriteria) {
            finalSql = appendCriteriaConditions(scan.sql, specs, normalizedParams, scan.values);
        }

        // 5. finalize markers to ? in textual order and collect bound values in matching order
        Matcher matcher = MARKER.matcher(finalSql);
        StringBuilder sqlBuilder = new StringBuilder(finalSql.length());
        List<Object> orderedValues = new ArrayList<>();
        int last = 0;
        while (matcher.find()) {
            sqlBuilder.append(finalSql, last, matcher.start());
            sqlBuilder.append('?');
            int index = Integer.parseInt(matcher.group(1));
            orderedValues.add(scan.values.get(index));
            last = matcher.end();
        }
        sqlBuilder.append(finalSql.substring(last));
        String normalizedSql = safetyValidator.validateReadOnlySql(sqlBuilder.toString());

        Map<String, Object> bound = new LinkedHashMap<>();
        for (int i = 0; i < orderedValues.size(); i++) {
            bound.put("p" + i, orderedValues.get(i));
        }
        return new RenderedSql(normalizedSql, bound, orderedValues, List.copyOf(projected));
    }

    private NormalizedParams normalizeParams(Map<String, Object> requestParams) {
        Map<String, Object> values = new LinkedHashMap<>();
        if (requestParams == null) {
            return new NormalizedParams(values, Set.of());
        }
        Map<String, Object> sqlPrefixed = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : requestParams.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            if (key == null || key.isBlank()) {
                continue;
            }
            if (isEmptyValue(value)) {
                continue;
            }
            safetyValidator.validateParameterValue(key, value);
            if (key.startsWith(PARAM_PREFIX)) {
                String strippedKey = key.substring(PARAM_PREFIX.length());
                if (!strippedKey.isBlank()) {
                    sqlPrefixed.put(strippedKey, value);
                }
            } else {
                values.put(key, value);
            }
        }
        values.putAll(sqlPrefixed);
        Set<String> prefixedNames = new LinkedHashSet<>(sqlPrefixed.keySet());
        return new NormalizedParams(values, prefixedNames);
    }

    private static boolean isEmptyValue(Object value) {
        if (value == null) {
            return true;
        }
        if (value instanceof CharSequence cs) {
            return cs.toString().isEmpty();
        }
        if (value instanceof Collection<?> collection) {
            return collection.isEmpty();
        }
        if (value.getClass().isArray()) {
            return Array.getLength(value) == 0;
        }
        return false;
    }

    private String resolveSqlFields(String sql, List<String> selectedFields, List<String> projected) {
        List<String> overrides = new ArrayList<>();
        if (selectedFields != null) {
            for (String field : selectedFields) {
                if (field != null && !field.isBlank()) {
                    String trimmed = field.trim();
                    if (!IDENTIFIER_EXPR.matcher(trimmed).matches()) {
                        throw new PlatformException(ErrorCode.SQL_SAFETY_REJECTED, "非法投影字段: " + trimmed);
                    }
                    overrides.add(trimmed);
                }
            }
        }
        StringBuilder out = new StringBuilder(sql.length());
        int i = 0;
        int len = sql.length();
        while (i < len) {
            char c = sql.charAt(i);
            if (c == '\'' || c == '"' || c == '`') {
                int end = skipQuoted(sql, i);
                out.append(sql, i, end);
                i = end;
                continue;
            }
            if ((c == 's' || c == 'S') && sql.regionMatches(true, i, "sqlFields", 0, 9)) {
                int prev = i - 1;
                boolean wordStart = prev < 0 || !isIdentifierPart(sql.charAt(prev));
                int next = i + 9;
                boolean wordEnd = next >= len || !isIdentifierPart(sql.charAt(next));
                if (wordStart && wordEnd) {
                    int bracket = skipSpaces(sql, next);
                    if (bracket < len && sql.charAt(bracket) == '[') {
                        int close = sql.indexOf(']', bracket + 1);
                        if (close < 0) {
                            throw new PlatformException(ErrorCode.SQL_SAFETY_REJECTED, "sqlFields[] 括号未闭合");
                        }
                        String inner = sql.substring(bracket + 1, close).trim();
                        String replacement;
                        if (inner.isEmpty() || "*".equals(inner)) {
                            if (!overrides.isEmpty()) {
                                replacement = String.join(", ", overrides);
                                projected.addAll(overrides);
                            } else {
                                replacement = "*";
                                projected.add("*");
                            }
                        } else {
                            String[] parts = inner.split(",");
                            List<String> fields = new ArrayList<>();
                            for (String part : parts) {
                                String field = part.trim();
                                if (field.isEmpty() || !IDENTIFIER_EXPR.matcher(field).matches()) {
                                    throw new PlatformException(ErrorCode.SQL_SAFETY_REJECTED,
                                            "非法 sqlFields 投影字段: " + field);
                                }
                                fields.add(field);
                                projected.add(field);
                            }
                            replacement = String.join(", ", fields);
                        }
                        out.append(replacement);
                        i = close + 1;
                        continue;
                    }
                }
            }
            out.append(c);
            i++;
        }
        return out.toString();
    }

    private PlaceholderScan scanPlaceholders(String sql, NormalizedParams params, List<ParamSpec> specs) {
        StringBuilder out = new StringBuilder(sql.length());
        List<Object> values = new ArrayList<>();
        int i = 0;
        int len = sql.length();
        while (i < len) {
            char c = sql.charAt(i);
            if (c == '\'' || c == '"' || c == '`') {
                int end = skipQuoted(sql, i);
                out.append(sql, i, end);
                i = end;
                continue;
            }
            if (c == '$' && i + 1 < len && sql.charAt(i + 1) == '{') {
                int close = sql.indexOf('}', i + 2);
                if (close < 0) {
                    throw new PlatformException(ErrorCode.SQL_SAFETY_REJECTED, "${} 占位符未闭合");
                }
                String name = sql.substring(i + 2, close).trim();
                if (!PLACEHOLDER_NAME.matcher(name).matches()) {
                    throw new PlatformException(ErrorCode.SQL_SAFETY_REJECTED, "非法占位符: " + name);
                }
                ParamSpec spec = findSpec(specs, name);
                boolean trusted = spec != null && "TRUSTED_IDENTIFIER".equalsIgnoreCase(spec.paramType());
                if (!trusted) {
                    throw new PlatformException(ErrorCode.SQL_SAFETY_REJECTED,
                            "${} 占位符默认禁止，仅允许显式声明 TRUSTED_IDENTIFIER 的标识符参数: " + name);
                }
                Object value = resolveValue(spec, name, params);
                if (isEmptyValue(value)) {
                    if (spec.mustNotEmpty()) {
                        throw new PlatformException(ErrorCode.INVALID_PARAMETER, "缺少必填参数: " + name);
                    }
                    throw new PlatformException(ErrorCode.SQL_SAFETY_REJECTED, "标识符参数不能为空: " + name);
                }
                String identifier = String.valueOf(value).trim();
                if (!TRUSTED_IDENTIFIER_VALUE.matcher(identifier).matches()) {
                    throw new PlatformException(ErrorCode.SQL_SAFETY_REJECTED,
                            "标识符参数仅允许 [A-Za-z0-9_]+: " + name);
                }
                out.append(identifier);
                i = close + 1;
                continue;
            }
            if (c == '{') {
                int close = sql.indexOf('}', i + 1);
                if (close < 0) {
                    throw new PlatformException(ErrorCode.SQL_SAFETY_REJECTED, "{} 占位符未闭合");
                }
                String name = sql.substring(i + 1, close).trim();
                if (!PLACEHOLDER_NAME.matcher(name).matches()) {
                    throw new PlatformException(ErrorCode.SQL_SAFETY_REJECTED, "非法占位符: " + name);
                }
                ParamSpec spec = findSpec(specs, name);
                Object value = resolveValue(spec, name, params);
                boolean inContext = endsWithInOpenParen(out);
                if (isEmptyValue(value)) {
                    if (spec != null && spec.mustNotEmpty()) {
                        throw new PlatformException(ErrorCode.INVALID_PARAMETER, "缺少必填参数: " + name);
                    }
                    if (inContext) {
                        out.append("NULL");
                    } else {
                        int idx = values.size();
                        values.add(null);
                        out.append("__JX_BIND_").append(idx).append("__");
                    }
                    i = close + 1;
                    continue;
                }
                if (inContext && isExpandableList(value)) {
                    List<Object> items = expandListValues(value);
                    if (items.isEmpty()) {
                        if (spec != null && spec.mustNotEmpty()) {
                            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "缺少必填参数: " + name);
                        }
                        out.append("NULL");
                    } else {
                        for (int j = 0; j < items.size(); j++) {
                            if (j > 0) {
                                out.append(", ");
                            }
                            int idx = values.size();
                            values.add(items.get(j));
                            out.append("__JX_BIND_").append(idx).append("__");
                        }
                    }
                } else {
                    Object bind = value;
                    if (value instanceof Collection<?> collection) {
                        bind = joinCollection(collection);
                    } else if (value.getClass().isArray()) {
                        bind = joinCollection(expandListValues(value));
                    }
                    int idx = values.size();
                    values.add(bind);
                    out.append("__JX_BIND_").append(idx).append("__");
                }
                i = close + 1;
                continue;
            }
            out.append(c);
            i++;
        }
        return new PlaceholderScan(out.toString(), values);
    }

    private Object resolveValue(ParamSpec spec, String placeholderName, NormalizedParams params) {
        if (params.values.containsKey(placeholderName)) {
            return params.values.get(placeholderName);
        }
        if (spec != null) {
            if (spec.name() != null && params.values.containsKey(spec.name())) {
                return params.values.get(spec.name());
            }
            if (spec.defaultValue() != null && !spec.defaultValue().isBlank()) {
                return spec.defaultValue();
            }
            return null;
        }
        // case-insensitive fallback
        for (Map.Entry<String, Object> entry : params.values.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(placeholderName)) {
                return entry.getValue();
            }
        }
        throw new PlatformException(ErrorCode.INVALID_PARAMETER, "缺少 SQL 参数: " + placeholderName);
    }

    private static ParamSpec findSpec(List<ParamSpec> specs, String name) {
        for (ParamSpec spec : specs) {
            if (spec.name() != null && spec.name().equalsIgnoreCase(name)) {
                return spec;
            }
        }
        return null;
    }

    private static boolean isExpandableList(Object value) {
        if (value instanceof Collection<?>) {
            return true;
        }
        if (value.getClass().isArray()) {
            return true;
        }
        return value instanceof CharSequence cs && cs.toString().contains(",");
    }

    private static List<Object> expandListValues(Object value) {
        List<Object> list = new ArrayList<>();
        if (value instanceof Collection<?> collection) {
            for (Object item : collection) {
                if (!isEmptyValue(item)) {
                    list.add(item);
                }
            }
            return list;
        }
        if (value.getClass().isArray()) {
            int len = Array.getLength(value);
            for (int i = 0; i < len; i++) {
                Object item = Array.get(value, i);
                if (!isEmptyValue(item)) {
                    list.add(item);
                }
            }
            return list;
        }
        if (value instanceof CharSequence cs) {
            for (String part : cs.toString().split(",")) {
                String trimmed = part.trim();
                if (!trimmed.isEmpty()) {
                    list.add(trimmed);
                }
            }
            return list;
        }
        list.add(value);
        return list;
    }

    private static String joinCollection(Collection<?> items) {
        List<String> parts = new ArrayList<>();
        for (Object item : items) {
            if (item != null) {
                parts.add(String.valueOf(item));
            }
        }
        return String.join(",", parts);
    }

    private static boolean endsWithInOpenParen(StringBuilder out) {
        int i = out.length() - 1;
        while (i >= 0 && Character.isWhitespace(out.charAt(i))) {
            i--;
        }
        if (i < 0 || out.charAt(i) != '(') {
            return false;
        }
        i--;
        while (i >= 0 && Character.isWhitespace(out.charAt(i))) {
            i--;
        }
        int end = i;
        while (i >= 0 && isIdentifierPart(out.charAt(i))) {
            i--;
        }
        if (end < 0) {
            return false;
        }
        String word = out.substring(i + 1, end + 1);
        return "IN".equalsIgnoreCase(word);
    }

    private String appendCriteriaConditions(String sql, List<ParamSpec> specs, NormalizedParams params,
                                            List<Object> markers) {
        List<String> conditions = new ArrayList<>();
        for (ParamSpec spec : specs) {
            if (spec.criteriaLeft() == null || spec.criteriaLeft().isBlank()) {
                continue;
            }
            if (spec.calcMethod() == null || spec.calcMethod().isBlank()) {
                continue;
            }
            Object value = params.values.containsKey(spec.name())
                    ? params.values.get(spec.name())
                    : (spec.defaultValue() == null || spec.defaultValue().isBlank() ? null : spec.defaultValue());
            if (isEmptyValue(value)) {
                continue;
            }
            String left = spec.criteriaLeft().trim();
            if (!SqlSafetyValidator.isTableReference(left)) {
                throw new PlatformException(ErrorCode.SQL_SAFETY_REJECTED, "非法条件左值: " + left);
            }
            String calc = spec.calcMethod().trim().toUpperCase(Locale.ROOT);
            if (!ALLOWED_COMPARATORS.contains(calc)) {
                throw new PlatformException(ErrorCode.SQL_SAFETY_REJECTED, "非法比较方法: " + calc);
            }
            if ("IN".equals(calc)) {
                List<Object> items = expandListValues(value);
                if (items.isEmpty()) {
                    continue;
                }
                List<String> marks = new ArrayList<>();
                for (Object item : items) {
                    marks.add(marker(markers, item));
                }
                conditions.add(left + " IN (" + String.join(", ", marks) + ")");
            } else {
                conditions.add(left + " " + calc + " " + marker(markers, value));
            }
        }
        if (conditions.isEmpty()) {
            return sql;
        }
        return insertWhereCondition(sql, String.join(" AND ", conditions));
    }

    private static String marker(List<Object> values, Object value) {
        int idx = values.size();
        values.add(value);
        return "__JX_BIND_" + idx + "__";
    }

    private static String insertWhereCondition(String sql, String condition) {
        int whereIdx = findTopLevelKeyword(sql, "WHERE", 0);
        if (whereIdx >= 0) {
            int boundary = findNextTopLevelClause(sql, whereIdx + 5);
            if (boundary < 0) {
                return sql + " AND " + condition;
            }
            return sql.substring(0, boundary).stripTrailing() + " AND " + condition + " " + sql.substring(boundary);
        }
        int boundary = findNextTopLevelClause(sql, 0);
        if (boundary < 0) {
            return sql + " WHERE " + condition;
        }
        return sql.substring(0, boundary).stripTrailing() + " WHERE " + condition + " " + sql.substring(boundary);
    }

    private static int findNextTopLevelClause(String sql, int start) {
        String[] clauses = {"GROUP BY", "HAVING", "ORDER BY", "LIMIT", "OFFSET", "UNION", "SETTINGS", "FORMAT"};
        int earliest = -1;
        for (String clause : clauses) {
            int idx = findTopLevelKeyword(sql, clause, start);
            if (idx >= 0 && (earliest < 0 || idx < earliest)) {
                earliest = idx;
            }
        }
        return earliest;
    }

    private static int findTopLevelKeyword(String sql, String keyword, int start) {
        int depth = 0;
        int len = sql.length();
        int kwLen = keyword.length();
        for (int i = start; i < len; i++) {
            char c = sql.charAt(i);
            if (c == '\'' || c == '"' || c == '`') {
                i = skipQuoted(sql, i) - 1;
                continue;
            }
            if (c == '(') {
                depth++;
                continue;
            }
            if (c == ')') {
                depth = Math.max(0, depth - 1);
                continue;
            }
            if (depth != 0) {
                continue;
            }
            if (i + kwLen <= len && sql.regionMatches(true, i, keyword, 0, kwLen)) {
                boolean leftOk = i == 0 || (!isIdentifierPart(sql.charAt(i - 1)) && sql.charAt(i - 1) != '.');
                int end = i + kwLen;
                boolean rightOk = end >= len || !isIdentifierPart(sql.charAt(end));
                if (keyword.contains(" ")) {
                    // ensure whitespace flexibility between words
                    if (matchesSpacedKeyword(sql, i, keyword)) {
                        return i;
                    }
                } else if (leftOk && rightOk) {
                    return i;
                }
            }
        }
        return -1;
    }

    private static boolean matchesSpacedKeyword(String sql, int index, String keyword) {
        String[] words = keyword.split(" ");
        int pos = index;
        for (int w = 0; w < words.length; w++) {
            if (pos + words[w].length() > sql.length()
                    || !sql.regionMatches(true, pos, words[w], 0, words[w].length())) {
                return false;
            }
            boolean leftOk = pos == 0 || !isIdentifierPart(sql.charAt(pos - 1));
            int end = pos + words[w].length();
            boolean rightOk = end >= sql.length() || !isIdentifierPart(sql.charAt(end));
            if (w == 0 && !leftOk) {
                return false;
            }
            if (w == words.length - 1 && !rightOk) {
                return false;
            }
            pos = end;
            while (pos < sql.length() && Character.isWhitespace(sql.charAt(pos))) {
                pos++;
            }
            if (w < words.length - 1 && pos == end) {
                return false;
            }
        }
        return true;
    }

    private static int skipQuoted(String sql, int index) {
        char quote = sql.charAt(index);
        int i = index + 1;
        while (i < sql.length()) {
            char c = sql.charAt(i);
            if (c == quote) {
                if (i + 1 < sql.length() && sql.charAt(i + 1) == quote) {
                    i += 2;
                    continue;
                }
                return i + 1;
            }
            i++;
        }
        throw new PlatformException(ErrorCode.SQL_SAFETY_REJECTED, "SQL 引号未闭合");
    }

    private static int skipSpaces(String sql, int index) {
        int i = index;
        while (i < sql.length() && Character.isWhitespace(sql.charAt(i))) {
            i++;
        }
        return i;
    }

    private static boolean isIdentifierPart(char c) {
        return Character.isLetterOrDigit(c) || c == '_';
    }

    private record NormalizedParams(Map<String, Object> values, Set<String> sqlPrefixedNames) {
    }

    private record PlaceholderScan(String sql, List<Object> values) {
    }
}
