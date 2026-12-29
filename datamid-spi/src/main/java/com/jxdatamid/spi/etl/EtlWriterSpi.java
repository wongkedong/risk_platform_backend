package com.jxdatamid.spi.etl;

import com.jxdatamid.spi.model.DataRecord;

import java.util.List;
import java.util.Map;

/**
 * Chunked streaming ETL sink writer. Implementations must be {@link AutoCloseable}
 * and write in idempotent batches of at most {@code chunkSize} records.
 */
public interface EtlWriterSpi extends AutoCloseable {

    String writerId();

    WriteResult writeChunk(WriteChunk chunk);

    @Override
    default void close() {
        // no-op by default
    }

    record WriteChunk(
            String targetRef,
            List<DataRecord> records,
            Map<String, Object> options) {

        public WriteChunk {
            records = records == null ? List.of() : List.copyOf(records);
            options = options == null ? Map.of() : Map.copyOf(options);
        }
    }

    record WriteResult(
            long writtenRows,
            long skippedRows,
            boolean committed,
            String message) {

        public static WriteResult written(long rows) {
            return new WriteResult(rows, 0L, true, null);
        }
    }
}
