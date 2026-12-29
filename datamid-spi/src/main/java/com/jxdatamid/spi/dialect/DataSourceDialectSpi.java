package com.jxdatamid.spi.dialect;

import com.jxdatamid.spi.model.TabularResult;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Multi-datasource dialect SPI. Implementations must not expose JDBC types in this signature.
 */
public interface DataSourceDialectSpi {

    DataSourceType supportedType();

    ConnectionTestResult testConnection(DataSourceConfig config);

    List<TabularResult.ColumnMeta> probeMetadata(DataSourceConfig config, String probeSql);

    TabularResult queryReadOnly(
            DataSourceConfig config,
            String sql,
            Map<String, Object> namedParams,
            int offset,
            int pageSize,
            long maxRows);

    BatchWriteResult batchWrite(DataSourceConfig config, BatchWritePlan writePlan);

    record ConnectionTestResult(boolean reachable, String dialect, long latencyMs, String message) {
        public static ConnectionTestResult ok(String dialect, long latencyMs) {
            return new ConnectionTestResult(true, dialect, latencyMs, null);
        }

        public static ConnectionTestResult failed(String message) {
            return new ConnectionTestResult(false, null, -1L, message);
        }
    }

    record BatchWritePlan(
            String targetTable,
            List<String> keyColumns,
            List<String> columns,
            List<Map<String, Object>> rows,
            WriteOperation operation,
            int batchSize,
            boolean idempotent) {

        public enum WriteOperation {
            INSERT,
            UPSERT,
            UPDATE,
            DELETE
        }

        public BatchWritePlan {
            if (targetTable == null || targetTable.isBlank()) {
                throw new IllegalArgumentException("targetTable must not be blank");
            }
            keyColumns = keyColumns == null ? List.of() : List.copyOf(keyColumns);
            columns = columns == null ? List.of() : List.copyOf(columns);
            rows = rows == null ? List.of() : Collections.unmodifiableList(new java.util.ArrayList<>(rows));
            operation = operation == null ? WriteOperation.INSERT : operation;
            if (batchSize <= 0) {
                batchSize = 10_000;
            }
        }
    }

    record BatchWriteResult(
            long affectedRows,
            long insertedRows,
            long updatedRows,
            long deletedRows,
            boolean committed,
            String errorMessage) {

        public static BatchWriteResult success(long inserted, long updated, long deleted) {
            return new BatchWriteResult(inserted + updated + deleted, inserted, updated, deleted, true, null);
        }

        public static BatchWriteResult failure(String errorMessage) {
            return new BatchWriteResult(0L, 0L, 0L, 0L, false, errorMessage);
        }
    }
}
