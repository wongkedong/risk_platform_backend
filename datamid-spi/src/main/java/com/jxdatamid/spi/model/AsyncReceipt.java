package com.jxdatamid.spi.model;

import java.time.Instant;

/**
 * Asynchronous task receipt.
 */
public record AsyncReceipt(
        String taskId,
        String instanceId,
        String parentInstanceId,
        String taskType,
        TaskState state,
        int progressPercent,
        int retryCount,
        int maxRetry,
        Instant submittedAt,
        Instant startedAt,
        Instant finishedAt,
        boolean cancelable,
        String errorCode,
        String errorMessage) {

    public AsyncReceipt {
        if (taskId == null || taskId.isBlank()) {
            throw new IllegalArgumentException("taskId must not be blank");
        }
        if (state == null) {
            throw new IllegalArgumentException("state must not be null");
        }
        if (progressPercent < 0 || progressPercent > 100) {
            throw new IllegalArgumentException("progressPercent must be within 0..100");
        }
    }

    public static AsyncReceipt queued(String taskId, String instanceId, String taskType, Instant submittedAt) {
        return new AsyncReceipt(
                taskId, instanceId, null, taskType, TaskState.QUEUED,
                0, 0, 0, submittedAt, null, null, true, null, null);
    }
}
