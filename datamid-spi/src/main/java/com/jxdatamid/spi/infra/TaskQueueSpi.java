package com.jxdatamid.spi.infra;

import com.jxdatamid.spi.model.TaskState;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Task queue SPI (lightweight DB-backed queue or heavy distributed queue).
 */
public interface TaskQueueSpi {

    String enqueue(QueueSubmission submission);

    Optional<QueuedTask> find(String taskId);

    List<QueuedTask> poll(String queueName, int maxCount, String workerId);

    boolean updateState(String taskId, TaskState expected, TaskState target, long lockVersion);

    boolean cancel(String taskId);

    record QueueSubmission(
            String taskId,
            String instanceId,
            String parentInstanceId,
            String queueName,
            String taskType,
            String idempotencyKey,
            Map<String, Object> payload,
            int maxRetry) {

        public QueueSubmission {
            if (taskId == null || taskId.isBlank()) {
                throw new IllegalArgumentException("taskId must not be blank");
            }
            if (queueName == null || queueName.isBlank()) {
                throw new IllegalArgumentException("queueName must not be blank");
            }
            payload = payload == null ? Map.of() : Map.copyOf(payload);
            if (maxRetry < 0) {
                maxRetry = 0;
            }
        }
    }

    record QueuedTask(
            String taskId,
            String instanceId,
            String parentInstanceId,
            String queueName,
            String taskType,
            TaskState state,
            long lockVersion,
            int retryCount,
            int maxRetry,
            Map<String, Object> payload,
            Instant createdAt,
            Instant updatedAt,
            Instant leaseExpireAt) {

        public QueuedTask {
            payload = payload == null ? Map.of() : Map.copyOf(payload);
        }
    }
}
