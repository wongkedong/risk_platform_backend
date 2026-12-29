package com.jxdatamid.plugin.etl.sample;

import com.jxdatamid.spi.etl.EtlReaderSpi;
import com.jxdatamid.spi.model.DataRecord;
import com.jxdatamid.spi.model.TabularResult;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Chunked JDBC reader plugin for sample A (MySQL-style source -> ClickHouse target).
 * Reads at most {@code chunkSize} rows per call using {@code LIMIT ? OFFSET ?}; never loads the
 * full table into heap.
 */
public class JdbcChunkReaderPlugin implements EtlReaderSpi {

    public static final String READER_ID = "jdbc-chunk-reader";
    public static final int DEFAULT_CHUNK_SIZE = 10_000;

    private static final Pattern SQL_QUERY = Pattern.compile("(?is)^\\s*(select|with)\\b.*");
    private static final Pattern TABLE_NAME = Pattern.compile("^[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)?$");

    @Override
    public String readerId() {
        return READER_ID;
    }

    @Override
    public ReadResult readChunk(ReadRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("read request must not be null");
        }
        Map<String, Object> options = request.options() == null ? Map.of() : request.options();
        String baseSql = resolveSql(request.sourceRef(), options);
        int chunkSize = request.chunkSize() > 0 ? request.chunkSize() : DEFAULT_CHUNK_SIZE;
        long offset = Math.max(0L, request.offset());
        long maxRecords = request.maxRecords() > 0 ? request.maxRecords() : Long.MAX_VALUE;
        long remaining = maxRecords - offset;
        if (remaining <= 0) {
            return new ReadResult(List.of(), List.of(), offset, false, 0L, List.of());
        }
        int limit = (int) Math.min(chunkSize, remaining);

        try (ConnectionHandle handle = openConnection(request, options)) {
            Connection connection = handle.connection();
            long totalRows = queryTotal(connection, baseSql);
            String pagedSql = "SELECT * FROM (" + baseSql + ") AS _jx_src LIMIT ? OFFSET ?";
            try (PreparedStatement ps = connection.prepareStatement(pagedSql)) {
                ps.setInt(1, limit);
                ps.setLong(2, offset);
                ps.setMaxRows(limit);
                try (ResultSet rs = ps.executeQuery()) {
                    ResultSetMetaData meta = rs.getMetaData();
                    List<TabularResult.ColumnMeta> columns = readColumns(meta);
                    List<DataRecord> records = new ArrayList<>();
                    int rowIndex = 0;
                    while (rs.next() && records.size() < limit) {
                        Map<String, Object> values = new LinkedHashMap<>();
                        int columnCount = meta.getColumnCount();
                        for (int i = 1; i <= columnCount; i++) {
                            String label = meta.getColumnLabel(i);
                            values.put(label, rs.getObject(i));
                        }
                        records.add(new DataRecord(offset + rowIndex, values));
                        rowIndex++;
                    }
                    boolean hasMore = records.size() == limit
                            && (maxRecords == Long.MAX_VALUE || offset + records.size() < maxRecords);
                    return new ReadResult(columns, records, offset, hasMore, totalRows, List.of());
                }
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("ETL_READ_FAILED(30001): failed to read chunk: " + ex.getMessage(), ex);
        }
    }

    private static List<TabularResult.ColumnMeta> readColumns(ResultSetMetaData meta) throws SQLException {
        List<TabularResult.ColumnMeta> columns = new ArrayList<>();
        int count = meta.getColumnCount();
        for (int i = 1; i <= count; i++) {
            String name = meta.getColumnLabel(i);
            if (name == null || name.isBlank()) {
                name = meta.getColumnName(i);
            }
            Integer precision = null;
            Integer scale = null;
            Integer length = null;
            try {
                precision = meta.getPrecision(i);
                scale = meta.getScale(i);
                length = meta.getColumnDisplaySize(i);
            } catch (SQLException ignored) {
                // optional metadata
            }
            columns.add(new TabularResult.ColumnMeta(
                    name, name, meta.getColumnTypeName(i),
                    meta.isNullable(i) != ResultSetMetaData.columnNoNulls,
                    precision, scale, length, null));
        }
        return columns;
    }

    private static long queryTotal(Connection connection, String baseSql) {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT COUNT(*) FROM (" + baseSql + ") AS _jx_cnt");
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                return rs.getLong(1);
            }
        } catch (SQLException ignored) {
            // best effort count
        }
        return -1L;
    }

    private static String resolveSql(String sourceRef, Map<String, Object> options) {
        Object sqlOption = options.get("sql");
        if (sqlOption instanceof String sql && !sql.isBlank()) {
            return stripTrailingSemicolon(sql);
        }
        if (sourceRef == null || sourceRef.isBlank()) {
            throw new IllegalArgumentException("ETL_READ_FAILED(30001): sourceRef or options.sql is required");
        }
        String trimmed = sourceRef.trim();
        if (SQL_QUERY.matcher(trimmed).matches()) {
            return stripTrailingSemicolon(trimmed);
        }
        if (TABLE_NAME.matcher(trimmed).matches()) {
            return "SELECT * FROM " + trimmed;
        }
        throw new IllegalArgumentException("ETL_READ_FAILED(30001): invalid sourceRef " + sourceRef);
    }

    private static String stripTrailingSemicolon(String sql) {
        String value = sql.trim();
        while (value.endsWith(";")) {
            value = value.substring(0, value.length() - 1).trim();
        }
        return value;
    }

    private ConnectionHandle openConnection(ReadRequest request, Map<String, Object> options) throws SQLException {
        Object connectionOption = options.get("connection");
        if (connectionOption instanceof Connection connection) {
            return new ConnectionHandle(connection, false);
        }
        Object dataSourceOption = options.get("dataSource");
        if (dataSourceOption instanceof DataSource dataSource) {
            return new ConnectionHandle(dataSource.getConnection(), true);
        }
        String url = firstNonBlank(
                options.get("jdbcUrl"),
                options.get("url"),
                "jdbc:".equals(request.sourceRef()) ? null : request.sourceRef());
        if (url == null || !url.startsWith("jdbc:")) {
            throw new IllegalStateException(
                    "ETL_READ_FAILED(30001): no JDBC connection/dataSource/jdbcUrl supplied in options");
        }
        String username = options.get("username") == null ? null : String.valueOf(options.get("username"));
        String password = options.get("password") == null ? null : String.valueOf(options.get("password"));
        return new ConnectionHandle(DriverManager.getConnection(url, username, password), true);
    }

    private static String firstNonBlank(Object... values) {
        for (Object value : values) {
            if (value instanceof String text && !text.isBlank()) {
                return text.trim();
            }
        }
        return null;
    }

    private static final class ConnectionHandle implements AutoCloseable {

        private final Connection connection;
        private final boolean owned;

        private ConnectionHandle(Connection connection, boolean owned) {
            this.connection = connection;
            this.owned = owned;
        }

        private Connection connection() {
            return connection;
        }

        @Override
        public void close() throws SQLException {
            if (owned && connection != null) {
                connection.close();
            }
        }
    }
}
