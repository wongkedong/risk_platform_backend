package com.jxrisk.app.acl.task;

import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks cancelled task ids so late downstream results are discarded when the downstream
 * service has no stop endpoint.
 */
@Component
public class TaskCancellationRegistry {

    private final Set<String> cancelledTaskIds = ConcurrentHashMap.newKeySet();

    public void markCancelled(String taskId) {
        if (taskId != null && !taskId.isBlank()) {
            cancelledTaskIds.add(taskId);
        }
    }

    public boolean isCancelled(String taskId) {
        return taskId != null && cancelledTaskIds.contains(taskId);
    }

    public void clear(String taskId) {
        if (taskId != null) {
            cancelledTaskIds.remove(taskId);
        }
    }
}
