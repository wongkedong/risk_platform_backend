package com.jxrisk.app.acl.fin;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.jxdatamid.spi.infra.TaskQueueSpi;
import com.jxdatamid.spi.model.AsyncReceipt;
import com.jxdatamid.spi.model.TaskState;
import com.jxrisk.app.acl.config.AclProperties;
import com.jxrisk.app.acl.log.SensitiveLogSanitizer;
import com.jxrisk.app.acl.task.AclTaskEventStore;
import com.jxrisk.app.acl.task.TaskCancellationRegistry;
import com.jxrisk.app.datamid.queue.DbLocalTaskQueue;
import com.jxrisk.app.datamid.queue.IsolatedExecutorConfig;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.RejectedExecutionException;

/**
 * Asynchronous fin adapter for stress tests and exports:
 * enforces the fin-heavy queue, idempotency keys, 8-state CAS lifecycle, progress events,
 * graceful cancellation and export_task compatibility (including the legacy REUSLT_FILE column).
 */
@Component
public class FinAsyncStressAdapter {

    private static final Logger log = LoggerFactory.getLogger(FinAsyncStressAdapter.class);
    private static final ObjectMapper MAPPER = new ObjectMapper()
            .configure(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true);
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter COMPACT_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final String QUEUE_NAME = IsolatedExecutorConfig.QUEUE_FIN_HEAVY;

    private final AclProperties properties;
    private final FinNodeRouter nodeRouter;
    private final FinHttpClient httpClient;
    private final FinProtocolNormalizer normalizer;
    private final FinSyncQueryAdapter syncQueryAdapter;
    private final DbLocalTaskQueue taskQueue;
    private final IsolatedExecutorConfig executorConfig;
    private final AclTaskEventStore eventStore;
    private final TaskCancellationRegistry cancellationRegistry;
    private final SensitiveLogSanitizer sanitizer;
    private final DataSource dataSource;

    public FinAsyncStressAdapter(AclProperties properties,
                                 FinNodeRouter nodeRouter,
                                 FinHttpClient httpClient,
                                 FinProtocolNormalizer normalizer,
                                 FinSyncQueryAdapter syncQueryAdapter,
                                 DbLocalTaskQueue taskQueue,
                                 IsolatedExecutorConfig executorConfig,
                                 AclTaskEventStore eventStore,
                                 TaskCancellationRegistry cancellationRegistry,
                                 SensitiveLogSanitizer sanitizer,
                                 @Qualifier("aclDataSource") DataSource dataSource) {
        this.properties = properties;
        this.nodeRouter = nodeRouter;
        this.httpClient = httpClient;
        this.normalizer = normalizer;
        this.syncQueryAdapter = syncQueryAdapter;
        this.taskQueue = taskQueue;
        this.executorConfig = executorConfig;
        this.eventStore = eventStore;
        this.cancellationRegistry = cancellationRegistry;
        this.sanitizer = sanitizer;
        this.dataSource = dataSource;
    }

    public AsyncReceipt submitStress(FinStressRequest request, String operator) {
        if (request == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "压测请求不能为空");
        }
        String taskType = request.taskType() == null || request.taskType().isBlank()
                ? "stress_test_base" : request.taskType().trim().toLowerCase(Locale.ROOT);
        if (!"stress_test_base".equals(taskType) && !"stress_test".equals(taskType)) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "不支持的压测类型: " + taskType);
        }
        if (isBlank(request.baseDate())) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "base_date 不能为空");
        }
        if (request.portIds().isEmpty()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "port_ids 不能为空");
        }
        if (isBlank(request.sceneId())) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "scene_id 不能为空");
        }
        if (isBlank(request.testName())) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "test_name 不能为空");
        }
        String tenantId = isBlank(request.tenantId()) ? "default" : request.tenantId().trim();
        String penetrateType = normalizePenetrateType(request.penetrateType());
        List<String> sortedPorts = new ArrayList<>(request.portIds());
        Collections.sort(sortedPorts);

        String generatedTestId = !isBlank(request.testId())
                ? request.testId().trim()
                : generateTestId(operator, request.baseDate());
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("base_date", request.baseDate().trim());
        args.put("port_ids", String.join(",", sortedPorts));
        args.put("scene_id", request.sceneId().trim());
        args.put("test_name", request.testName().trim());
        args.put("test_id", generatedTestId);
        args.put("execute_async", Boolean.TRUE);
        if (!isBlank(penetrateType)) {
            args.put("PENETRATE_TYPE", penetrateType);
        }
        if (!isBlank(request.remark())) {
            args.put("remark", request.remark().trim());
        }
        if (!isBlank(request.sceneType())) {
            args.put("scene_type", request.sceneType().trim());
        }
        if (!isBlank(request.sceneProfitType())) {
            args.put("scene_profit_type", request.sceneProfitType().trim());
        }
        if (!isBlank(request.userId())) {
            args.put("user_id", request.userId().trim());
        }
        if (!isBlank(request.dept())) {
            args.put("dept", request.dept().trim());
        }

        Map<String, Object> canonical = new LinkedHashMap<>();
        canonical.put("tenantId", tenantId);
        canonical.put("operator", operator == null ? "system" : operator);
        canonical.put("operation", taskType);
        canonical.put("sceneId", request.sceneId().trim());
        canonical.put("baseDate", request.baseDate().trim());
        canonical.put("portIds", sortedPorts);
        canonical.put("penetrateType", penetrateType);
        canonical.put("testName", request.testName().trim());
        canonical.put("sceneType", request.sceneType() == null ? "" : request.sceneType().trim());
        canonical.put("sceneProfitType", request.sceneProfitType() == null ? "" : request.sceneProfitType().trim());
        String idempotencyKey = "stress:" + sha256(canonicalJson(canonical));
        String taskId = "st-" + UUID.randomUUID().toString().replace("-", "");
        String instanceId = "inst-" + UUID.randomUUID().toString().replace("-", "");

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("taskType", taskType.toUpperCase(Locale.ROOT));
        payload.put("endpoint", "/tool/run_method/" + taskType);
        payload.put("args", args);
        payload.put("testId", generatedTestId);
        payload.put("operator", operator == null ? "system" : operator);
        payload.put("tenantId", tenantId);
        if (!isBlank(request.baseDate())) {
            payload.put("bizDate", request.baseDate().trim());
        }

        TaskQueueSpi.QueueSubmission submission = new TaskQueueSpi.QueueSubmission(
                taskId, instanceId, null, QUEUE_NAME, taskType.toUpperCase(Locale.ROOT),
                idempotencyKey, payload, 0);
        String actualTaskId = taskQueue.enqueue(submission);
        if (taskId.equals(actualTaskId)) {
            dispatchAsync(actualTaskId);
            AsyncReceipt receipt = AsyncReceipt.queued(actualTaskId, instanceId,
                    taskType.toUpperCase(Locale.ROOT), Instant.now());
            log.info("ACL stress task accepted taskId={} type={} state=QUEUED", actualTaskId, taskType);
            return receipt;
        }
        log.info("ACL stress submission hit idempotency key, reuse taskId={}", actualTaskId);
        return getReceipt(actualTaskId);
    }

    public AsyncReceipt submitExport(FinPyResultRequest request, String operator) {
        if (request == null || isBlank(request.resource())) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "resource 不能为空");
        }
        String effectiveOperator = operator == null || operator.isBlank() ? "system" : operator;
        Map<String, Object> canonical = new LinkedHashMap<>();
        canonical.put("operator", effectiveOperator);
        canonical.put("resource", request.resource());
        canonical.put("paramMaps", request.paramMaps());
        canonical.put("param", request.param());
        canonical.put("apiCallType", request.apiCallType() == null ? "" : request.apiCallType());
        canonical.put("fileType", request.fileType() == null ? "XLSX" : request.fileType());
        canonical.put("exportName", request.exportName() == null ? "" : request.exportName());
        String canonicalJson = canonicalJson(canonical);
        String idempotencyKey = "export:" + sha256(canonicalJson);
        String paramMd5 = md5(canonicalJson(canonical.entrySet().stream()
                .filter(e -> !"operator".equals(e.getKey()) && !"fileType".equals(e.getKey())
                        && !"exportName".equals(e.getKey()))
                .collect(java.util.stream.Collectors.toMap(
                        Map.Entry::getKey, Map.Entry::getValue,
                        (a, b) -> b, LinkedHashMap::new))));
        String taskId = "exp-" + UUID.randomUUID().toString().replace("-", "");
        String instanceId = "inst-" + UUID.randomUUID().toString().replace("-", "");

        FinSyncQueryAdapter.PyInvocation invocation = syncQueryAdapter.buildInvocation(request, true, taskId);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("taskType", "EXPORT_ASYNC");
        payload.put("endpoint", invocation.endpoint());
        payload.put("pyParams", invocation.pyParams());
        payload.put("exportTaskId", taskId);
        payload.put("operator", effectiveOperator);
        if (!isBlank(request.resource())) {
            payload.put("resource", request.resource());
        }

        TaskQueueSpi.QueueSubmission submission = new TaskQueueSpi.QueueSubmission(
                taskId, instanceId, null, QUEUE_NAME, "EXPORT_ASYNC",
                idempotencyKey, payload, 0);
        String actualTaskId = taskQueue.enqueue(submission);
        if (taskId.equals(actualTaskId)) {
            insertExportTask(taskId, request, effectiveOperator, paramMd5, payload);
            dispatchAsync(actualTaskId);
            log.info("ACL export task accepted taskId={} resource={} state=QUEUED",
                    actualTaskId, request.resource());
            return AsyncReceipt.queued(actualTaskId, instanceId, "EXPORT_ASYNC", Instant.now());
        }
        log.info("ACL export submission hit idempotency key, reuse taskId={}", actualTaskId);
        return getReceipt(actualTaskId);
    }

    public AsyncReceipt getReceipt(String taskId) {
        TaskQueueSpi.QueuedTask task = taskQueue.find(taskId)
                .orElseThrow(() -> new PlatformException(ErrorCode.INVALID_PARAMETER, "任务不存在: " + taskId));
        return toReceipt(task);
    }

    public AclTaskEventStore.TaskSnapshot snapshot(String taskId) {
        TaskQueueSpi.QueuedTask task = taskQueue.find(taskId)
                .orElseThrow(() -> new PlatformException(ErrorCode.INVALID_PARAMETER, "任务不存在: " + taskId));
        TaskProgress progress = readProgress(taskId);
        List<AclTaskEventStore.AclTaskEvent> events = eventStore.allEvents(taskId);
        String phase = defaultPhase(task.state());
        String message = "";
        for (int i = events.size() - 1; i >= 0; i--) {
            AclTaskEventStore.AclTaskEvent event = events.get(i);
            if (event.phase() != null && !event.phase().isBlank()) {
                phase = event.phase();
                message = event.message();
                break;
            }
        }
        return new AclTaskEventStore.TaskSnapshot(
                taskId, task.state().name(), phase,
                Math.max(progress.progressPercent(), 0), message,
                task.state().isTerminal());
    }

    public List<AclTaskEventStore.AclTaskEvent> events(String taskId, Long afterSeq) {
        return eventStore.eventsAfter(taskId, afterSeq);
    }

    public AsyncReceipt cancelTask(String taskId) {
        TaskQueueSpi.QueuedTask task = taskQueue.find(taskId)
                .orElseThrow(() -> new PlatformException(ErrorCode.INVALID_PARAMETER, "任务不存在: " + taskId));
        if (task.state() != null && task.state().isTerminal()) {
            return toReceipt(task);
        }
        TaskState state = task.state();
        boolean moved = taskQueue.cancel(taskId);
        if (!moved) {
            return getReceipt(taskId);
        }
        cancellationRegistry.markCancelled(taskId);
        if (state == TaskState.RUNNING) {
            TaskQueueSpi.QueuedTask afterCancelRequest = taskQueue.find(taskId).orElse(task);
            if (afterCancelRequest.state() == TaskState.CANCELLING) {
                taskQueue.updateState(taskId, TaskState.CANCELLING, TaskState.CANCELLED,
                        afterCancelRequest.lockVersion());
            }
        }
        eventStore.publishTerminal(taskId, TaskState.CANCELLED.name(), 100, "任务已取消", null);
        log.info("ACL task cancelled taskId={} fromState={}", taskId, state);
        return getReceipt(taskId);
    }

    public void completeExportTask(String taskId,
                                   boolean success,
                                   String errorCode,
                                   String errorMessage,
                                   String resultRef) {
        if (isBlank(taskId)) {
            return;
        }
        Optional<TaskQueueSpi.QueuedTask> found = taskQueue.find(taskId);
        if (found.isEmpty()) {
            return;
        }
        TaskQueueSpi.QueuedTask task = found.get();
        if (task.state() == null || task.state().isTerminal()) {
            return;
        }
        if (success) {
            if (task.state() == TaskState.RUNNING) {
                boolean moved = taskQueue.updateState(taskId, TaskState.RUNNING, TaskState.SUCCEEDED,
                        task.lockVersion());
                if (moved) {
                    taskQueue.updateProgress(taskId, 100);
                    eventStore.publishTerminal(taskId, TaskState.SUCCEEDED.name(), 100,
                            "导出完成", null);
                }
            }
        } else {
            String safeMessage = sanitizer.sanitizeMessage(errorMessage == null ? "导出失败" : errorMessage);
            boolean moved = taskQueue.markFailed(taskId, errorCode == null ? "40002" : errorCode, safeMessage);
            if (moved) {
                eventStore.publishTerminal(taskId, TaskState.FAILED.name(), 100, safeMessage,
                        errorCode == null ? "40002" : errorCode);
            }
        }
    }

    private void dispatchAsync(String taskId) {
        try {
            executorConfig.executorFor(QUEUE_NAME).execute(() -> executeTask(taskId));
        } catch (RejectedExecutionException ex) {
            log.warn("ACL fin-heavy queue rejected taskId={} (stays QUEUED)", taskId);
        }
    }

    private void executeTask(String taskId) {
        Optional<TaskQueueSpi.QueuedTask> found = taskQueue.find(taskId);
        if (found.isEmpty()) {
            return;
        }
        TaskQueueSpi.QueuedTask task = found.get();
        if (task.state() != TaskState.QUEUED) {
            return;
        }
        if (!taskQueue.updateState(taskId, TaskState.QUEUED, TaskState.RUNNING, task.lockVersion())) {
            return;
        }
        emitProgress(taskId, TaskState.RUNNING.name(), "VALIDATE", 10, "任务开始执行");
        if (cancellationRegistry.isCancelled(taskId)) {
            return;
        }
        String taskType = String.valueOf(task.payload().getOrDefault("taskType", ""));
        String endpoint = String.valueOf(task.payload().getOrDefault("endpoint", ""));
        long startNanos = System.nanoTime();
        try {
            FinNodeRouter.FinRoute route = new FinNodeRouter.FinRoute(
                    FinNodeRouter.FinGroup.HEAVY, nodeRouter.nextHeavyNode(),
                    properties.getFin().getHeavy().getTimeout(), true);
            Object body = buildDownstreamBody(task, taskType);
            emitProgress(taskId, TaskState.RUNNING.name(), "CALC", 40, "下游算法计算中");
            FinHttpClient.HttpResult httpResult;
            nodeRouter.acquirePermit(FinNodeRouter.FinGroup.HEAVY, route.timeout());
            try {
                httpResult = httpClient.postJson(route.node(), endpoint, body, route.timeout());
            } finally {
                nodeRouter.releasePermit(FinNodeRouter.FinGroup.HEAVY);
            }
            normalizer.normalize(httpResult.body());
            if (cancellationRegistry.isCancelled(taskId)) {
                log.info("ACL task result discarded after cancel taskId={}", taskId);
                return;
            }
            if ("EXPORT_ASYNC".equals(taskType)) {
                handleExportAccepted(taskId, route.node());
            } else {
                handleStressSucceeded(taskId);
            }
            log.info("ACL async task executed taskId={} type={} endpoint={} durationMs={}",
                    taskId, taskType, endpoint,
                    (System.nanoTime() - startNanos) / 1_000_000L);
        } catch (RuntimeException ex) {
            if (cancellationRegistry.isCancelled(taskId)) {
                log.info("ACL task failure discarded after cancel taskId={}", taskId);
                return;
            }
            ErrorCode code = ex instanceof PlatformException pe
                    ? pe.errorCode() : ErrorCode.SYSTEM_ERROR;
            String safeMessage = sanitizer.sanitizeMessage(ex.getMessage() == null ? "执行失败" : ex.getMessage());
            boolean moved = taskQueue.markFailed(taskId, code.code(), safeMessage);
            if (moved) {
                eventStore.publishTerminal(taskId, TaskState.FAILED.name(), 100, safeMessage, code.code());
            }
            log.warn("ACL async task failed taskId={} type={} endpoint={} errorCode={} error={}",
                    taskId, taskType, endpoint, code.code(), safeMessage);
        }
    }

    private Object buildDownstreamBody(TaskQueueSpi.QueuedTask task, String taskType) {
        if ("EXPORT_ASYNC".equals(taskType)) {
            Object pyParams = task.payload().get("pyParams");
            if (pyParams instanceof Map<?, ?> map) {
                Map<String, Object> body = new LinkedHashMap<>();
                map.forEach((k, v) -> body.put(String.valueOf(k), v));
                return body;
            }
            return Map.of();
        }
        Map<String, Object> body = new LinkedHashMap<>();
        Object args = task.payload().get("args");
        body.put("args", args == null ? Map.of() : args);
        return body;
    }

    private void handleStressSucceeded(String taskId) {
        if (cancellationRegistry.isCancelled(taskId)) {
            return;
        }
        emitProgress(taskId, TaskState.RUNNING.name(), "WRITE", 80, "结果归集完成");
        Optional<TaskQueueSpi.QueuedTask> latest = taskQueue.find(taskId);
        if (latest.isEmpty() || latest.get().state() != TaskState.RUNNING) {
            return;
        }
        boolean moved = taskQueue.updateState(taskId, TaskState.RUNNING, TaskState.SUCCEEDED,
                latest.get().lockVersion());
        if (moved) {
            taskQueue.updateProgress(taskId, 100);
            eventStore.publishTerminal(taskId, TaskState.SUCCEEDED.name(), 100, "执行成功", null);
        }
    }

    private void handleExportAccepted(String taskId, String workerNode) {
        emitProgress(taskId, TaskState.RUNNING.name(), "EXPORT", 70, "导出文件生成中");
        String sql = "UPDATE export_task SET STATUS = ?, WORKER_NODE = ?, UPDATE_TIME = ?, "
                + "LOCK_VERSION = LOCK_VERSION + 1 WHERE TASK_ID = ? AND STATUS = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, "RUNNING");
            ps.setString(2, workerNode);
            ps.setTimestamp(3, Timestamp.from(Instant.now()));
            ps.setString(4, taskId);
            ps.setString(5, "PENDING");
            ps.executeUpdate();
        } catch (SQLException ex) {
            log.warn("更新 export_task 状态失败 taskId={}: {}", taskId, sanitizer.sanitizeMessage(ex.getMessage()));
        }
    }

    private void emitProgress(String taskId, String state, String phase, int percent, String message) {
        taskQueue.updateProgress(taskId, percent);
        eventStore.publishProgress(taskId, state, phase, percent, message);
    }

    private AsyncReceipt toReceipt(TaskQueueSpi.QueuedTask task) {
        TaskProgress progress = readProgress(task.taskId());
        boolean terminal = task.state().isTerminal();
        return new AsyncReceipt(
                task.taskId(),
                task.instanceId(),
                task.parentInstanceId(),
                task.taskType(),
                task.state(),
                progress.progressPercent(),
                task.retryCount(),
                task.maxRetry(),
                task.createdAt(),
                null,
                terminal ? task.updatedAt() : null,
                !terminal,
                progress.errorCode(),
                progress.errorMessage());
    }

    private TaskProgress readProgress(String taskId) {
        String sql = "SELECT progress_percent, error_code, error_message FROM jx_acl_task WHERE task_id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, taskId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new TaskProgress(rs.getInt(1), rs.getString(2), rs.getString(3));
                }
            }
        } catch (SQLException ex) {
            log.debug("读取任务进度失败 taskId={}: {}", taskId, ex.getMessage());
        }
        return new TaskProgress(0, null, null);
    }

    private void insertExportTask(String taskId,
                                  FinPyResultRequest request,
                                  String operator,
                                  String paramMd5,
                                  Map<String, Object> payload) {
        String sql = "INSERT INTO export_task "
                + "(TASK_ID, FUNCTION_NAME, FUNCTION_CODE, USER_ID, USER_NAME, FILE_TYPE, "
                + "BUSINESS_PARAMS, VIEW_PARAMS, PARAM_MD5, STATUS, RETRY_COUNT, CREATED_TIME, "
                + "UPDATE_TIME, LOCK_VERSION, DEL_FLAG) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        String fileType = request.fileType() == null || request.fileType().isBlank()
                ? "XLSX" : request.fileType().toUpperCase(Locale.ROOT);
        Instant now = Instant.now();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, taskId);
            ps.setString(2, request.resource());
            ps.setString(3, request.resource());
            ps.setString(4, operator);
            ps.setString(5, operator);
            ps.setString(6, fileType);
            ps.setString(7, sanitizer.sanitize(request.paramMaps()));
            ps.setString(8, sanitizer.sanitize(request.paramMaps()));
            ps.setString(9, paramMd5);
            ps.setString(10, "PENDING");
            ps.setInt(11, 0);
            ps.setTimestamp(12, Timestamp.from(now));
            ps.setTimestamp(13, Timestamp.from(now));
            ps.setInt(14, 0);
            ps.setInt(15, 0);
            ps.executeUpdate();
        } catch (SQLException ex) {
            log.warn("创建 export_task 失败 taskId={}: {}", taskId, sanitizer.sanitizeMessage(ex.getMessage()));
        }
    }

    private String buildCanonicalJson(Map<String, Object> canonical) {
        return canonicalJson(canonical);
    }

    private String canonicalJson(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (Exception ex) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "参数规范化失败", ex);
        }
    }

    private String generateTestId(String operator, String baseDate) {
        String user = operator == null || operator.isBlank() ? "acl" : operator;
        String date = baseDate == null ? "" : baseDate.trim();
        try {
            date = LocalDate.parse(date).format(COMPACT_DATE);
        } catch (Exception ignored) {
            date = date.replace("-", "");
        }
        String millis = String.valueOf(System.currentTimeMillis());
        String suffix = millis.length() > 5 ? millis.substring(millis.length() - 5) : millis;
        return user + "-" + date + "-" + suffix;
    }

    private static String normalizePenetrateType(String value) {
        if (isBlank(value)) {
            return null;
        }
        String trimmed = value.trim().toUpperCase(Locale.ROOT);
        if ("Y".equals(trimmed)) {
            return "02";
        }
        if ("N".equals(trimmed)) {
            return "01";
        }
        return value.trim();
    }

    private static String defaultPhase(TaskState state) {
        if (state == null) {
            return "PENDING";
        }
        return switch (state) {
            case PENDING_SUBMIT -> "PENDING";
            case QUEUED -> "QUEUE";
            case RUNNING -> "CALC";
            case CANCELLING -> "CANCEL";
            case SUCCEEDED, FAILED, CANCELLED, TIMEOUT -> "TERMINAL";
        };
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String sha256(String text) {
        return hex("SHA-256", text, 64);
    }

    private static String md5(String text) {
        return hex("MD5", text, 32);
    }

    private static String hex(String algorithm, String text, int expectedLength) {
        try {
            MessageDigest digest = MessageDigest.getInstance(algorithm);
            byte[] bytes = digest.digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                sb.append(Character.forDigit((b >> 4) & 0xF, 16));
                sb.append(Character.forDigit(b & 0xF, 16));
            }
            String result = sb.toString();
            return result.length() > expectedLength ? result.substring(0, expectedLength) : result;
        } catch (Exception ex) {
            throw new IllegalStateException("Digest unavailable: " + algorithm, ex);
        }
    }

    private record TaskProgress(int progressPercent, String errorCode, String errorMessage) {
    }
}
