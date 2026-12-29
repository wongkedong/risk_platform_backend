package com.jxrisk.app.datamid.etl;

import com.jxdatamid.spi.etl.EtlProcessorSpi;
import com.jxdatamid.spi.etl.EtlReaderSpi;
import com.jxdatamid.spi.etl.EtlWriterSpi;
import com.jxdatamid.spi.infra.TaskQueueSpi;
import com.jxdatamid.spi.model.DataRecord;
import com.jxdatamid.spi.model.ExecutionContext;
import com.jxdatamid.spi.model.ProcessOutcome;
import com.jxdatamid.spi.model.TaskState;
import com.jxrisk.app.datamid.plugin.DualSourcePluginManager;
import com.jxrisk.app.datamid.queue.TaskStateMachine;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.app.platform.cache.CacheInvalidationService;
import com.jxrisk.app.platform.cache.CaffeineResultCache;
import com.jxdatamid.spi.infra.ResultCacheSpi;
import com.jxrisk.ext.api.DomainEvent;
import com.jxrisk.ext.api.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Chunked streaming ETL pipeline orchestrator:
 * {@code Reader -> Processor -> Writer} with row-count reconciliation against {@code <target>_TMP},
 * checkpoint callbacks, task state updates and {@code ETL_PLUGIN_LOAD} event publishing that
 * triggers L1 cache invalidation on success.
 */
public class EtlPipelineOrchestrator {

    private static final Logger log = LoggerFactory.getLogger(EtlPipelineOrchestrator.class);
    public static final int DEFAULT_CHUNK_SIZE = 10_000;

    private final CacheInvalidationService cacheInvalidationService;
    private final DualSourcePluginManager pluginManager;
    private final TaskQueueSpi taskQueue;

    public EtlPipelineOrchestrator() {
        this(new CacheInvalidationService(new CaffeineResultCache()), null, null);
    }

    public EtlPipelineOrchestrator(CacheInvalidationService cacheInvalidationService) {
        this(cacheInvalidationService, null, null);
    }

    public EtlPipelineOrchestrator(ResultCacheSpi cache) {
        this(new CacheInvalidationService(cache), null, null);
    }

    public EtlPipelineOrchestrator(DualSourcePluginManager pluginManager,
                                   CacheInvalidationService cacheInvalidationService) {
        this(cacheInvalidationService, pluginManager, null);
    }

    public EtlPipelineOrchestrator(CacheInvalidationService cacheInvalidationService,
                                   DualSourcePluginManager pluginManager,
                                   TaskQueueSpi taskQueue) {
        this.cacheInvalidationService = cacheInvalidationService;
        this.pluginManager = pluginManager;
        this.taskQueue = taskQueue;
    }

    public EtlRunResult execute(EtlPipelineRequest request) {
        if (request == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "ETL 请求不能为空");
        }
        long startNanos = System.nanoTime();
        EtlReaderSpi reader = resolveReader(request);
        EtlProcessorSpi processor = resolveProcessor(request);
        EtlWriterSpi writer = resolveWriter(request);

        ExecutionContext context = request.context() != null
                ? request.context() : defaultContext(request);
        int chunkSize = request.chunkSize() > 0 ? request.chunkSize() : DEFAULT_CHUNK_SIZE;
        long maxRecords = request.maxRecords() > 0 ? request.maxRecords() : Long.MAX_VALUE;
        String targetRef = request.targetRef() != null && !request.targetRef().isBlank()
                ? request.targetRef() : request.targetTable();
        String targetTable = request.targetTable() == null || request.targetTable().isBlank()
                ? normalizeTargetName(targetRef) : normalizeTargetName(request.targetTable());

        long offset = 0L;
        long readCount = 0L;
        long filteredCount = 0L;
        long rejectedCount = 0L;
        long writtenRows = 0L;
        int chunks = 0;
        List<Long> checkpointOffsets = new ArrayList<>();
        markTaskRunning(request.taskId());

        try {
            while (true) {
                EtlReaderSpi.ReadRequest readRequest = new EtlReaderSpi.ReadRequest(
                        request.dataSourceId(),
                        request.sourceRef(),
                        chunkSize,
                        offset,
                        maxRecords,
                        context,
                        request.readerOptions());
                EtlReaderSpi.ReadResult readResult = reader.readChunk(readRequest);
                if (readResult == null) {
                    throw new PlatformException(ErrorCode.ETL_READ_FAILED, "ETL reader returned null result");
                }
                List<DataRecord> records = readResult.records();
                if (records.isEmpty()) {
                    break;
                }
                chunks++;
                readCount += records.size();

                List<ProcessOutcome> outcomes = processor.processChunk(records, request.processorOptions());
                if (outcomes == null) {
                    throw new PlatformException(ErrorCode.ETL_PROCESS_FAILED, "ETL processor returned null outcomes");
                }
                List<DataRecord> passRecords = new ArrayList<>();
                for (ProcessOutcome outcome : outcomes) {
                    if (outcome == null || outcome.action() == null) {
                        continue;
                    }
                    switch (outcome.action()) {
                        case PASS -> {
                            if (outcome.record() != null) {
                                passRecords.add(outcome.record());
                            }
                        }
                        case FILTERED -> filteredCount++;
                        case REJECTED -> {
                            rejectedCount++;
                            throw new PlatformException(ErrorCode.ETL_PROCESS_FAILED,
                                    "ETL record rejected: " + safeMessage(outcome.message()));
                        }
                    }
                }

                if (!passRecords.isEmpty()) {
                    EtlWriterSpi.WriteResult writeResult = writer.writeChunk(
                            new EtlWriterSpi.WriteChunk(targetRef, passRecords, request.writerOptions()));
                    if (writeResult == null || !writeResult.committed()) {
                        throw new PlatformException(ErrorCode.ETL_WRITE_FAILED,
                                "ETL writer failed to accept chunk: "
                                        + (writeResult == null ? "null result" : safeMessage(writeResult.message())));
                    }
                    writtenRows += writeResult.writtenRows();
                }

                offset += records.size();
                checkpointOffsets.add(offset);
                if (request.checkpointCallback() != null) {
                    try {
                        request.checkpointCallback().onCheckpoint(request.taskId(), offset, readCount - filteredCount);
                    } catch (RuntimeException ex) {
                        log.warn("ETL checkpoint callback failed: {}", ex.getMessage());
                    }
                }
                if (!readResult.hasMore() || offset >= maxRecords) {
                    break;
                }
            }

            long expectedRows = readCount - filteredCount;
            long tmpRowCount = resolveTmpRowCount(writer, targetRef, writtenRows);
            if (tmpRowCount != expectedRows) {
                rollbackWriter(writer, targetRef);
                markTaskFailed(request.taskId(), ErrorCode.ETL_ROW_COUNT_MISMATCH.code(),
                        "tmpRowCount=" + tmpRowCount + " != readCount-filteredCount=" + expectedRows);
                throw new PlatformException(ErrorCode.ETL_ROW_COUNT_MISMATCH,
                        "ETL 临时表行数校验不一致(" + ErrorCode.ETL_ROW_COUNT_MISMATCH.code()
                                + "): tmpRowCount=" + tmpRowCount + ", expected=" + expectedRows);
            }
            try {
                commitWriter(writer, targetRef);
            } catch (RuntimeException ex) {
                rollbackWriter(writer, targetRef);
                markTaskFailed(request.taskId(), ErrorCode.ETL_WRITE_FAILED.code(), ex.getMessage());
                throw new PlatformException(ErrorCode.ETL_WRITE_FAILED,
                        "ETL 目标合并失败: " + ex.getMessage(), ex);
            }

            DomainEvent event = buildSuccessEvent(
                    request, context, targetTable, readCount, filteredCount, rejectedCount,
                    tmpRowCount, chunks, checkpointOffsets);
            CacheInvalidationService.InvalidationRecord invalidation = null;
            if (cacheInvalidationService != null) {
                invalidation = cacheInvalidationService.handleEvent(event);
            }
            markTaskSucceeded(request.taskId());
            long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
            return new EtlRunResult(
                    request.taskId(), readCount, filteredCount, rejectedCount, tmpRowCount,
                    writtenRows, true, chunks, checkpointOffsets.isEmpty() ? 0L
                    : checkpointOffsets.get(checkpointOffsets.size() - 1),
                    targetTable, event, invalidation, List.copyOf(checkpointOffsets), elapsedMs);
        } catch (PlatformException ex) {
            if (!ErrorCode.ETL_ROW_COUNT_MISMATCH.code().equals(errorCodeOf(ex))) {
                rollbackWriter(writer, targetRef);
                markTaskFailed(request.taskId(), ex.errorCode().code(), ex.getMessage());
            }
            throw ex;
        } catch (RuntimeException ex) {
            rollbackWriter(writer, targetRef);
            markTaskFailed(request.taskId(), ErrorCode.ETL_WRITE_FAILED.code(), ex.getMessage());
            throw new PlatformException(ErrorCode.ETL_WRITE_FAILED,
                    "ETL 执行失败: " + ex.getMessage(), ex);
        } finally {
            closeQuietly(reader, writer);
        }
    }

    public EtlRunResult run(EtlPipelineRequest request) {
        return execute(request);
    }

    private EtlReaderSpi resolveReader(EtlPipelineRequest request) {
        if (request.reader() != null) {
            return request.reader();
        }
        String readerId = request.readerId() != null && !request.readerId().isBlank()
                ? request.readerId()
                : String.valueOf(request.readerOptions().getOrDefault("readerId", ""));
        if (pluginManager == null || readerId.isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "未指定 ETL Reader 插件");
        }
        return pluginManager.findReader(readerId)
                .orElseThrow(() -> new PlatformException(ErrorCode.INVALID_PARAMETER,
                        "ETL Reader 插件不存在: " + readerId));
    }

    private EtlProcessorSpi resolveProcessor(EtlPipelineRequest request) {
        if (request.processor() != null) {
            return request.processor();
        }
        String processorId = request.processorId() != null && !request.processorId().isBlank()
                ? request.processorId()
                : String.valueOf(request.processorOptions().getOrDefault("processorId", ""));
        if (pluginManager == null || processorId.isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "未指定 ETL Processor 插件");
        }
        return pluginManager.findProcessor(processorId)
                .orElseThrow(() -> new PlatformException(ErrorCode.INVALID_PARAMETER,
                        "ETL Processor 插件不存在: " + processorId));
    }

    private EtlWriterSpi resolveWriter(EtlPipelineRequest request) {
        if (request.writer() != null) {
            return request.writer();
        }
        String writerId = request.writerId() != null && !request.writerId().isBlank()
                ? request.writerId()
                : String.valueOf(request.writerOptions().getOrDefault("writerId", ""));
        if (pluginManager == null || writerId.isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "未指定 ETL Writer 插件");
        }
        return pluginManager.findWriter(writerId)
                .orElseThrow(() -> new PlatformException(ErrorCode.INVALID_PARAMETER,
                        "ETL Writer 插件不存在: " + writerId));
    }

    private static ExecutionContext defaultContext(EtlPipelineRequest request) {
        String taskId = request.taskId() == null || request.taskId().isBlank()
                ? UUID.randomUUID().toString() : request.taskId();
        return ExecutionContext.builder()
                .executionId(UUID.randomUUID().toString())
                .traceId(taskId)
                .tenantId("default")
                .bizDate(LocalDate.now())
                .build();
    }

    private static String normalizeTargetName(String target) {
        if (target == null || target.isBlank()) {
            return "dwd_ast_info";
        }
        String value = target.trim();
        String lower = value.toLowerCase(java.util.Locale.ROOT);
        if (lower.endsWith("_tmp")) {
            value = value.substring(0, value.length() - 4);
        }
        return value.toLowerCase(java.util.Locale.ROOT);
    }

    private static long resolveTmpRowCount(EtlWriterSpi writer, String targetRef, long writtenRows) {
        Long reflected = invokeIntMethod(writer, "tmpRowCount", targetRef);
        return reflected != null ? reflected : writtenRows;
    }

    private static void commitWriter(EtlWriterSpi writer, String targetRef) {
        Method method = findMethod(writer.getClass(), "commitTarget");
        if (method == null) {
            return;
        }
        invokeMethod(writer, method, targetRef);
    }

    private static void rollbackWriter(EtlWriterSpi writer, String targetRef) {
        Method method = findMethod(writer.getClass(), "rollbackTarget");
        if (method == null) {
            return;
        }
        try {
            invokeMethod(writer, method, targetRef);
        } catch (RuntimeException ex) {
            log.warn("ETL writer rollback failed: {}", ex.getMessage());
        }
    }

    private static Long invokeIntMethod(Object target, String methodName, String arg) {
        Method method = findMethod(target.getClass(), methodName);
        if (method == null) {
            return null;
        }
        Object value = invokeMethod(target, method, arg);
        if (value instanceof Number number) {
            return number.longValue();
        }
        return null;
    }

    private static Method findMethod(Class<?> type, String name) {
        try {
            return type.getMethod(name, String.class);
        } catch (NoSuchMethodException ex) {
            return null;
        }
    }

    private static Object invokeMethod(Object target, Method method, String arg) {
        try {
            return method.invoke(target, arg);
        } catch (IllegalAccessException | InvocationTargetException ex) {
            Throwable cause = ex instanceof InvocationTargetException ite && ite.getCause() != null
                    ? ite.getCause() : ex;
            if (cause instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw new IllegalStateException(cause.getMessage(), cause);
        }
    }

    private DomainEvent buildSuccessEvent(EtlPipelineRequest request,
                                          ExecutionContext context,
                                          String targetTable,
                                          long readCount,
                                          long filteredCount,
                                          long rejectedCount,
                                          long tmpRowCount,
                                          int chunks,
                                          List<Long> checkpointOffsets) {
        String bizDate = context.bizDate() == null ? null : context.bizDate().toString();
        Map<String, Object> payload = new java.util.LinkedHashMap<>();
        payload.put("taskId", request.taskId());
        payload.put("readCount", readCount);
        payload.put("filteredCount", filteredCount);
        payload.put("rejectedCount", rejectedCount);
        payload.put("writtenRows", tmpRowCount);
        payload.put("chunks", chunks);
        payload.put("lastCheckpointOffset", checkpointOffsets.isEmpty() ? 0L
                : checkpointOffsets.get(checkpointOffsets.size() - 1));
        return new DomainEvent(
                UUID.randomUUID().toString(),
                DomainEvent.EVENT_ETL_PLUGIN_LOAD,
                "JXDATAMID",
                DomainEvent.STATE_SUCCEEDED,
                context.tenantId() == null || context.tenantId().isBlank() ? "default" : context.tenantId(),
                bizDate,
                List.of(targetTable),
                List.of(),
                List.of(targetTable),
                Instant.now(),
                payload);
    }

    private void markTaskRunning(String taskId) {
        if (taskQueue == null || taskId == null || taskId.isBlank()) {
            return;
        }
        try {
            taskQueue.find(taskId).ifPresent(task -> {
                if (task.state() == TaskState.QUEUED) {
                    taskQueue.updateState(taskId, TaskState.QUEUED, TaskState.RUNNING, task.lockVersion());
                }
            });
        } catch (RuntimeException ex) {
            log.warn("Unable to mark ETL task RUNNING: {}", ex.getMessage());
        }
    }

    private void markTaskSucceeded(String taskId) {
        transitionTask(taskId, TaskState.SUCCEEDED);
    }

    private void markTaskFailed(String taskId, String errorCode, String message) {
        if (taskQueue == null || taskId == null || taskId.isBlank()) {
            return;
        }
        if (taskQueue instanceof com.jxrisk.app.datamid.queue.DbLocalTaskQueue localQueue) {
            localQueue.markFailed(taskId, errorCode, message);
            return;
        }
        transitionTask(taskId, TaskState.FAILED);
    }

    private void transitionTask(String taskId, TaskState target) {
        if (taskQueue == null || taskId == null || taskId.isBlank()) {
            return;
        }
        try {
            taskQueue.find(taskId).ifPresent(task -> {
                if (TaskStateMachine.canTransition(task.state(), target)) {
                    taskQueue.updateState(taskId, task.state(), target, task.lockVersion());
                }
            });
        } catch (RuntimeException ex) {
            log.warn("Unable to transition ETL task to " + target + ": " + ex.getMessage());
        }
    }

    private static String errorCodeOf(PlatformException ex) {
        return ex.errorCode() == null ? null : ex.errorCode().code();
    }

    private static String safeMessage(String message) {
        return message == null ? "" : message;
    }

    private static void closeQuietly(EtlReaderSpi reader, EtlWriterSpi writer) {
        try {
            reader.close();
        } catch (Exception ex) {
            log.warn("ETL reader close failed: {}", ex.getMessage());
        }
        try {
            writer.close();
        } catch (Exception ex) {
            log.warn("ETL writer close failed: {}", ex.getMessage());
        }
    }

    @FunctionalInterface
    public interface CheckpointCallback {
        void onCheckpoint(String taskId, long offset, long processedRows);
    }

    public record EtlPipelineRequest(
            String taskId,
            String dataSourceId,
            EtlReaderSpi reader,
            EtlProcessorSpi processor,
            EtlWriterSpi writer,
            String readerId,
            String processorId,
            String writerId,
            ExecutionContext context,
            String sourceRef,
            String targetTable,
            String targetRef,
            int chunkSize,
            long maxRecords,
            Map<String, Object> readerOptions,
            Map<String, Object> processorOptions,
            Map<String, Object> writerOptions,
            CheckpointCallback checkpointCallback) {

        public EtlPipelineRequest {
            readerOptions = readerOptions == null ? Map.of() : Map.copyOf(readerOptions);
            processorOptions = processorOptions == null ? Map.of() : Map.copyOf(processorOptions);
            writerOptions = writerOptions == null ? Map.of() : Map.copyOf(writerOptions);
            if (chunkSize <= 0) {
                chunkSize = DEFAULT_CHUNK_SIZE;
            }
        }

        public static Builder builder() {
            return new Builder();
        }

        public static EtlPipelineRequest simple(EtlReaderSpi reader,
                                                EtlProcessorSpi processor,
                                                EtlWriterSpi writer,
                                                String sourceRef,
                                                String targetTable,
                                                ExecutionContext context) {
            return builder()
                    .reader(reader)
                    .processor(processor)
                    .writer(writer)
                    .sourceRef(sourceRef)
                    .targetTable(targetTable)
                    .targetRef(targetTable)
                    .context(context)
                    .build();
        }
    }

    public static final class Builder {
        private String taskId;
        private String dataSourceId;
        private EtlReaderSpi reader;
        private EtlProcessorSpi processor;
        private EtlWriterSpi writer;
        private String readerId;
        private String processorId;
        private String writerId;
        private ExecutionContext context;
        private String sourceRef;
        private String targetTable;
        private String targetRef;
        private int chunkSize = DEFAULT_CHUNK_SIZE;
        private long maxRecords;
        private Map<String, Object> readerOptions = Map.of();
        private Map<String, Object> processorOptions = Map.of();
        private Map<String, Object> writerOptions = Map.of();
        private CheckpointCallback checkpointCallback;

        private Builder() {
        }

        public Builder taskId(String value) {
            this.taskId = value;
            return this;
        }

        public Builder dataSourceId(String value) {
            this.dataSourceId = value;
            return this;
        }

        public Builder reader(EtlReaderSpi value) {
            this.reader = value;
            return this;
        }

        public Builder processor(EtlProcessorSpi value) {
            this.processor = value;
            return this;
        }

        public Builder writer(EtlWriterSpi value) {
            this.writer = value;
            return this;
        }

        public Builder readerId(String value) {
            this.readerId = value;
            return this;
        }

        public Builder processorId(String value) {
            this.processorId = value;
            return this;
        }

        public Builder writerId(String value) {
            this.writerId = value;
            return this;
        }

        public Builder context(ExecutionContext value) {
            this.context = value;
            return this;
        }

        public Builder sourceRef(String value) {
            this.sourceRef = value;
            return this;
        }

        public Builder targetTable(String value) {
            this.targetTable = value;
            return this;
        }

        public Builder targetRef(String value) {
            this.targetRef = value;
            return this;
        }

        public Builder chunkSize(int value) {
            this.chunkSize = value;
            return this;
        }

        public Builder maxRecords(long value) {
            this.maxRecords = value;
            return this;
        }

        public Builder readerOptions(Map<String, Object> value) {
            this.readerOptions = value;
            return this;
        }

        public Builder processorOptions(Map<String, Object> value) {
            this.processorOptions = value;
            return this;
        }

        public Builder writerOptions(Map<String, Object> value) {
            this.writerOptions = value;
            return this;
        }

        public Builder checkpointCallback(CheckpointCallback value) {
            this.checkpointCallback = value;
            return this;
        }

        public EtlPipelineRequest build() {
            String ref = targetRef != null && !targetRef.isBlank() ? targetRef : targetTable;
            return new EtlPipelineRequest(
                    taskId, dataSourceId, reader, processor, writer, readerId, processorId, writerId,
                    context, sourceRef, targetTable, ref, chunkSize, maxRecords,
                    readerOptions, processorOptions, writerOptions, checkpointCallback);
        }
    }

    public record EtlRunResult(
            String taskId,
            long readCount,
            long filteredCount,
            long rejectedCount,
            long tmpRowCount,
            long writtenRows,
            boolean committed,
            int chunks,
            long lastCheckpointOffset,
            String targetTable,
            DomainEvent event,
            CacheInvalidationService.InvalidationRecord cacheInvalidation,
            List<Long> checkpointOffsets,
            long elapsedMs) {

        public EtlRunResult {
            checkpointOffsets = checkpointOffsets == null ? List.of() : List.copyOf(checkpointOffsets);
        }

        public long processedCount() {
            return readCount - filteredCount;
        }
    }
}
