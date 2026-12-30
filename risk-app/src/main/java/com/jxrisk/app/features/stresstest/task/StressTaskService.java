package com.jxrisk.app.features.stresstest.task;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxdatamid.spi.infra.TaskQueueSpi;
import com.jxdatamid.spi.model.AsyncReceipt;
import com.jxdatamid.spi.model.TaskState;
import com.jxrisk.app.acl.task.AclTaskEventStore;
import com.jxrisk.app.acl.task.TaskCancellationRegistry;
import com.jxrisk.app.datamid.queue.DbLocalTaskQueue;
import com.jxrisk.app.datamid.queue.IsolatedExecutorConfig;
import com.jxrisk.app.features.stresstest.config.ScenarioRepository;
import com.jxrisk.app.features.stresstest.config.StressConfigService;
import com.jxrisk.app.features.stresstest.config.TemplateRepository;
import com.jxrisk.app.features.stresstest.engine.StressEngineRouter;
import com.jxrisk.app.features.stresstest.engine.StressExecutionEngine;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.app.platform.event.DomainEventPublisher;
import com.jxrisk.ext.api.DomainEvent;
import com.jxrisk.ext.api.ErrorCode;
import com.jxrisk.ext.api.PageResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.RejectedExecutionException;

/**
 * Stress-test task orchestration: persists {@code st_task_run}, enqueues into the Phase 1
 * {@code DbLocalTaskQueue} ({@code fin-heavy} isolated pool), drives stage progress and SSE
 * events through {@link AclTaskEventStore}, supports cancellation / timeout circuit breaking
 * and publishes {@code EVENT_STRESSTEST_COMPLETED} on terminal states.
 */
@Service
@ConditionalOnProperty(name = "features.stresstest.enabled", havingValue = "true", matchIfMissing = true)
public class StressTaskService {

    private static final Logger log = LoggerFactory.getLogger(StressTaskService.class);
    private static final String TENANT_ID = "default";
    private static final String SOURCE = "STRESSTEST";
    private static final String TASK_TYPE = "STRESS_TEST";
    private static final String QUEUE_NAME = IsolatedExecutorConfig.QUEUE_FIN_HEAVY;
    private static final List<String> COMPLETED_TABLES = List.of(
            StressTaskRepository.TABLE,
            "tag_st_port_ind_value",
            "tag_st_asset_ind_value",
            "tag_st_port_ind_value_exp");

    private final StressTaskRepository taskRepository;
    private final ScenarioRepository scenarioRepository;
    private final TemplateRepository templateRepository;
    private final StressConfigService stressConfigService;
    private final StressEngineRouter engineRouter;
    private final DbLocalTaskQueue taskQueue;
    private final IsolatedExecutorConfig executorConfig;
    private final AclTaskEventStore eventStore;
    private final TaskCancellationRegistry cancellationRegistry;
    private final DomainEventPublisher domainEventPublisher;
    private final ObjectMapper objectMapper;
    private final Duration taskTimeout;

    public StressTaskService(StressTaskRepository taskRepository,
                             ScenarioRepository scenarioRepository,
                             TemplateRepository templateRepository,
                             StressConfigService stressConfigService,
                             StressEngineRouter engineRouter,
                             DbLocalTaskQueue taskQueue,
                             IsolatedExecutorConfig executorConfig,
                             AclTaskEventStore eventStore,
                             TaskCancellationRegistry cancellationRegistry,
                             DomainEventPublisher domainEventPublisher,
                             ObjectMapper objectMapper,
                             @Value("${features.stresstest.task-timeout:10m}") Duration taskTimeout) {
        this.taskRepository = taskRepository;
        this.scenarioRepository = scenarioRepository;
        this.templateRepository = templateRepository;
        this.stressConfigService = stressConfigService;
        this.engineRouter = engineRouter;
        this.taskQueue = taskQueue;
        this.executorConfig = executorConfig;
        this.eventStore = eventStore;
        this.cancellationRegistry = cancellationRegistry;
        this.domainEventPublisher = domainEventPublisher;
        this.objectMapper = objectMapper;
        this.taskTimeout = taskTimeout == null || taskTimeout.isNegative() || taskTimeout.isZero()
                ? Duration.ofMinutes(10) : taskTimeout;
    }

    public AsyncReceipt submitTask(Map<String, Object> body, String operator) {
        Map<String, Object> input = body == null ? Map.of() : body;
        String user = normalizedOperator(operator);
        LocalDate bizDate = parseDate(optionalText(input, "bizDate"), LocalDate.now());

        TemplateRepository.TemplateRow templateRow = null;
        Map<String, Object> templateSnapshot = new LinkedHashMap<>();
        Long templateId = parseLong(lookup(input, "templateId"));
        if (templateId != null) {
            templateRow = templateRepository.findById(templateId);
            if (templateRow == null) {
                throw new PlatformException(ErrorCode.INVALID_PARAMETER, "压测模板不存在: " + templateId);
            }
            templateSnapshot = stressConfigService.toTemplateView(templateRow);
        } else if (lookup(input, "template") instanceof Map<?, ?> inlineTemplate) {
            Map<String, Object> inlineSnapshot = new LinkedHashMap<>();
            inlineTemplate.forEach((key, value) -> inlineSnapshot.put(String.valueOf(key), value));
            templateSnapshot = inlineSnapshot;
        }

        Long scenarioId = parseLong(lookup(input, "scenarioId"));
        if (scenarioId == null && templateRow != null) {
            List<String> scenarioIds = parseStringList(templateRow.scenarioIdsJson());
            if (!scenarioIds.isEmpty()) {
                scenarioId = parseLong(scenarioIds.get(0));
            }
        }
        if (scenarioId == null && lookup(input, "scenario") instanceof Map<?, ?> inlineScenario) {
            Map<String, Object> snapshot = new LinkedHashMap<>();
            inlineScenario.forEach((key, value) -> snapshot.put(String.valueOf(key), value));
            return submitResolvedTask(input, user, bizDate, templateSnapshot, snapshot,
                    parsePortIds(input, null));
        }
        if (scenarioId == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "压测情景 scenarioId 不能为空");
        }
        ScenarioRepository.ScenarioRow scenarioRow = scenarioRepository.findById(scenarioId);
        if (scenarioRow == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "压测情景不存在: " + scenarioId);
        }
        Map<String, Object> scenarioSnapshot = stressConfigService.toScenarioView(scenarioRow);
        return submitResolvedTask(input, user, bizDate, templateSnapshot, scenarioSnapshot,
                parsePortIds(input, templateRow));
    }

    private AsyncReceipt submitResolvedTask(Map<String, Object> input,
                                            String operator,
                                            LocalDate bizDate,
                                            Map<String, Object> templateSnapshot,
                                            Map<String, Object> scenarioSnapshot,
                                            List<String> portIds) {
        if (portIds.isEmpty()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "组合范围 portIds 不能为空");
        }
        String engineType = optionalText(input, "engineType");
        if (engineType == null || engineType.isBlank()) {
            engineType = engineRouter.defaultEngine();
        }
        engineType = engineType.trim().toLowerCase(Locale.ROOT);
        if (!engineRouter.supports(engineType)) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "不支持的压测执行引擎: " + engineType);
        }
        Map<String, Object> parameters = lookup(input, "parameters") instanceof Map<?, ?> map
                ? toMap(map) : Map.of();

        String taskId = "sttask-" + UUID.randomUUID().toString().replace("-", "");
        String instanceId = "inst-" + UUID.randomUUID().toString().replace("-", "");
        LocalDateTime now = LocalDateTime.now();
        String templateJson = writeJson(templateSnapshot);
        String scenarioJson = writeJson(scenarioSnapshot);
        String portIdsJson = writeJson(portIds);
        StressTaskRepository.TaskRunRow row = new StressTaskRepository.TaskRunRow(
                null, taskId, templateJson, scenarioJson, bizDate, portIdsJson,
                engineType, TaskState.QUEUED.name(), 0, null, null,
                operator, now, operator, now, 0);
        taskRepository.insert(row);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("taskId", taskId);
        payload.put("taskType", TASK_TYPE);
        payload.put("bizDate", bizDate.toString());
        payload.put("portIds", portIds);
        payload.put("engineType", engineType);
        payload.put("scenario", scenarioSnapshot);
        payload.put("template", templateSnapshot);
        payload.put("operator", operator);
        payload.put("tenantId", TENANT_ID);
        payload.put("parameters", parameters);
        TaskQueueSpi.QueueSubmission submission = new TaskQueueSpi.QueueSubmission(
                taskId, instanceId, null, QUEUE_NAME, TASK_TYPE, null, payload, 0);
        taskQueue.enqueue(submission);
        eventStore.publishProgress(taskId, TaskState.QUEUED.name(), "QUEUED", 0, "压测任务已排队");
        dispatch(taskId);
        return AsyncReceipt.queued(taskId, instanceId, TASK_TYPE, Instant.now());
    }

    public PageResult<Map<String, Object>> listTasks(String status, String engineType,
                                                     int pageNo, int pageSize) {
        int safePage = Math.max(1, pageNo);
        int safeSize = Math.max(1, Math.min(200, pageSize));
        long total = taskRepository.count(status, engineType);
        List<Map<String, Object>> items = new ArrayList<>();
        for (StressTaskRepository.TaskRunRow row : taskRepository.findPage(
                status, engineType, (safePage - 1) * safeSize, safeSize)) {
            items.add(toTaskView(row));
        }
        return PageResult.of(items, total, safePage, safeSize);
    }

    public Map<String, Object> getTaskDetail(String taskId) {
        StressTaskRepository.TaskRunRow row = requireTask(taskId);
        Map<String, Object> view = toTaskView(row);
        Optional<TaskQueueSpi.QueuedTask> queued = taskQueue.find(taskId);
        String state = queued.map(task -> task.state().name()).orElse(row.status());
        view.put("state", state);
        List<AclTaskEventStore.AclTaskEvent> events = eventStore.allEvents(taskId);
        if (!events.isEmpty()) {
            AclTaskEventStore.AclTaskEvent last = events.get(events.size() - 1);
            view.put("phase", last.phase());
            view.put("progress", Math.max(row.progress(), last.progressPercent()));
            view.put("message", last.message());
        } else {
            view.put("phase", defaultPhase(row.status()));
            view.put("message", row.errorMessage() == null ? "" : row.errorMessage());
        }
        return view;
    }

    public AsyncReceipt cancelTask(String taskId, String operator) {
        StressTaskRepository.TaskRunRow run = requireTask(taskId);
        Optional<TaskQueueSpi.QueuedTask> found = taskQueue.find(taskId);
        if (found.isEmpty()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "压测任务不存在: " + taskId);
        }
        TaskQueueSpi.QueuedTask task = found.get();
        TaskState previous = task.state();
        String user = normalizedOperator(operator);
        if (previous != null && previous.isTerminal()) {
            return toReceipt(task, run);
        }
        boolean moved = taskQueue.cancel(taskId);
        if (moved) {
            cancellationRegistry.markCancelled(taskId);
            if (previous == TaskState.RUNNING) {
                TaskQueueSpi.QueuedTask afterCancel = taskQueue.find(taskId).orElse(task);
                if (afterCancel.state() == TaskState.CANCELLING) {
                    taskQueue.updateState(taskId, TaskState.CANCELLING, TaskState.CANCELLED,
                            afterCancel.lockVersion());
                }
            }
        }
        long durationMs = run.createdAt() == null ? 0L
                : Math.max(0L, Duration.between(run.createdAt(), LocalDateTime.now()).toMillis());
        taskRepository.updateExecution(taskId, TaskState.CANCELLED.name(), 100,
                "任务已取消", durationMs, user, LocalDateTime.now());
        eventStore.publishTerminal(taskId, TaskState.CANCELLED.name(), 100, "任务已取消", null);
        publishCompletedEvent(taskId, TaskState.CANCELLED.name(), user, run, durationMs);
        TaskQueueSpi.QueuedTask latest = taskQueue.find(taskId).orElse(task);
        return toReceipt(latest, taskRepository.findByTaskId(taskId));
    }

    // ------------------------------------------------------------------ async execution

    private void dispatch(String taskId) {
        try {
            executorConfig.executorFor(QUEUE_NAME).execute(() -> runTask(taskId));
        } catch (RejectedExecutionException ex) {
            log.warn("Stress-test fin-heavy queue rejected taskId={} (stays QUEUED)", taskId);
        }
    }

    private void runTask(String taskId) {
        Optional<TaskQueueSpi.QueuedTask> found = taskQueue.find(taskId);
        if (found.isEmpty()) {
            return;
        }
        TaskQueueSpi.QueuedTask queued = found.get();
        if (queued.state() != TaskState.QUEUED) {
            return;
        }
        if (!taskQueue.updateState(taskId, TaskState.QUEUED, TaskState.RUNNING, queued.lockVersion())) {
            return;
        }
        StressTaskRepository.TaskRunRow run = taskRepository.findByTaskId(taskId);
        if (run == null) {
            return;
        }
        String operator = run.createdBy() == null ? "system" : run.createdBy();
        LocalDateTime startedAt = LocalDateTime.now();
        Instant startedInstant = Instant.now();
        Instant deadline = startedInstant.plus(taskTimeout);
        try {
            if (cancellationRegistry.isCancelled(taskId)) {
                return;
            }
            progress(taskId, "LOADING_DATA", 20, "加载压测数据", operator);
            checkActive(taskId, deadline);
            progress(taskId, "CALCULATING", 60, "压测计算中", operator);
            checkActive(taskId, deadline);

            Map<String, Object> scenario = parseMap(run.scenarioSnapshotJson());
            Map<String, Object> template = parseMap(run.templateSnapshotJson());
            List<String> portIds = parseStringList(run.portIdsJson());
            Map<String, Object> parameters = queued.payload().get("parameters") instanceof Map<?, ?> map
                    ? toMap(map) : Map.of();
            StressExecutionEngine.ProgressListener listener = (phase, percent, message) -> {
                if (!cancellationRegistry.isCancelled(taskId)) {
                    progress(taskId, phase, percent, message, operator);
                }
            };
            StressExecutionEngine.StressExecutionRequest request = new StressExecutionEngine.StressExecutionRequest(
                    taskId, taskId, operator, run.bizDate(), portIds, scenario, template,
                    parameters, deadline, listener);
            StressExecutionEngine.StressExecutionResult result =
                    engineRouter.route(run.engineType()).execute(request);
            if (result == null || result.cancelled() || cancellationRegistry.isCancelled(taskId)) {
                return;
            }
            checkActive(taskId, deadline);
            long durationMs = Math.max(0L, Duration.between(startedAt, LocalDateTime.now()).toMillis());
            completeSuccess(taskId, operator, durationMs);
        } catch (PlatformException ex) {
            if (cancellationRegistry.isCancelled(taskId)) {
                return;
            }
            if (ex.errorCode() == ErrorCode.FIN_TIMEOUT || Instant.now().isAfter(deadline)) {
                completeTimeout(taskId, operator, startedAt);
            } else {
                completeFailure(taskId, ex.errorCode().code(), ex.getMessage(), operator, startedAt);
            }
        } catch (RuntimeException ex) {
            if (cancellationRegistry.isCancelled(taskId)) {
                return;
            }
            completeFailure(taskId, ErrorCode.SYSTEM_ERROR.code(),
                    ex.getMessage() == null ? "压测任务执行失败" : ex.getMessage(), operator, startedAt);
        }
    }

    private void progress(String taskId, String phase, int percent, String message, String operator) {
        if (cancellationRegistry.isCancelled(taskId)) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        taskQueue.updateProgress(taskId, percent);
        taskRepository.updateExecution(taskId, TaskState.RUNNING.name(), percent, null, null, operator, now);
        eventStore.publishProgress(taskId, TaskState.RUNNING.name(), phase, percent, message);
    }

    private void checkActive(String taskId, Instant deadline) {
        if (cancellationRegistry.isCancelled(taskId)) {
            throw new PlatformException(ErrorCode.FIN_EXECUTION_FAILED, "压测任务已取消");
        }
        if (Instant.now().isAfter(deadline)) {
            throw new PlatformException(ErrorCode.FIN_TIMEOUT, "压测任务执行超时");
        }
    }

    private void completeSuccess(String taskId, String operator, long durationMs) {
        Optional<TaskQueueSpi.QueuedTask> latest = taskQueue.find(taskId);
        if (latest.isEmpty()) {
            return;
        }
        TaskQueueSpi.QueuedTask task = latest.get();
        if (task.state() != TaskState.RUNNING) {
            return;
        }
        boolean moved = taskQueue.updateState(taskId, TaskState.RUNNING, TaskState.SUCCEEDED,
                task.lockVersion());
        if (!moved) {
            return;
        }
        taskQueue.updateProgress(taskId, 100);
        LocalDateTime now = LocalDateTime.now();
        taskRepository.updateExecution(taskId, TaskState.SUCCEEDED.name(), 100, null,
                durationMs, operator, now);
        eventStore.publishTerminal(taskId, TaskState.SUCCEEDED.name(), 100, "执行成功", null);
        StressTaskRepository.TaskRunRow run = taskRepository.findByTaskId(taskId);
        publishCompletedEvent(taskId, TaskState.SUCCEEDED.name(), operator, run, durationMs);
    }

    private void completeFailure(String taskId, String errorCode, String errorMessage,
                                 String operator, LocalDateTime startedAt) {
        long durationMs = Math.max(0L, Duration.between(startedAt, LocalDateTime.now()).toMillis());
        String safeMessage = errorMessage == null ? "压测任务执行失败"
                : (errorMessage.length() > 900 ? errorMessage.substring(0, 900) : errorMessage);
        boolean moved = taskQueue.markFailed(taskId, errorCode, safeMessage);
        LocalDateTime now = LocalDateTime.now();
        taskRepository.updateExecution(taskId, TaskState.FAILED.name(), 100, safeMessage,
                durationMs, operator, now);
        if (moved) {
            eventStore.publishTerminal(taskId, TaskState.FAILED.name(), 100, safeMessage, errorCode);
        }
        StressTaskRepository.TaskRunRow run = taskRepository.findByTaskId(taskId);
        publishCompletedEvent(taskId, TaskState.FAILED.name(), operator, run, durationMs);
    }

    private void completeTimeout(String taskId, String operator, LocalDateTime startedAt) {
        long durationMs = Math.max(0L, Duration.between(startedAt, LocalDateTime.now()).toMillis());
        Optional<TaskQueueSpi.QueuedTask> latest = taskQueue.find(taskId);
        boolean moved = false;
        if (latest.isPresent()) {
            TaskQueueSpi.QueuedTask task = latest.get();
            if (task.state() == null || !task.state().isTerminal()) {
                moved = taskQueue.updateState(taskId, task.state(), TaskState.TIMEOUT, task.lockVersion());
            }
        }
        taskRepository.updateExecution(taskId, TaskState.TIMEOUT.name(), 100, "压测任务执行超时",
                durationMs, operator, LocalDateTime.now());
        if (moved) {
            eventStore.publishTerminal(taskId, TaskState.TIMEOUT.name(), 100, "压测任务执行超时",
                    ErrorCode.FIN_TIMEOUT.code());
        }
        StressTaskRepository.TaskRunRow run = taskRepository.findByTaskId(taskId);
        publishCompletedEvent(taskId, TaskState.TIMEOUT.name(), operator, run, durationMs);
    }

    private void publishCompletedEvent(String taskId, String status, String operator,
                                       StressTaskRepository.TaskRunRow run, long durationMs) {
        String eventState = switch (status == null ? "" : status) {
            case "SUCCEEDED" -> DomainEvent.STATE_SUCCEEDED;
            case "CANCELLED" -> DomainEvent.STATE_CANCELLED;
            case "TIMEOUT" -> DomainEvent.STATE_TIMED_OUT;
            case "PARTIAL" -> DomainEvent.STATE_PARTIAL;
            default -> DomainEvent.STATE_FAILED;
        };
        String bizDate = run != null && run.bizDate() != null
                ? run.bizDate().toString() : LocalDate.now().toString();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("taskId", taskId);
        payload.put("testId", taskId);
        payload.put("status", status);
        payload.put("engineType", run == null ? null : run.engineType());
        payload.put("durationMs", durationMs);
        payload.put("operatorId", operator);
        payload.put("affectedResources", COMPLETED_TABLES);
        payload.put("affectedBizDates", List.of(bizDate));
        domainEventPublisher.publishAfterCommit(new DomainEvent(
                UUID.randomUUID().toString().replace("-", ""),
                DomainEvent.EVENT_STRESSTEST_COMPLETED,
                SOURCE,
                eventState,
                TENANT_ID,
                bizDate,
                COMPLETED_TABLES,
                COMPLETED_TABLES,
                COMPLETED_TABLES,
                Instant.now(),
                payload));
    }

    // ------------------------------------------------------------------ views/helpers

    private StressTaskRepository.TaskRunRow requireTask(String taskId) {
        if (taskId == null || taskId.isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "任务ID taskId 不能为空");
        }
        StressTaskRepository.TaskRunRow row = taskRepository.findByTaskId(taskId.trim());
        if (row == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "压测任务不存在: " + taskId);
        }
        return row;
    }

    private Map<String, Object> toTaskView(StressTaskRepository.TaskRunRow row) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", row.id());
        view.put("taskId", row.taskId());
        view.put("testId", row.taskId());
        view.put("templateSnapshot", parseAny(row.templateSnapshotJson()));
        view.put("scenarioSnapshot", parseAny(row.scenarioSnapshotJson()));
        view.put("bizDate", row.bizDate() == null ? null : row.bizDate().toString());
        view.put("portIds", parseStringList(row.portIdsJson()));
        view.put("engineType", row.engineType());
        view.put("status", row.status());
        view.put("state", row.status());
        view.put("progress", row.progress());
        view.put("errorMessage", row.errorMessage());
        view.put("durationMs", row.durationMs());
        view.put("createdBy", row.createdBy());
        view.put("createdAt", row.createdAt() == null ? null : row.createdAt().toString());
        view.put("updatedBy", row.updatedBy());
        view.put("updatedAt", row.updatedAt() == null ? null : row.updatedAt().toString());
        view.put("deleted", row.deleted() != 0);
        return view;
    }

    private AsyncReceipt toReceipt(TaskQueueSpi.QueuedTask task, StressTaskRepository.TaskRunRow run) {
        int progress = run == null ? 0 : Math.max(0, Math.min(100, run.progress()));
        boolean terminal = task.state() != null && task.state().isTerminal();
        return new AsyncReceipt(
                task.taskId(), task.instanceId(), task.parentInstanceId(), task.taskType(),
                task.state(), progress, task.retryCount(), task.maxRetry(), task.createdAt(),
                null, terminal ? task.updatedAt() : null, !terminal,
                null, run == null ? null : run.errorMessage());
    }

    private List<String> parsePortIds(Map<String, Object> input, TemplateRepository.TemplateRow templateRow) {
        Object raw = lookup(input, "portIds");
        List<String> fromBody = parseStringListFromValue(raw);
        if (!fromBody.isEmpty()) {
            return fromBody;
        }
        if (templateRow != null) {
            List<String> fromTemplate = parseStringList(templateRow.portIdsJson());
            if (!fromTemplate.isEmpty()) {
                return fromTemplate;
            }
        }
        return List.of();
    }

    private List<String> parseStringListFromValue(Object raw) {
        if (raw == null) {
            return List.of();
        }
        if (raw instanceof Collection<?> collection) {
            List<String> values = new ArrayList<>();
            for (Object item : collection) {
                if (item != null && !String.valueOf(item).isBlank()) {
                    values.add(String.valueOf(item).trim());
                }
            }
            return values;
        }
        if (raw instanceof String text) {
            String trimmed = text.trim();
            if (trimmed.isEmpty()) {
                return List.of();
            }
            if (trimmed.startsWith("[")) {
                return parseStringListFromJson(trimmed);
            }
            List<String> values = new ArrayList<>();
            for (String part : trimmed.split(",")) {
                if (!part.isBlank()) {
                    values.add(part.trim());
                }
            }
            return values;
        }
        return List.of(String.valueOf(raw).trim());
    }

    private List<String> parseStringList(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        String normalized = unwrapQuotedJson(json);
        if (normalized.startsWith("[")) {
            return parseStringListFromJson(normalized);
        }
        return parseStringListFromValue(normalized);
    }

    private List<String> parseStringListFromJson(String json) {
        try {
            JsonNode node = objectMapper.readTree(json);
            if (node != null && node.isTextual()) {
                node = objectMapper.readTree(node.asText());
            }
            List<String> values = new ArrayList<>();
            if (node != null && node.isArray()) {
                for (JsonNode item : node) {
                    if (item != null && !item.isNull()) {
                        String text = item.asText();
                        if (text != null && !text.isBlank()) {
                            values.add(text.trim());
                        }
                    }
                }
            }
            return values;
        } catch (IOException ex) {
            return List.of();
        }
    }

    private Map<String, Object> parseMap(String json) {
        Object value = parseAny(json);
        if (value instanceof Map<?, ?> map) {
            return toMap(map);
        }
        return Map.of();
    }

    private Object parseAny(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(json);
            if (node != null && node.isTextual()) {
                String inner = node.asText().trim();
                if (inner.startsWith("{") || inner.startsWith("[")) {
                    node = objectMapper.readTree(inner);
                }
            }
            return node == null ? null : objectMapper.treeToValue(node, Object.class);
        } catch (IOException ex) {
            return json;
        }
    }

    private String unwrapQuotedJson(String raw) {
        String trimmed = raw.trim();
        if (trimmed.length() >= 2 && trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
            try {
                return objectMapper.readValue(trimmed, String.class);
            } catch (IOException ignored) {
                return trimmed;
            }
        }
        return trimmed;
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value == null ? Map.of() : value);
        } catch (IOException ex) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR, "压测任务快照序列化失败", ex);
        }
    }

    private static Map<String, Object> toMap(Map<?, ?> map) {
        Map<String, Object> result = new LinkedHashMap<>();
        map.forEach((key, value) -> result.put(String.valueOf(key), value));
        return result;
    }

    private static LocalDate parseDate(String raw, LocalDate fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return LocalDate.parse(raw.trim());
        } catch (RuntimeException ex) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "bizDate 格式非法: " + raw);
        }
    }

    private static Long parseLong(Object raw) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof Number number) {
            return number.longValue();
        }
        String text = String.valueOf(raw).trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static String optionalText(Map<String, Object> map, String key) {
        Object value = lookup(map, key);
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : text;
    }

    private static Object lookup(Map<String, Object> map, String key) {
        if (map == null) {
            return null;
        }
        if (map.containsKey(key)) {
            return map.get(key);
        }
        String target = normalizeKey(key);
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            if (entry.getKey() != null && normalizeKey(entry.getKey()).equals(target)) {
                return entry.getValue();
            }
        }
        return null;
    }

    private static String normalizeKey(String key) {
        return key == null ? "" : key.toLowerCase(Locale.ROOT).replace("_", "").replace("-", "");
    }

    private static String normalizedOperator(String operator) {
        return operator == null || operator.isBlank() ? "system" : operator.trim();
    }

    private static String defaultPhase(String status) {
        if (status == null) {
            return "QUEUED";
        }
        return switch (status) {
            case "QUEUED" -> "QUEUED";
            case "RUNNING" -> "CALCULATING";
            case "SUCCEEDED", "FAILED", "CANCELLED", "TIMEOUT" -> "TERMINAL";
            default -> status;
        };
    }
}
