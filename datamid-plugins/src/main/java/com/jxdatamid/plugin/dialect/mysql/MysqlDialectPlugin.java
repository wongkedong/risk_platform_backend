package com.jxdatamid.plugin.dialect.mysql;

import com.jxdatamid.plugin.dialect.DialectJdbcSupport;
import com.jxdatamid.spi.dialect.DataSourceConfig;
import com.jxdatamid.spi.dialect.DataSourceDialectSpi;
import com.jxdatamid.spi.dialect.DataSourceType;
import com.jxdatamid.spi.model.TabularResult;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * MySQL 8.0 dialect plugin: read-only paged query, metadata probing and connectivity test.
 */
public class MysqlDialectPlugin implements DataSourceDialectSpi {

    private static final long DEFAULT_MAX_ROWS = 10_000L;

    protected Connection openConnection(DataSourceConfig config) throws SQLException {
        return DialectJdbcSupport.open(config);
    }

    @Override
    public DataSourceType supportedType() {
        return DataSourceType.MYSQL;
    }

    @Override
    public ConnectionTestResult testConnection(DataSourceConfig config) {
        long start = System.nanoTime();
        try (Connection connection = openConnection(config)) {
            boolean valid = connection.isValid(5);
            long latencyMs = (System.nanoTime() - start) / 1_000_000L;
            if (valid) {
                return ConnectionTestResult.ok("MYSQL", latencyMs);
            }
            return ConnectionTestResult.failed("MySQL connection is not valid");
        } catch (SQLException ex) {
            return ConnectionTestResult.failed(DialectJdbcSupport.redact(ex.getMessage(), config.secretRef()));
        }
    }

    @Override
    public List<TabularResult.ColumnMeta> probeMetadata(DataSourceConfig config, String probeSql) {
        String sql = DialectJdbcSupport.stripTrailingSemicolon(probeSql);
        if (sql.isBlank()) {
            throw new IllegalArgumentException("probe SQL must not be blank");
        }
        try (Connection connection = openConnection(config);
             PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setMaxRows(1);
            try (ResultSet rs = ps.executeQuery()) {
                return DialectJdbcSupport.readColumnMeta(rs.getMetaData());
            }
        } catch (SQLException ex) {
            throw new IllegalStateException(
                    "MySQL metadata probe failed: " + DialectJdbcSupport.redact(ex.getMessage(), config.secretRef()), ex);
        }
    }

    @Override
    public TabularResult queryReadOnly(DataSourceConfig config, String sql, Map<String, Object> namedParams,
                                       int offset, int pageSize, long maxRows) {
        long start = System.nanoTime();
        String baseSql = DialectJdbcSupport.stripTrailingSemicolon(sql);
        if (baseSql.isBlank()) {
            throw new IllegalArgumentException("SQL must not be blank");
        }
        long effectiveMaxRows = maxRows > 0 ? maxRows : DEFAULT_MAX_ROWS;
        int effectiveOffset = Math.max(offset, 0);
        int effectivePageSize = pageSize > 0 ? pageSize : (int) Math.min(effectiveMaxRows, Integer.MAX_VALUE);
        effectivePageSize = (int) Math.min(effectivePageSize, Math.min(effectiveMaxRows, Integer.MAX_VALUE));
        if (effectivePageSize <= 0) {
            effectivePageSize = 1;
        }

        String countSql = "SELECT COUNT(*) FROM (" + baseSql + ") AS _jx_cnt";
        String pagedSql = DialectJdbcSupport.hasTopLevelLimit(baseSql)
                ? baseSql
                : baseSql + " LIMIT " + effectivePageSize + " OFFSET " + effectiveOffset;

        try (Connection connection = openConnection(config)) {
            long totalRows = queryCount(connection, countSql, namedParams, config.secretRef());
            List<TabularResult.ColumnMeta> columns;
            List<Map<String, Object>> rows;
            try (PreparedStatement ps = connection.prepareStatement(pagedSql)) {
                DialectJdbcSupport.bindParameters(ps, namedParams);
                ps.setMaxRows(effectivePageSize);
                try (ResultSet rs = ps.executeQuery()) {
                    columns = DialectJdbcSupport.readColumnMeta(rs.getMetaData());
                    rows = DialectJdbcSupport.readRows(rs, columns, effectivePageSize);
                }
            }
            if (totalRows < 0) {
                totalRows = rows.size();
            }
            long elapsedMs = (System.nanoTime() - start) / 1_000_000L;
            Map<String, Object> metrics = new LinkedHashMap<>();
            metrics.put("dialect", "MYSQL");
            metrics.put("elapsedMs", elapsedMs);
            metrics.put("offset", effectiveOffset);
            metrics.put("pageSize", effectivePageSize);
            metrics.put("maxRows", effectiveMaxRows);
            metrics.put("totalRows", totalRows);
            boolean truncated = totalRows > rows.size();
            return new TabularResult(columns, rows, totalRows, truncated, metrics);
        } catch (SQLException ex) {
            throw new IllegalStateException(
                    "MySQL query failed: " + DialectJdbcSupport.redact(ex.getMessage(), config.secretRef()), ex);
        }
    }

    private long queryCount(Connection connection, String countSql, Map<String, Object> namedParams, String secret) {
        try (PreparedStatement ps = connection.prepareStatement(countSql)) {
            DialectJdbcSupport.bindParameters(ps, namedParams);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getLong(1);
                }
            }
        } catch (SQLException ignored) {
            // count query is best-effort (e.g. SQL with ORDER BY / dialect-specific constructs)
        }
        return -1L;
    }

    @Override
    public BatchWriteResult batchWrite(DataSourceConfig config, BatchWritePlan writePlan) {
        return BatchWriteResult.failure("MySQL batch write is not supported in Phase 1 Task 2 read-only baseline");
    }
}
