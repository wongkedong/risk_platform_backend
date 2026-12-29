package com.jxdatamid.plugin.dialect.clickhouse;

import com.jxdatamid.plugin.dialect.DialectJdbcSupport;
import com.jxdatamid.spi.dialect.DataSourceConfig;
import com.jxdatamid.spi.dialect.DataSourceDialectSpi;
import com.jxdatamid.spi.dialect.DataSourceType;
import com.jxdatamid.spi.model.TabularResult;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * ClickHouse dialect plugin with standard collapse write support (replacing writable_ck).
 */
public class ClickHouseDialectPlugin implements DataSourceDialectSpi {

    private static final long DEFAULT_MAX_ROWS = 10_000L;

    protected Connection openConnection(DataSourceConfig config) throws SQLException {
        return DialectJdbcSupport.open(config);
    }

    @Override
    public DataSourceType supportedType() {
        return DataSourceType.CLICKHOUSE;
    }

    @Override
    public ConnectionTestResult testConnection(DataSourceConfig config) {
        long start = System.nanoTime();
        try (Connection connection = openConnection(config);
             PreparedStatement ps = connection.prepareStatement("SELECT 1");
             ResultSet rs = ps.executeQuery()) {
            boolean reachable = rs.next();
            long latencyMs = (System.nanoTime() - start) / 1_000_000L;
            if (reachable) {
                return ConnectionTestResult.ok("CLICKHOUSE", latencyMs);
            }
            return ConnectionTestResult.failed("ClickHouse connection ping returned no row");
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
                    "ClickHouse metadata probe failed: " + DialectJdbcSupport.redact(ex.getMessage(), config.secretRef()), ex);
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
        String countSql = "SELECT count() FROM (" + baseSql + ") AS _jx_cnt";
        String pagedSql = DialectJdbcSupport.hasTopLevelLimit(baseSql)
                ? baseSql
                : baseSql + " LIMIT " + effectivePageSize + " OFFSET " + effectiveOffset;

        try (Connection connection = openConnection(config)) {
            long totalRows = queryCount(connection, countSql, namedParams);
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
            metrics.put("dialect", "CLICKHOUSE");
            metrics.put("elapsedMs", elapsedMs);
            metrics.put("offset", effectiveOffset);
            metrics.put("pageSize", effectivePageSize);
            metrics.put("maxRows", effectiveMaxRows);
            metrics.put("totalRows", totalRows);
            return new TabularResult(columns, rows, totalRows, totalRows > rows.size(), metrics);
        } catch (SQLException ex) {
            throw new IllegalStateException(
                    "ClickHouse query failed: " + DialectJdbcSupport.redact(ex.getMessage(), config.secretRef()), ex);
        }
    }

    private long queryCount(Connection connection, String countSql, Map<String, Object> namedParams) {
        try (PreparedStatement ps = connection.prepareStatement(countSql)) {
            DialectJdbcSupport.bindParameters(ps, namedParams);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getLong(1);
                }
            }
        } catch (SQLException ignored) {
            // best effort count
        }
        return -1L;
    }

    @Override
    public BatchWriteResult batchWrite(DataSourceConfig config, BatchWritePlan writePlan) {
        if (writePlan == null) {
            throw new IllegalArgumentException("writePlan must not be null");
        }
        if (writePlan.operation() == BatchWritePlan.WriteOperation.INSERT) {
            return directInsert(config, writePlan);
        }
        try (Connection connection = openConnection(config)) {
            ClickHouseCollapseWriter writer = new ClickHouseCollapseWriter(connection, config);
            return writer.write(writePlan);
        } catch (SQLException ex) {
            return BatchWriteResult.failure(DialectJdbcSupport.redact(ex.getMessage(), config.secretRef()));
        }
    }

    private BatchWriteResult directInsert(DataSourceConfig config, BatchWritePlan plan) {
        String target = plan.targetTable().trim();
        DialectJdbcSupport.validateTableIdentifier(target);
        List<String> columns = resolveColumns(plan);
        if (columns.isEmpty() || plan.rows().isEmpty()) {
            return BatchWriteResult.success(0, 0, 0);
        }
        StringBuilder sql = new StringBuilder("INSERT INTO ").append(target).append(" (");
        List<String> placeholders = new ArrayList<>();
        for (int i = 0; i < columns.size(); i++) {
            if (i > 0) {
                sql.append(", ");
            }
            sql.append(columns.get(i));
            placeholders.add("?");
        }
        sql.append(") VALUES (").append(String.join(", ", placeholders)).append(")");
        try (Connection connection = openConnection(config);
             PreparedStatement ps = connection.prepareStatement(sql.toString())) {
            int batchSize = plan.batchSize() > 0 ? plan.batchSize() : 10_000;
            int inBatch = 0;
            for (Map<String, Object> row : plan.rows()) {
                Map<String, Object> safeRow = row == null ? Map.of() : row;
                int index = 1;
                for (String column : columns) {
                    ps.setObject(index++, safeRow.get(column));
                }
                ps.addBatch();
                inBatch++;
                if (inBatch >= batchSize) {
                    ps.executeBatch();
                    inBatch = 0;
                }
            }
            if (inBatch > 0) {
                ps.executeBatch();
            }
            return BatchWriteResult.success(plan.rows().size(), 0L, 0L);
        } catch (SQLException ex) {
            return BatchWriteResult.failure(DialectJdbcSupport.redact(ex.getMessage(), config.secretRef()));
        }
    }

    private static List<String> resolveColumns(BatchWritePlan plan) {
        LinkedHashSet<String> columns = new LinkedHashSet<>();
        if (plan.columns() != null && !plan.columns().isEmpty()) {
            for (String column : plan.columns()) {
                if (column != null && !column.isBlank()) {
                    String trimmed = column.trim();
                    DialectJdbcSupport.validateColumnIdentifier(trimmed);
                    columns.add(trimmed);
                }
            }
            return List.copyOf(columns);
        }
        for (Map<String, Object> row : plan.rows()) {
            if (row != null) {
                for (String key : row.keySet()) {
                    if (key != null && !key.isBlank()) {
                        String trimmed = key.trim();
                        DialectJdbcSupport.validateColumnIdentifier(trimmed);
                        columns.add(trimmed);
                    }
                }
            }
        }
        return List.copyOf(columns);
    }
}
