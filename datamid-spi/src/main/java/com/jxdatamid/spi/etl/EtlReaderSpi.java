package com.jxdatamid.spi.etl;

import com.jxdatamid.spi.model.DataRecord;
import com.jxdatamid.spi.model.ExecutionContext;
import com.jxdatamid.spi.model.TabularResult;

import java.util.List;
import java.util.Map;

/**
 * Chunked streaming ETL source reader. Implementations must be {@link AutoCloseable}
 * and read data in chunks of at most {@code chunkSize} records.
 */
public interface EtlReaderSpi extends AutoCloseable {

    String readerId();

    ReadResult readChunk(ReadRequest request);

    @Override
    default void close() {
        // no-op by default
    }

    record ReadRequest(
            String dataSourceId,
            String sourceRef,
            int chunkSize,
            long offset,
            long maxRecords,
            ExecutionContext context,
            Map<String, Object> options) {

        public ReadRequest {
            if (readerIdRequired(chunkSize)) {
                chunkSize = 10_000;
            }
            maxRecords = maxRecords <= 0 ? 10_000L : maxRecords;
            options = options == null ? Map.of() : Map.copyOf(options);
        }

        private static boolean readerIdRequired(int chunkSize) {
            return chunkSize <= 0;
        }
    }

    record ReadResult(
            List<TabularResult.ColumnMeta> columns,
            List<DataRecord> records,
            long offset,
            boolean hasMore,
            long totalRows,
            List<String> warnings) {

        public ReadResult {
            columns = columns == null ? List.of() : List.copyOf(columns);
            records = records == null ? List.of() : List.copyOf(records);
            warnings = warnings == null ? List.of() : List.copyOf(warnings);
        }
    }
}
