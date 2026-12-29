package com.jxrisk.app.acl.batch;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxdatamid.spi.model.TaskState;
import com.jxrisk.app.acl.config.AclProperties;
import com.jxrisk.app.acl.fin.FinHttpClient;
import com.jxrisk.app.acl.log.SensitiveLogSanitizer;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Adapter for legacy fxjx_batch endpoints: /sysBatchApi/exeJixuAdapterAsync/{jobId},
 * fetchJobStatus/{instanceid}, getJobList and health. Guards against the legacy behavior where
 * fetchJobStatus returns RUN forever when no record exists by converting repeated unknown
 * responses into TIMEOUT once the threshold is exceeded.
 */
@Component
public class FxjxBatchAdapter {

    private static final Logger log = LoggerFactory.getLogger(FxjxBatchAdapter.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final AclProperties properties;
    private final FinHttpClient httpClient;
    private final SensitiveLogSanitizer sanitizer;
    private final ConcurrentMap<String, AtomicInteger> unknownRunCounts = new ConcurrentHashMap<>();

    public FxjxBatchAdapter(AclProperties properties,
                            FinHttpClient httpClient,
                            SensitiveLogSanitizer sanitizer) {
        this.properties = properties;
        this.httpClient = httpClient;
        this.sanitizer = sanitizer;
    }

    public BatchSubmitResult submit(String jobId, Map<String, Object> params) {
        if (jobId == null || jobId.isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "jobId 不能为空");
        }
        if (params == null || params.get("exeDate") == null
                || String.valueOf(params.get("exeDate")).isBlank()
                || "null".equalsIgnoreCase(String.valueOf(params.get("exeDate")))) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "exeDate 不能为空");
        }
        String path = "/sysBatchApi/exeJixuAdapterAsync/" + urlEncode(jobId.trim());
        FinHttpClient.HttpResult httpResult = httpClient.postJson(
                baseUrl(), path, params, timeout());
        Map<String, Object> body = httpResult.asMap();
        String jobStatus = text(body.get("jobStatus"));
        String instanceId = text(body.get("instanceid"));
        String jobMsg = text(body.get("jobMsg"));
        TaskState state = mapStatus(jobStatus, instanceId);
        if (state == TaskState.FAILED || state == TaskState.CANCELLED
                || state == TaskState.TIMEOUT || instanceId == null || instanceId.isBlank()) {
            throw new PlatformException(ErrorCode.BATCH_SUBMIT_FAILED,
                    "批处理任务受理失败: " + sanitizer.sanitizeMessage(jobMsg == null ? jobStatus : jobMsg));
        }
        if (instanceId != null) {
            unknownRunCounts.remove(instanceId);
        }
        log.info("ACL batch submit accepted jobId={} instanceId={} status={}", jobId, instanceId, jobStatus);
        return new BatchSubmitResult(instanceId, jobStatus, jobMsg, state);
    }

    public BatchStatusResult fetchJobStatus(String instanceId) {
        if (instanceId == null || instanceId.isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "instanceid 不能为空");
        }
        String path = "/sysBatchApi/fetchJobStatus/" + urlEncode(instanceId.trim());
        Map<String, Object> body;
        try {
            FinHttpClient.HttpResult httpResult = httpClient.postEmpty(baseUrl(), path, timeout());
            body = httpResult.asMap();
        } catch (PlatformException ex) {
            // transient transport failure is treated as unknown RUN and bounded by threshold
            return registerUnknownRun(instanceId, ex.getMessage());
        }
        String jobStatus = text(body.get("jobStatus"));
        String returnedInstance = text(body.get("instanceid"));
        String jobMsg = text(body.get("jobMsg"));
        if (jobStatus == null || jobStatus.isBlank()) {
            return registerUnknownRun(instanceId, "上游未返回 jobStatus");
        }
        String normalized = jobStatus.trim().toUpperCase(Locale.ROOT);
        switch (normalized) {
            case "END" -> {
                unknownRunCounts.remove(instanceId);
                return new BatchStatusResult(instanceId, normalized, jobMsg, TaskState.SUCCEEDED, null, false);
            }
            case "EXP", "BRK" -> {
                unknownRunCounts.remove(instanceId);
                return new BatchStatusResult(instanceId, normalized, jobMsg, TaskState.FAILED,
                        ErrorCode.BATCH_SUBMIT_FAILED.code(), false);
            }
            case "MTP" -> {
                unknownRunCounts.remove(instanceId);
                return new BatchStatusResult(instanceId, normalized, jobMsg, TaskState.CANCELLED,
                        ErrorCode.BATCH_CANCEL_FAILED.code(), false);
            }
            case "RUN" -> {
                if (returnedInstance == null || returnedInstance.isBlank()) {
                    return registerUnknownRun(instanceId, jobMsg);
                }
                int count = unknownRunCounts.computeIfAbsent(instanceId, key -> new AtomicInteger()).incrementAndGet();
                if (count >= threshold()) {
                    unknownRunCounts.remove(instanceId);
                    log.warn("ACL batch status returned RUN without terminal record beyond threshold instanceId={} polls={}",
                            instanceId, count);
                    return new BatchStatusResult(instanceId, normalized, jobMsg, TaskState.TIMEOUT,
                            ErrorCode.BATCH_POLL_TIMEOUT.code(), true);
                }
                return new BatchStatusResult(instanceId, normalized, jobMsg, TaskState.RUNNING, null, false);
            }
            default -> {
                return registerUnknownRun(instanceId, jobStatus);
            }
        }
    }

    private BatchStatusResult registerUnknownRun(String instanceId, String jobMsg) {
        int count = unknownRunCounts.computeIfAbsent(instanceId, key -> new AtomicInteger()).incrementAndGet();
        if (count >= threshold()) {
            unknownRunCounts.remove(instanceId);
            log.warn("ACL batch status has no record beyond threshold instanceId={} polls={}", instanceId, count);
            return new BatchStatusResult(instanceId, "UNKNOWN", jobMsg, TaskState.TIMEOUT,
                    ErrorCode.BATCH_POLL_TIMEOUT.code(), true);
        }
        return new BatchStatusResult(instanceId, "RUN", jobMsg, TaskState.RUNNING, null, false);
    }

    public Map<String, Object> getJobList() {
        FinHttpClient.HttpResult httpResult = httpClient.postEmpty(
                baseUrl(), "/sysBatchApi/getJobList", timeout());
        Map<String, Object> result = new LinkedHashMap<>();
        Map<String, Object> parsed = httpResult.asMap();
        parsed.forEach((key, value) -> result.put(String.valueOf(key), value));
        return result;
    }

    public boolean health() {
        FinHttpClient.HttpResult httpResult = httpClient.get(baseUrl(), "/sysBatchApi/health", timeout());
        Object status = httpResult.asMap().get("status");
        return status != null && "UP".equalsIgnoreCase(String.valueOf(status).trim());
    }

    private TaskState mapStatus(String jobStatus, String instanceId) {
        if (jobStatus == null || jobStatus.isBlank()) {
            return instanceId == null || instanceId.isBlank() ? TaskState.FAILED : TaskState.RUNNING;
        }
        return switch (jobStatus.trim().toUpperCase(Locale.ROOT)) {
            case "RUN" -> TaskState.RUNNING;
            case "END" -> TaskState.SUCCEEDED;
            case "EXP", "BRK" -> TaskState.FAILED;
            case "MTP" -> TaskState.CANCELLED;
            default -> TaskState.FAILED;
        };
    }

    private String baseUrl() {
        return properties.getBatch().getBaseUrl();
    }

    private Duration timeout() {
        return properties.getBatch().getTimeout();
    }

    private int threshold() {
        return Math.max(1, properties.getBatch().getUnknownStatusThreshold());
    }

    private static String text(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String urlEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    public record BatchSubmitResult(String instanceId, String jobStatus, String jobMsg, TaskState state) {
    }

    public record BatchStatusResult(String instanceId,
                                    String jobStatus,
                                    String jobMsg,
                                    TaskState state,
                                    String errorCode,
                                    boolean timedOut) {
    }
}
