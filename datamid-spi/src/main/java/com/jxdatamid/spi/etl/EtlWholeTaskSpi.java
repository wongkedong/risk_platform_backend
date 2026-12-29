package com.jxdatamid.spi.etl;

import com.jxdatamid.spi.model.DataRecord;
import com.jxdatamid.spi.model.ExecutionContext;
import com.jxdatamid.spi.model.TabularResult;

import java.util.List;
import java.util.Map;

/**
 * Escape hatch for whole-task ETL jobs that require cross-chunk aggregation
 * (cannot be executed as independent row-level chunks). Implementations must
 * declare {@code TASK_SCOPE} execution and an explicit memory budget.
 */
public interface EtlWholeTaskSpi {

    String taskId();

    ExecutionScope executionScope();

    MemoryBudget memoryBudget();

    WholeTaskResult execute(WholeTaskRequest request);

    enum ExecutionScope {
        TASK_SCOPE
    }

    record MemoryBudget(long maxHeapBytes, long spillToDiskBytes, long maxRows) {
        public MemoryBudget {
            if (maxHeapBytes <= 0) {
                maxHeapBytes = 64L * 1024L * 1024L;
            }
            if (spillToDiskBytes < 0) {
                spillToDiskBytes = 0;
            }
            if (maxRows <= 0) {
                maxRows = 1_000_000L;
            }
        }

        public static MemoryBudget defaults() {
            return new MemoryBudget(64L * 1024L * 1024L, 0L, 1_000_000L);
        }
    }

    record WholeTaskRequest(
            String inputRef,
            String outputRef,
            ExecutionContext context,
            Map<String, Object> options) {

        public WholeTaskRequest {
            options = options == null ? Map.of() : Map.copyOf(options);
        }
    }

    record WholeTaskResult(
            long readRows,
            long writtenRows,
            List<DataRecord> outputRecords,
            TabularResult summary,
            Map<String, Object> metrics) {

        public WholeTaskResult {
            outputRecords = outputRecords == null ? List.of() : List.copyOf(outputRecords);
            metrics = metrics == null ? Map.of() : Map.copyOf(metrics);
        }

        public static WholeTaskResult of(long readRows, long writtenRows) {
            return new WholeTaskResult(readRows, writtenRows, List.of(), TabularResult.empty(), Map.of());
        }
    }
}
