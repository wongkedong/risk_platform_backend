package com.jxdatamid.plugin.dialect;

import com.jxdatamid.spi.dialect.DataSourceConfig;
import com.jxdatamid.spi.model.TabularResult;

import java.io.Reader;
import java.math.BigDecimal;
import java.sql.Blob;
import java.sql.Clob;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Shared JDBC helpers for built-in dialect plugins.
 */
public final class DialectJdbcSupport {

    private static final Pattern TABLE_IDENTIFIER =
            Pattern.compile("^[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)?$");
    private static final Pattern PASSWORD_IN_URL =
            Pattern.compile("(?i)(password|pwd)=([^&;\\s]+)");

    private DialectJdbcSupport() {
    }

    public static Connection open(DataSourceConfig config) throws SQLException {
        return DriverManager.getConnection(config.jdbcUrl(), config.username(), config.secretRef());
    }

    public static String redact(String message, String secret) {
        if (message == null) {
            return null;
        }
        String safe = message;
        if (secret != null && !secret.isEmpty()) {
            safe = safe.replace(secret, "***");
        }
        return PASSWORD_IN_URL.matcher(safe).replaceAll("$1=***");
    }

    public static String stripTrailingSemicolon(String sql) {
        if (sql == null) {
            return "";
        }
        String trimmed = sql.trim();
        while (trimmed.endsWith(";")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1).trim();
        }
        return trimmed;
    }

    public static void validateTableIdentifier(String table) {
        if (table == null || !TABLE_IDENTIFIER.matcher(table).matches()) {
            throw new IllegalArgumentException("invalid table identifier: " + table);
        }
    }

    public static void validateColumnIdentifier(String column) {
        if (column == null || !Pattern.matches("^[A-Za-z_][A-Za-z0-9_]*$", column)) {
            throw new IllegalArgumentException("invalid column identifier: " + column);
        }
    }

    public static boolean hasTopLevelLimit(String sql) {
        int depth = 0;
        int len = sql.length();
        for (int i = 0; i < len; i++) {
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
            if (depth == 0 && (c == 'l' || c == 'L') && sql.regionMatches(true, i, "LIMIT", 0, 5)) {
                boolean leftOk = i == 0 || !isWordPart(sql.charAt(i - 1));
                int end = i + 5;
                boolean rightOk = end >= len || !isWordPart(sql.charAt(end));
                if (leftOk && rightOk) {
                    return true;
                }
            }
        }
        return false;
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

    private static boolean isWordPart(char c) {
        return Character.isLetterOrDigit(c) || c == '_';
    }

    public static List<TabularResult.ColumnMeta> readColumnMeta(ResultSetMetaData meta) throws SQLException {
        int count = meta.getColumnCount();
        List<TabularResult.ColumnMeta> columns = new ArrayList<>(count);
        for (int i = 1; i <= count; i++) {
            final int idx = i;
            String label = safeLabel(meta, idx);
            String typeName = safeTypeName(meta, idx);
            String dbType = typeName;
            boolean nullable = safeNullable(meta, idx);
            Integer precision = safeInt(() -> meta.getPrecision(idx));
            Integer scale = safeInt(() -> meta.getScale(idx));
            Integer length = safeInt(() -> meta.getColumnDisplaySize(idx));
            columns.add(new TabularResult.ColumnMeta(label, label, dbType, nullable, precision, scale, length, null));
        }
        return columns;
    }

    private static String safeLabel(ResultSetMetaData meta, int index) {
        try {
            String label = meta.getColumnLabel(index);
            if (label != null && !label.isBlank()) {
                return label;
            }
        } catch (SQLException ignored) {
            // fall through
        }
        try {
            String name = meta.getColumnName(index);
            if (name != null && !name.isBlank()) {
                return name;
            }
        } catch (SQLException ignored) {
            // fall through
        }
        return "column_" + index;
    }

    private static String safeTypeName(ResultSetMetaData meta, int index) {
        try {
            String type = meta.getColumnTypeName(index);
            return type == null || type.isBlank() ? "UNKNOWN" : type;
        } catch (SQLException ex) {
            return "UNKNOWN";
        }
    }

    private static boolean safeNullable(ResultSetMetaData meta, int index) {
        try {
            return meta.isNullable(index) != ResultSetMetaData.columnNoNulls;
        } catch (SQLException ex) {
            return true;
        }
    }

    private interface IntSupplier {
        int get() throws SQLException;
    }

    private static Integer safeInt(IntSupplier supplier) {
        try {
            int value = supplier.get();
            return value < 0 ? null : value;
        } catch (SQLException ex) {
            return null;
        }
    }

    public static List<Map<String, Object>> readRows(ResultSet rs, List<TabularResult.ColumnMeta> columns, int maxRows)
            throws SQLException {
        List<Map<String, Object>> rows = new ArrayList<>();
        while (rows.size() < maxRows && rs.next()) {
            Map<String, Object> row = new LinkedHashMap<>();
            for (int i = 0; i < columns.size(); i++) {
                Object value = convertValue(rs.getObject(i + 1));
                row.put(columns.get(i).name(), value);
            }
            rows.add(row);
        }
        return rows;
    }

    public static Object convertValue(Object value) throws SQLException {
        if (value == null) {
            return null;
        }
        if (value instanceof Timestamp ts) {
            return ts.toLocalDateTime();
        }
        if (value instanceof java.sql.Date date) {
            return date.toLocalDate();
        }
        if (value instanceof Time time) {
            return time.toLocalTime();
        }
        if (value instanceof Clob clob) {
            try (Reader reader = clob.getCharacterStream()) {
                StringBuilder sb = new StringBuilder();
                char[] buffer = new char[1024];
                int read;
                while ((read = reader.read(buffer)) >= 0) {
                    sb.append(buffer, 0, read);
                }
                return sb.toString();
            } catch (java.io.IOException ex) {
                throw new SQLException("failed to read clob", ex);
            }
        }
        if (value instanceof Blob blob) {
            return blob.getBytes(1, (int) Math.min(blob.length(), Integer.MAX_VALUE));
        }
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        if (value instanceof LocalDate || value instanceof LocalDateTime || value instanceof LocalTime) {
            return value;
        }
        return value;
    }

    public static int bindParameters(PreparedStatement ps, Map<String, Object> namedParams) throws SQLException {
        if (namedParams == null || namedParams.isEmpty()) {
            return 0;
        }
        int index = 1;
        for (Object value : namedParams.values()) {
            if (value instanceof LocalDate date) {
                ps.setObject(index++, date);
            } else if (value instanceof LocalDateTime dateTime) {
                ps.setObject(index++, dateTime);
            } else if (value instanceof LocalTime time) {
                ps.setObject(index++, time);
            } else {
                ps.setObject(index++, value);
            }
        }
        return index - 1;
    }
}
