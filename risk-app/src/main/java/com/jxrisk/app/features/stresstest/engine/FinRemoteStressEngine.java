package com.jxrisk.app.features.stresstest.engine;

import com.jxrisk.app.acl.fin.FinAsyncStressAdapter;
import com.jxrisk.app.acl.fin.FinStressRequest;
import com.jxrisk.app.acl.task.AclTaskEventStore;
import com.jxrisk.app.acl.task.TaskCancellationRegistry;
import com.jxrisk.app.platform.PlatformException;
import com.jxdatamid.spi.model.AsyncReceipt;
import com.jxrisk.ext.api.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * {@code fin-remote} stress engine: bridges the Phase 1 {@link FinAsyncStressAdapter} to submit
 * an asynchronous stress task to external {@code fin} nodes and synchronizes its terminal state
 * back into the local task lifecycle (with cancellation and timeout propagation).
 */
@Component
@ConditionalOnProperty(name = "features.stresstest.enabled", havingValue = "true", matchIfMissing = true)
public class FinRemoteStressEngine implements StressExecutionEngine {

    private static final Logger log = LoggerFactory.getLogger(FinRemoteStressEngine.class);

    public static final String ENGINE_TYPE = "fin-remote";
    private static final long POLL_INTERVAL_MS = 100L;

    private final FinAsyncStressAdapter asyncAdapter;
    private final TaskCancellationRegistry cancellationRegistry;

    public FinRemoteStressEngine(FinAsyncStressAdapter asyncAdapter,
                                 TaskCancellationRegistry cancellationRegistry) {
        this.asyncAdapter = asyncAdapter;
        this.cancellationRegistry = cancellationRegistry;
    }

    @Override
    public String engineType() {
        return ENGINE_TYPE;
    }

    @Override
    public StressExecutionResult execute(StressExecutionRequest request) {
        ensureActive(request);
        String sceneId = resolveSceneId(request.scenario());
        String sceneType = stringValue(request.scenario().get("scenarioType"));
        String testName = resolveTestName(request);
        FinStressRequest finRequest = new FinStressRequest(
                "stress_test_base",
                request.bizDate().toString(),
                request.portIds(),
                sceneId,
                testName,
                "N",
                request.testId(),
                "phase3d-stresstest",
                sceneType,
                null,
                request.operator(),
                null,
                "default");
        AsyncReceipt receipt = asyncAdapter.submitStress(finRequest, request.operator());
        String externalTaskId = receipt.taskId();
        if (request.progressListener() != null) {
            request.progressListener().onProgress("CALCULATING", 60, "外部 fin 节点计算中");
        }
        while (true) {
            if (cancellationRegistry.isCancelled(request.taskId())) {
                safeCancelExternal(externalTaskId);
                return StressExecutionResult.cancelledResult();
            }
            if (request.deadline() != null && Instant.now().isAfter(request.deadline())) {
                safeCancelExternal(externalTaskId);
                throw new PlatformException(ErrorCode.FIN_TIMEOUT, "外部 fin 压测任务执行超时");
            }
            AclTaskEventStore.TaskSnapshot snapshot = asyncAdapter.snapshot(externalTaskId);
            String state = snapshot == null || snapshot.state() == null ? "" : snapshot.state();
            switch (state) {
                case "SUCCEEDED" -> {
                    if (request.progressListener() != null) {
                        request.progressListener().onProgress("WRITING_RESULT", 90, "外部 fin 压测结果归集");
                    }
                    Map<String, Object> summary = new LinkedHashMap<>();
                    summary.put("externalTaskId", externalTaskId);
                    summary.put("externalState", state);
                    summary.put("portCount", request.portIds().size());
                    return StressExecutionResult.successWithExternal(externalTaskId, summary);
                }
                case "FAILED" -> throw new PlatformException(ErrorCode.FIN_EXECUTION_FAILED,
                        snapshot.message() == null || snapshot.message().isBlank()
                                ? "外部 fin 压测任务失败" : snapshot.message());
                case "CANCELLED" -> {
                    return StressExecutionResult.cancelledResult();
                }
                case "TIMEOUT" -> throw new PlatformException(ErrorCode.FIN_TIMEOUT,
                        "外部 fin 压测任务超时");
                default -> {
                    // still running on external node
                }
            }
            try {
                Thread.sleep(POLL_INTERVAL_MS);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                safeCancelExternal(externalTaskId);
                return StressExecutionResult.cancelledResult();
            }
        }
    }

    private void ensureActive(StressExecutionRequest request) {
        if (cancellationRegistry.isCancelled(request.taskId())) {
            throw new PlatformException(ErrorCode.FIN_EXECUTION_FAILED, "压测任务已取消");
        }
        if (request.deadline() != null && Instant.now().isAfter(request.deadline())) {
            throw new PlatformException(ErrorCode.FIN_TIMEOUT, "压测任务执行超时");
        }
    }

    private void safeCancelExternal(String externalTaskId) {
        try {
            asyncAdapter.cancelTask(externalTaskId);
        } catch (RuntimeException ex) {
            log.debug("Cancel external fin task ignored taskId={}: {}", externalTaskId, ex.getMessage());
        }
    }

    private static String resolveSceneId(Map<String, Object> scenario) {
        Object id = scenario.get("id");
        if (id == null) {
            id = scenario.get("scenarioCode");
        }
        if (id == null) {
            id = scenario.get("scenarioId");
        }
        String value = id == null ? "" : String.valueOf(id).trim();
        if (value.isEmpty()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "压测情景 ID 不能为空");
        }
        return value;
    }

    private static String resolveTestName(StressExecutionRequest request) {
        Object templateName = request.template().get("templateName");
        if (templateName != null && !String.valueOf(templateName).isBlank()) {
            return String.valueOf(templateName).trim() + "-" + request.taskId();
        }
        return "压测任务-" + request.taskId();
    }

    private static String stringValue(Object raw) {
        return raw == null ? null : String.valueOf(raw);
    }
}
