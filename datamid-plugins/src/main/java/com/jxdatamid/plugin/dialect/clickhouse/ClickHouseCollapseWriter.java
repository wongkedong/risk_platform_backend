package com.jxdatamid.plugin.dialect.clickhouse;

import com.jxdatamid.plugin.dialect.DialectJdbcSupport;
import com.jxdatamid.spi.dialect.DataSourceConfig;
import com.jxdatamid.spi.dialect.DataSourceDialectSpi;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * Standard ClickHouse collapse writer replacing the legacy writable_ck implementation.
 * Flow for update/delete on a CollapsingMergeTree(_sign) table:
 * <ol>
 *     <li>probe {@code system.tables} for engine_full / partition_key (and system.columns);</li>
 *     <li>create temp table {@code {table}_tmp_{timestamp}_{rand}};</li>
 *     <li>batch write new rows into the temp table;</li>
 *     <li>insert matching old rows with {@code _sign = -1} into the target table;</li>
 *     <li>{@code INSERT INTO target SELECT * FROM tmp};</li>
 *     <li>OPTIMIZE TABLE ... FINAL (or per affected partition when partition_key is present);</li>
 *     <li>finally always {@code DROP TABLE IF EXISTS tmp}.</li>
 * </ol>
 */
public class ClickHouseCollapseWriter {

    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");
    private static final Pattern CLUSTER_NAME = Pattern.compile("^[A-Za-z_][A-Za-z0-9_-]*$");

    private final Connection connection;
    private final DataSourceConfig config;
    private final Supplier<String> suffixSupplier;

    public ClickHouseCollapseWriter(Connection connection, DataSourceConfig config) {
        this(connection, config, () -> LocalDateTime.now().format(TS) + UUID.randomUUID().toString().replace("-", "").substring(0, 8));
    }

    ClickHouseCollapseWriter(Connection connection, DataSourceConfig config, Supplier<String> suffixSupplier) {
        this.connection = connection;
        this.config = config;
        this.suffixSupplier = suffixSupplier;
    }

    public DataSourceDialectSpi.BatchWriteResult write(DataSourceDialectSpi.BatchWritePlan plan) {
        if (plan == null) {
            throw new IllegalArgumentException("writePlan must not be null");
        }
        String target = plan.targetTable().trim();
        DialectJdbcSupport.validateTableIdentifier(target);
        List<String> keyColumns = plan.keyColumns();
        for (String key : keyColumns) {
            DialectJdbcSupport.validateColumnIdentifier(key);
        }
        List<String> planColumns = columnsOf(plan);
        String tmpTable = target + "_tmp_" + suffixSupplier.get();
        DialectJdbcSupport.validateTableIdentifier(tmpTable);

        TableMeta tableMeta = new TableMeta("", "");
        boolean hasSign = true;
        List<String> targetColumns = List.of();
        String errorMessage = null;
        String onCluster = "";
        long matchedRows = 0L;
        long insertedRows = 0L;
        boolean success = false;

        try {
            tableMeta = loadTableMeta(target);
            List<String> allTargetColumns = loadTargetColumns(target);
            hasSign = allTargetColumns.isEmpty()
                    ? (tableMeta.engineFull().isEmpty() || tableMeta.engineFull().contains("Collapsing"))
                    : allTargetColumns.contains("_sign");
            targetColumns = new ArrayList<>();
            for (String column : allTargetColumns) {
                if (!"_sign".equalsIgnoreCase(column)) {
                    targetColumns.add(column);
                }
            }
            if (targetColumns.isEmpty()) {
                for (String column : planColumns) {
                    if (!"_sign".equalsIgnoreCase(column) && !targetColumns.contains(column)) {
                        targetColumns.add(column);
                    }
                }
            }
            for (String column : targetColumns) {
                DialectJdbcSupport.validateColumnIdentifier(column);
            }
            if (!hasSign && (plan.operation() == DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPDATE
                    || plan.operation() == DataSourceDialectSpi.BatchWritePlan.WriteOperation.DELETE
                    || plan.operation() == DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPSERT)) {
                throw new SQLException("target table does not have _sign column for collapse write: " + target);
            }

            boolean clusterEnabled = isClusterEnabled();
            String clusterName = clusterName();
            boolean useCluster = clusterEnabled && tableMeta.engineFull().contains("Replicated") && clusterName != null;
            onCluster = useCluster ? " ON CLUSTER " + clusterName : "";

            execute("CREATE TABLE " + tmpTable + onCluster + " AS " + target);

            List<String> tempInsertColumns = new ArrayList<>(planColumns);
            if (hasSign && tempInsertColumns.stream().noneMatch("_sign"::equalsIgnoreCase)) {
                tempInsertColumns.add("_sign");
            }
            if (!plan.rows().isEmpty()) {
                batchInsertTemp(tmpTable, tempInsertColumns, plan.rows(), hasSign, plan.batchSize());
            }

            DataSourceDialectSpi.BatchWritePlan.WriteOperation operation = plan.operation();
            if (operation == DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPDATE
                    || operation == DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPSERT
                    || operation == DataSourceDialectSpi.BatchWritePlan.WriteOperation.DELETE) {
                matchedRows = cancelOldRows(target, tmpTable, targetColumns, keyColumns, hasSign);
            }

            if (operation != DataSourceDialectSpi.BatchWritePlan.WriteOperation.DELETE) {
                execute("INSERT INTO " + target + " SELECT * FROM " + tmpTable);
                insertedRows = plan.rows().size();
            }

            if (useCluster) {
                execute("SYSTEM SYNC REPLICA " + target);
            }

            optimize(target, tmpTable, tableMeta.partitionKey());
            success = true;

            long updated = operation == DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPDATE
                    || operation == DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPSERT ? matchedRows : 0L;
            long deleted = operation == DataSourceDialectSpi.BatchWritePlan.WriteOperation.DELETE ? matchedRows : 0L;
            return new DataSourceDialectSpi.BatchWriteResult(
                    updated + deleted + insertedRows, insertedRows, updated, deleted, true, null);
        } catch (SQLException | RuntimeException ex) {
            errorMessage = DialectJdbcSupport.redact(ex.getMessage(), config == null ? null : config.secretRef());
            return DataSourceDialectSpi.BatchWriteResult.failure(errorMessage);
        } finally {
            try {
                execute("DROP TABLE IF EXISTS " + tmpTable + onCluster);
            } catch (SQLException | RuntimeException ignored) {
                // forced cleanup must not mask main failure; best effort drop
            }
        }
    }

    private static List<String> columnsOf(DataSourceDialectSpi.BatchWritePlan plan) {
        LinkedHashSet<String> columns = new LinkedHashSet<>();
        if (plan.columns() != null) {
            for (String column : plan.columns()) {
                if (column != null && !column.isBlank()) {
                    String trimmed = column.trim();
                    DialectJdbcSupport.validateColumnIdentifier(trimmed);
                    columns.add(trimmed);
                }
            }
        }
        if (columns.isEmpty() && plan.rows() != null) {
            for (Map<String, Object> row : plan.rows()) {
                if (row != null) {
                    for (String key : row.keySet()) {
                        if (key != null && !key.isBlank() && !"_sign".equalsIgnoreCase(key)) {
                            String trimmed = key.trim();
                            DialectJdbcSupport.validateColumnIdentifier(trimmed);
                            columns.add(trimmed);
                        }
                    }
                }
            }
        }
        if (columns.isEmpty() && plan.keyColumns() != null) {
            for (String key : plan.keyColumns()) {
                if (key != null && !key.isBlank()) {
                    columns.add(key.trim());
                }
            }
        }
        return List.copyOf(columns);
    }

    private TableMeta loadTableMeta(String target) throws SQLException {
        String tableName = unqualified(target);
        String sql = "SELECT engine_full, partition_key FROM system.tables "
                + "WHERE database = currentDatabase() AND name = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, tableName);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String engineFull = rs.getString(1);
                    String partitionKey = rs.getString(2);
                    return new TableMeta(
                            engineFull == null ? "" : engineFull,
                            partitionKey == null ? "" : partitionKey.trim());
                }
            }
        }
        return new TableMeta("", "");
    }

    private List<String> loadTargetColumns(String target) throws SQLException {
        String tableName = unqualified(target);
        String sql = "SELECT name FROM system.columns "
                + "WHERE database = currentDatabase() AND table = ? ORDER BY position";
        List<String> columns = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, tableName);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String name = rs.getString(1);
                    if (name != null && !name.isBlank()) {
                        columns.add(name.trim());
                    }
                }
            }
        }
        return columns;
    }

    private void batchInsertTemp(String tmpTable, List<String> columns, List<Map<String, Object>> rows,
                                 boolean hasSign, int batchSize) throws SQLException {
        if (columns.isEmpty()) {
            return;
        }
        StringBuilder sql = new StringBuilder("INSERT INTO ").append(tmpTable).append(" (");
        List<String> placeholders = new ArrayList<>();
        for (int i = 0; i < columns.size(); i++) {
            if (i > 0) {
                sql.append(", ");
            }
            sql.append(columns.get(i));
            placeholders.add("?");
        }
        sql.append(") VALUES (").append(String.join(", ", placeholders)).append(")");
        int effectiveBatch = batchSize > 0 ? batchSize : 10_000;
        try (PreparedStatement ps = connection.prepareStatement(sql.toString())) {
            int inBatch = 0;
            for (Map<String, Object> row : rows) {
                Map<String, Object> safeRow = row == null ? Map.of() : row;
                int index = 1;
                for (String column : columns) {
                    Object value;
                    if ("_sign".equalsIgnoreCase(column)) {
                        value = safeRow.getOrDefault("_sign", 1);
                    } else {
                        value = safeRow.get(column);
                    }
                    ps.setObject(index++, value);
                }
                ps.addBatch();
                inBatch++;
                if (inBatch >= effectiveBatch) {
                    ps.executeBatch();
                    inBatch = 0;
                }
            }
            if (inBatch > 0) {
                ps.executeBatch();
            }
        }
    }

    private long cancelOldRows(String target, String tmpTable, List<String> targetColumns,
                               List<String> keyColumns, boolean hasSign) throws SQLException {
        String whereClause = buildMatchWhere(keyColumns, tmpTable, hasSign);
        long matched = queryCount("SELECT count() FROM " + target + " WHERE " + whereClause);
        StringBuilder cancelSql = new StringBuilder("INSERT INTO ").append(target).append(" (");
        for (String column : targetColumns) {
            cancelSql.append(column).append(", ");
        }
        cancelSql.append("_sign) SELECT ");
        for (String column : targetColumns) {
            cancelSql.append(column).append(", ");
        }
        cancelSql.append("-1 FROM ").append(target).append(" WHERE ").append(whereClause);
        execute(cancelSql.toString());
        return matched;
    }

    private static String buildMatchWhere(List<String> keyColumns, String tmpTable, boolean hasSign) {
        String match;
        if (keyColumns.isEmpty()) {
            match = "1 = 1";
        } else {
            String joined = String.join(", ", keyColumns);
            match = "(" + joined + ") IN (SELECT DISTINCT " + joined + " FROM " + tmpTable + ")";
        }
        if (hasSign) {
            return "_sign = 1 AND (" + match + ")";
        }
        return match;
    }

    private void optimize(String target, String tmpTable, String partitionKey) throws SQLException {
        if (partitionKey == null || partitionKey.isBlank()) {
            execute("OPTIMIZE TABLE " + target + " FINAL");
            return;
        }
        String partitionSql = "SELECT DISTINCT partition FROM system.parts "
                + "WHERE database = currentDatabase() AND table = ? AND active = 1 "
                + "AND partition IN (SELECT DISTINCT " + partitionKey + " FROM " + tmpTable + ")";
        List<String> partitions = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(partitionSql)) {
            ps.setString(1, unqualified(target));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String partition = rs.getString(1);
                    if (partition != null && !partition.isBlank()) {
                        partitions.add(partition);
                    }
                }
            }
        }
        for (String partition : partitions) {
            String escaped = partition.replace("'", "''");
            execute("OPTIMIZE TABLE " + target + " PARTITION '" + escaped + "' FINAL");
        }
    }

    private long queryCount(String sql) throws SQLException {
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            if (rs.next()) {
                return rs.getLong(1);
            }
        }
        return 0L;
    }

    private void execute(String sql) throws SQLException {
        try (Statement st = connection.createStatement()) {
            st.execute(sql);
        }
    }

    private boolean isClusterEnabled() {
        Object direct = config == null || config.properties() == null ? null
                : config.properties().getOrDefault("clusterEnabled", config.properties().get("cluster-enabled"));
        if (direct != null) {
            return Boolean.parseBoolean(String.valueOf(direct));
        }
        return Boolean.parseBoolean(System.getProperty("jxdatamid.ck.cluster-enabled", "false"));
    }

    private String clusterName() {
        String value = null;
        if (config != null && config.properties() != null) {
            Object direct = config.properties().containsKey("clusterName")
                    ? config.properties().get("clusterName")
                    : config.properties().get("cluster-name");
            if (direct != null && !String.valueOf(direct).isBlank()) {
                value = String.valueOf(direct).trim();
            }
        }
        if (value == null) {
            value = System.getProperty("jxdatamid.ck.cluster-name", "");
        }
        if (value.isBlank() || !CLUSTER_NAME.matcher(value).matches()) {
            return null;
        }
        return value;
    }

    private static String unqualified(String table) {
        int dot = table.lastIndexOf('.');
        return dot >= 0 ? table.substring(dot + 1) : table;
    }

    private record TableMeta(String engineFull, String partitionKey) {
    }
}
