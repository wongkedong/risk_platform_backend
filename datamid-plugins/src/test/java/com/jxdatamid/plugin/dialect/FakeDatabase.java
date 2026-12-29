package com.jxdatamid.plugin.dialect;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Lightweight fake JDBC infrastructure (dynamic proxies) for dialect plugin unit tests.
 * Supports recording SQL statements, prepared statements, bound parameters and batches.
 */
public class FakeDatabase {

    public record Column(String name, String typeName) {
    }

    public record ResultSetData(List<Column> columns, List<List<Object>> rows) {
        public static ResultSetData empty(List<Column> columns) {
            return new ResultSetData(columns, List.of());
        }
    }

    @FunctionalInterface
    public interface QueryHandler {
        ResultSetData handle(String sql, List<Object> params) throws SQLException;
    }

    public final List<String> executedStatements = Collections.synchronizedList(new ArrayList<>());
    public final List<String> preparedSqls = Collections.synchronizedList(new ArrayList<>());
    public final List<List<Object>> boundParameters = Collections.synchronizedList(new ArrayList<>());
    public final List<List<Object>> executedBatches = Collections.synchronizedList(new ArrayList<>());
    private volatile boolean valid = true;
    private volatile Predicate<String> failingSql = sql -> false;
    private volatile QueryHandler queryHandler = (sql, params) -> ResultSetData.empty(List.of());
    private volatile Function<String, Integer> updateHandler = sql -> 0;

    public FakeDatabase valid(boolean value) {
        this.valid = value;
        return this;
    }

    public FakeDatabase failingSql(Predicate<String> predicate) {
        this.failingSql = predicate;
        return this;
    }

    public FakeDatabase queryHandler(QueryHandler handler) {
        this.queryHandler = handler;
        return this;
    }

    public FakeDatabase updateHandler(Function<String, Integer> handler) {
        this.updateHandler = handler;
        return this;
    }

    public Connection connection() {
        return (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("prepareStatement".equals(name)) {
                        String sql = String.valueOf(args[0]);
                        preparedSqls.add(sql);
                        return preparedStatement(sql);
                    }
                    if ("createStatement".equals(name)) {
                        return statement();
                    }
                    if ("isValid".equals(name)) {
                        return valid;
                    }
                    if ("close".equals(name)) {
                        return null;
                    }
                    if ("toString".equals(name)) {
                        return "FakeConnection";
                    }
                    return defaultValue(method.getReturnType());
                });
    }

    private Statement statement() {
        return (Statement) Proxy.newProxyInstance(
                Statement.class.getClassLoader(),
                new Class<?>[]{Statement.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("execute".equals(name) && args != null && args.length == 1) {
                        String sql = String.valueOf(args[0]);
                        if (failingSql.test(sql)) {
                            throw new SQLException("simulated failure: " + sql);
                        }
                        executedStatements.add(sql);
                        return true;
                    }
                    if ("executeQuery".equals(name) && args != null && args.length == 1) {
                        String sql = String.valueOf(args[0]);
                        executedStatements.add(sql);
                        if (failingSql.test(sql)) {
                            throw new SQLException("simulated failure: " + sql);
                        }
                        return resultSet(queryHandler.handle(sql, List.of()));
                    }
                    if ("close".equals(name)) {
                        return null;
                    }
                    if ("toString".equals(name)) {
                        return "FakeStatement";
                    }
                    return defaultValue(method.getReturnType());
                });
    }

    private PreparedStatement preparedStatement(String sql) {
        Map<Integer, Object> current = new LinkedHashMap<>();
        List<List<Object>> pendingBatch = new ArrayList<>();
        InvocationHandler handler = (proxy, method, args) -> {
            String name = method.getName();
            if (name.startsWith("set") && args != null && args.length == 2 && args[0] instanceof Integer index) {
                current.put(index, args[1]);
                return null;
            }
            if ("addBatch".equals(name)) {
                pendingBatch.add(orderedParams(current));
                return null;
            }
            if ("executeBatch".equals(name)) {
                executedBatches.addAll(pendingBatch);
                pendingBatch.clear();
                return new int[0];
            }
            if ("executeQuery".equals(name)) {
                if (failingSql.test(sql)) {
                    throw new SQLException("simulated failure: " + sql);
                }
                List<Object> params = orderedParams(current);
                boundParameters.add(params);
                return resultSet(queryHandler.handle(sql, params));
            }
            if ("execute".equals(name)) {
                if (failingSql.test(sql)) {
                    throw new SQLException("simulated failure: " + sql);
                }
                executedStatements.add(sql);
                return true;
            }
            if ("executeUpdate".equals(name)) {
                executedStatements.add(sql);
                return updateHandler.apply(sql);
            }
            if ("close".equals(name)) {
                return null;
            }
            if ("toString".equals(name)) {
                return "FakePreparedStatement[" + sql + "]";
            }
            return defaultValue(method.getReturnType());
        };
        return (PreparedStatement) Proxy.newProxyInstance(
                PreparedStatement.class.getClassLoader(),
                new Class<?>[]{PreparedStatement.class},
                handler);
    }

    private static List<Object> orderedParams(Map<Integer, Object> map) {
        List<Object> params = new ArrayList<>();
        for (Object value : map.values()) {
            params.add(value);
        }
        return params;
    }

    private static ResultSet resultSet(ResultSetData data) {
        List<Column> columns = data.columns();
        List<List<Object>> rows = data.rows();
        int[] cursor = {0};
        ResultSetMetaData meta = resultSetMetaData(columns);
        return (ResultSet) Proxy.newProxyInstance(
                ResultSet.class.getClassLoader(),
                new Class<?>[]{ResultSet.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("next".equals(name)) {
                        cursor[0]++;
                        return cursor[0] <= rows.size();
                    }
                    if ("getMetaData".equals(name)) {
                        return meta;
                    }
                    if (name.startsWith("get") && args != null && args.length == 1) {
                        List<Object> row = rows.get(cursor[0] - 1);
                        if (args[0] instanceof Integer idx) {
                            return convert(method.getReturnType(), row.get(idx - 1));
                        }
                        if (args[0] instanceof String label) {
                            int columnIndex = indexOf(columns, label);
                            if (columnIndex < 0) {
                                return null;
                            }
                            return convert(method.getReturnType(), row.get(columnIndex));
                        }
                    }
                    if ("wasNull".equals(name)) {
                        return false;
                    }
                    if ("close".equals(name)) {
                        return null;
                    }
                    if ("toString".equals(name)) {
                        return "FakeResultSet";
                    }
                    return defaultValue(method.getReturnType());
                });
    }

    private static ResultSetMetaData resultSetMetaData(List<Column> columns) {
        return (ResultSetMetaData) Proxy.newProxyInstance(
                ResultSetMetaData.class.getClassLoader(),
                new Class<?>[]{ResultSetMetaData.class},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("getColumnCount".equals(name)) {
                        return columns.size();
                    }
                    if (args != null && args.length == 1 && args[0] instanceof Integer idx) {
                        if (idx < 1 || idx > columns.size()) {
                            throw new SQLException("invalid column index " + idx);
                        }
                        Column column = columns.get(idx - 1);
                        if ("getColumnLabel".equals(name) || "getColumnName".equals(name)) {
                            return column.name();
                        }
                        if ("getColumnTypeName".equals(name)) {
                            return column.typeName();
                        }
                        if ("isNullable".equals(name)) {
                            return ResultSetMetaData.columnNullable;
                        }
                        if ("getPrecision".equals(name)) {
                            return 18;
                        }
                        if ("getScale".equals(name)) {
                            return 6;
                        }
                        if ("getColumnDisplaySize".equals(name)) {
                            return 64;
                        }
                    }
                    if ("toString".equals(name)) {
                        return "FakeResultSetMetaData";
                    }
                    return defaultValue(method.getReturnType());
                });
    }

    private static int indexOf(List<Column> columns, String label) {
        for (int i = 0; i < columns.size(); i++) {
            if (columns.get(i).name().equalsIgnoreCase(label)) {
                return i;
            }
        }
        return -1;
    }

    private static Object convert(Class<?> returnType, Object value) {
        if (value == null) {
            return null;
        }
        if (returnType == String.class) {
            return String.valueOf(value);
        }
        if (returnType == long.class || returnType == Long.class) {
            return value instanceof Number n ? n.longValue() : Long.parseLong(String.valueOf(value));
        }
        if (returnType == int.class || returnType == Integer.class) {
            return value instanceof Number n ? n.intValue() : Integer.parseInt(String.valueOf(value));
        }
        if (returnType == boolean.class || returnType == Boolean.class) {
            return value instanceof Boolean b ? b : Boolean.parseBoolean(String.valueOf(value));
        }
        return value;
    }

    private static Object defaultValue(Class<?> type) {
        if (type == void.class) {
            return null;
        }
        if (type == boolean.class) {
            return false;
        }
        if (type == int.class) {
            return 0;
        }
        if (type == long.class) {
            return 0L;
        }
        if (type == short.class) {
            return (short) 0;
        }
        if (type == byte.class) {
            return (byte) 0;
        }
        if (type == double.class) {
            return 0d;
        }
        if (type == float.class) {
            return 0f;
        }
        if (type == char.class) {
            return '\0';
        }
        return null;
    }

    public static ResultSetData rows(List<Column> columns, List<List<Object>> rows) {
        return new ResultSetData(columns, rows);
    }

    public static List<Column> columns(Column... cols) {
        return List.of(cols);
    }

    public static Map<String, Object> row(String key, Object value) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put(key, value);
        return row;
    }
}
