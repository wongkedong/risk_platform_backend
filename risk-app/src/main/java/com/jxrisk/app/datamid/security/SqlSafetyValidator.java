package com.jxrisk.app.datamid.security;

import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * SQL safety validator for dynamic model SQL: read-only statement guard,
 * multi-statement/comment interception, DDL/DML keyword interception,
 * optional table allowlist and dangerous parameter value rejection.
 */
@Component
public class SqlSafetyValidator {

    private static final Pattern FIRST_WORD = Pattern.compile("^\\s*([A-Za-z]+)");
    private static final Pattern BANNED_KEYWORDS = Pattern.compile(
            "(?i)\\b(DROP|ALTER|TRUNCATE|DELETE|UPDATE|INSERT|MERGE|REPLACE|CREATE|GRANT|REVOKE|CALL|EXEC|EXECUTE|ATTACH|DETACH|OPTIMIZE|RENAME|SHUTDOWN|KILL)\\b");
    private static final Pattern DANGEROUS_PARAM = Pattern.compile(
            "(?is)(--|;|/\\*|\\*/|\\u0000|\\bunion\\s+select\\b|\\bdrop\\s+table\\b|\\bdelete\\s+from\\b|\\binsert\\s+into\\b|\\bupdate\\s+[A-Za-z0-9_.]+\\s+set\\b|\\b(or|and)\\s+\\d+\\s*=\\s*\\d+|\\d+\\s*=\\s*\\d+)");
    private static final Pattern IDENTIFIER = Pattern.compile("^[A-Za-z_][A-Za-z0-9_]*$");
    private static final Pattern TABLE_REFERENCE = Pattern.compile("^[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)?$");

    private final Set<String> allowedTables;

    @Autowired
    public SqlSafetyValidator(@Value("${jxdatamid.sql.allowed-tables:}") String allowedTablesCsv) {
        this(parseAllowedTables(allowedTablesCsv));
    }

    public SqlSafetyValidator() {
        this(Set.of());
    }

    public SqlSafetyValidator(Collection<String> allowedTables) {
        Set<String> normalized = new LinkedHashSet<>();
        if (allowedTables != null) {
            for (String table : allowedTables) {
                if (table != null && !table.isBlank()) {
                    normalized.add(table.trim().toLowerCase(Locale.ROOT));
                }
            }
        }
        this.allowedTables = Set.copyOf(normalized);
    }

    private static Collection<String> parseAllowedTables(String csv) {
        if (csv == null || csv.isBlank()) {
            return Set.of();
        }
        List<String> values = new ArrayList<>();
        for (String part : csv.split(",")) {
            if (!part.isBlank()) {
                values.add(part.trim());
            }
        }
        return values;
    }

    /**
     * Validates a read-only SQL statement using the configured table allowlist.
     *
     * @return the normalized SQL (trailing semicolon stripped)
     * @throws PlatformException code 20002 when rejected
     */
    public String validateReadOnlySql(String sql) {
        return validateReadOnlySql(sql, allowedTables);
    }

    /**
     * Validates a read-only SQL statement against an explicit table allowlist.
     */
    public String validateReadOnlySql(String sql, Collection<String> tableAllowList) {
        if (sql == null || sql.isBlank()) {
            throw reject("SQL 不能为空");
        }
        String trimmed = sql.trim();
        String withoutTrailingSemicolon = stripSingleTrailingSemicolon(trimmed);
        String stripped = stripQuotedContent(withoutTrailingSemicolon);

        if (containsSqlComment(withoutTrailingSemicolon)) {
            throw reject("SQL 不允许包含注释");
        }
        if (stripped.indexOf(';') >= 0) {
            throw reject("SQL 不允许包含多语句堆叠");
        }

        Matcher first = FIRST_WORD.matcher(withoutTrailingSemicolon);
        if (!first.find()) {
            throw reject("SQL 语句非法");
        }
        String head = first.group(1).toUpperCase(Locale.ROOT);
        if (!"SELECT".equals(head) && !"WITH".equals(head)) {
            throw reject("仅允许 SELECT/WITH 只读查询");
        }
        Matcher banned = BANNED_KEYWORDS.matcher(stripped);
        if (banned.find()) {
            throw reject("SQL 包含禁止的 DDL/DML 关键字: " + banned.group(1));
        }

        Set<String> allow = normalizeAllowList(tableAllowList);
        if (!allow.isEmpty()) {
            for (String table : extractReferencedTables(withoutTrailingSemicolon)) {
                String normalized = table.toLowerCase(Locale.ROOT);
                if (!allow.contains(normalized) && !allow.contains(shortName(normalized))) {
                    throw reject("表不在白名单内: " + table);
                }
            }
        }
        return withoutTrailingSemicolon;
    }

    /**
     * Validates an SQL parameter value (including collections/arrays/maps recursively).
     *
     * @throws PlatformException code 20002 when a dangerous value is detected
     */
    public void validateParameterValue(String name, Object value) {
        if (value == null) {
            return;
        }
        if (value instanceof CharSequence text) {
            String s = text.toString();
            if (DANGEROUS_PARAM.matcher(s).find()) {
                throw reject("参数值包含疑似 SQL 注入内容: " + (name == null ? "?" : name));
            }
            return;
        }
        if (value instanceof Collection<?> collection) {
            for (Object item : collection) {
                validateParameterValue(name, item);
            }
            return;
        }
        if (value.getClass().isArray()) {
            int length = Array.getLength(value);
            for (int i = 0; i < length; i++) {
                validateParameterValue(name, Array.get(value, i));
            }
            return;
        }
        if (value instanceof java.util.Map<?, ?> map) {
            for (Object item : map.values()) {
                validateParameterValue(name, item);
            }
        }
    }

    public static boolean isSimpleIdentifier(String identifier) {
        return identifier != null && IDENTIFIER.matcher(identifier).matches();
    }

    public static boolean isTableReference(String table) {
        return table != null && TABLE_REFERENCE.matcher(table).matches();
    }

    private static Set<String> normalizeAllowList(Collection<String> tables) {
        if (tables == null || tables.isEmpty()) {
            return Set.of();
        }
        Set<String> normalized = new LinkedHashSet<>();
        for (String table : tables) {
            if (table != null && !table.isBlank()) {
                normalized.add(table.trim().toLowerCase(Locale.ROOT));
            }
        }
        return normalized;
    }

    private static String shortName(String table) {
        int dot = table.lastIndexOf('.');
        return dot >= 0 ? table.substring(dot + 1) : table;
    }

    private static String stripSingleTrailingSemicolon(String sql) {
        String candidate = sql.trim();
        if (!candidate.endsWith(";")) {
            return candidate;
        }
        // only a single trailing semicolon is tolerated; count raw semicolons outside quotes
        String without = candidate.substring(0, candidate.length() - 1).trim();
        String quotedStripped = stripQuotedContent(without);
        if (quotedStripped.indexOf(';') >= 0) {
            throw reject("SQL 不允许包含多语句堆叠");
        }
        return without;
    }

    /**
     * Replaces the content of single/double/backtick quoted literals/identifiers with spaces.
     */
    static String stripQuotedContent(String sql) {
        StringBuilder out = new StringBuilder(sql.length());
        char quote = 0;
        for (int i = 0; i < sql.length(); i++) {
            char c = sql.charAt(i);
            if (quote != 0) {
                if (c == quote) {
                    if (i + 1 < sql.length() && sql.charAt(i + 1) == quote) {
                        out.append(' ').append(' ');
                        i++;
                        continue;
                    }
                    quote = 0;
                    out.append(c);
                } else {
                    out.append(c == '\n' || c == '\r' ? c : ' ');
                }
                continue;
            }
            if (c == '\'' || c == '"' || c == '`') {
                quote = c;
                out.append(c);
            } else {
                out.append(c);
            }
        }
        if (quote != 0) {
            throw reject("SQL 引号未闭合");
        }
        return out.toString();
    }

    private static boolean containsSqlComment(String sql) {
        String stripped = stripQuotedContent(sql);
        return stripped.contains("--") || stripped.contains("/*") || stripped.contains("*/")
                || stripped.contains("#");
    }

    /**
     * Extracts table references after FROM/JOIN/comma lists at any nesting depth.
     */
    static List<String> extractReferencedTables(String sql) {
        List<String> tables = new ArrayList<>();
        String stripped = stripQuotedContent(sql);
        // Use original sql to preserve backticked or schema-prefixed table names; scan tokens
        int len = sql.length();
        int i = 0;
        while (i < len) {
            char c = sql.charAt(i);
            if (c == '\'' || c == '"' || c == '`') {
                i = skipQuoted(sql, i);
                continue;
            }
            if (isWordStart(c)) {
                int start = i;
                while (i < len && isWordPart(sql.charAt(i))) {
                    i++;
                }
                String word = sql.substring(start, i).toUpperCase(Locale.ROOT);
                if ("FROM".equals(word) || "JOIN".equals(word)) {
                    i = readTableList(sql, i, "JOIN".equals(word), tables);
                }
                continue;
            }
            i++;
        }
        return tables;
    }

    private static int readTableList(String sql, int index, boolean singleTable, List<String> tables) {
        int i = skipWhitespace(sql, index);
        while (i < sql.length()) {
            char c = sql.charAt(i);
            if (c == '(') {
                // derived table/subquery: let outer scan pick nested FROM/JOIN
                return i;
            }
            if (c == '\'' || c == '"' || c == '`') {
                break;
            }
            int start = i;
            while (i < sql.length()) {
                char ch = sql.charAt(i);
                if (isWordPart(ch) || ch == '.' || ch == '`' || ch == '"') {
                    i++;
                } else {
                    break;
                }
            }
            String token = sql.substring(start, i).replace("`", "").replace("\"", "").trim();
            if (token.isEmpty()) {
                break;
            }
            if (!isReservedFollowWord(token)) {
                tables.add(token);
            } else {
                return start;
            }
            i = skipWhitespace(sql, i);
            if (singleTable) {
                return i;
            }
            if (i < sql.length() && sql.charAt(i) == ',') {
                i = skipWhitespace(sql, i + 1);
                continue;
            }
            return i;
        }
        return i;
    }

    private static boolean isReservedFollowWord(String token) {
        String upper = token.toUpperCase(Locale.ROOT);
        return Arrays.asList("WHERE", "GROUP", "ORDER", "HAVING", "LIMIT", "OFFSET", "UNION",
                "JOIN", "LEFT", "RIGHT", "INNER", "OUTER", "FULL", "CROSS", "ON", "USING",
                "SET", "VALUES", "SELECT", "FROM", "WINDOW", "QUALIFY", "SETTINGS", "FORMAT").contains(upper);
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
        return i;
    }

    private static int skipWhitespace(String sql, int index) {
        int i = index;
        while (i < sql.length() && Character.isWhitespace(sql.charAt(i))) {
            i++;
        }
        return i;
    }

    private static boolean isWordStart(char c) {
        return Character.isLetter(c) || c == '_';
    }

    private static boolean isWordPart(char c) {
        return Character.isLetterOrDigit(c) || c == '_';
    }

    private static PlatformException reject(String detail) {
        return new PlatformException(ErrorCode.SQL_SAFETY_REJECTED, detail);
    }
}
