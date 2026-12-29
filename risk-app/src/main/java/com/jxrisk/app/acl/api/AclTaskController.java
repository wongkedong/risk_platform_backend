package com.jxrisk.app.acl.api;

import com.jxdatamid.spi.model.AsyncReceipt;
import com.jxrisk.app.acl.fin.FinAsyncStressAdapter;
import com.jxrisk.app.acl.task.AclTaskEventStore;
import com.jxrisk.ext.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.UUID;

/**
 * Task query/cancel/SSE endpoints backed by the unified 8-state task machine.
 */
@RestController
@RequestMapping("/api/v1/acl/tasks")
public class AclTaskController {

    private final FinAsyncStressAdapter asyncAdapter;
    private final AclTaskEventStore eventStore;

    public AclTaskController(FinAsyncStressAdapter asyncAdapter, AclTaskEventStore eventStore) {
        this.asyncAdapter = asyncAdapter;
        this.eventStore = eventStore;
    }

    @GetMapping("/{taskId}/receipt")
    public ApiResponse<AsyncReceipt> receipt(@PathVariable("taskId") String taskId,
                                             HttpServletRequest request) {
        return ApiResponse.ok(asyncAdapter.getReceipt(taskId), traceId(request), request.getRequestURI());
    }

    @GetMapping("/{taskId}/events")
    public ApiResponse<List<AclTaskEventStore.AclTaskEvent>> events(
            @PathVariable("taskId") String taskId,
            @RequestParam(value = "afterSeq", required = false) Long afterSeq,
            HttpServletRequest request) {
        List<AclTaskEventStore.AclTaskEvent> events = asyncAdapter.events(taskId, afterSeq);
        return ApiResponse.ok(events, traceId(request), request.getRequestURI());
    }

    @GetMapping(value = "/{taskId}/events/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter eventsStream(
            @PathVariable("taskId") String taskId,
            @RequestParam(value = "lastEventId", required = false) Long lastEventIdParam,
            @org.springframework.web.bind.annotation.RequestHeader(
                    value = "Last-Event-ID", required = false) String lastEventIdHeader) {
        Long lastEventId = parseLong(lastEventIdHeader);
        if (lastEventId == null) {
            lastEventId = lastEventIdParam;
        }
        AclTaskEventStore.TaskSnapshot snapshot = asyncAdapter.snapshot(taskId);
        return eventStore.subscribe(taskId, lastEventId, snapshot);
    }

    @PostMapping("/{taskId}/cancel")
    public ApiResponse<AsyncReceipt> cancel(@PathVariable("taskId") String taskId,
                                            HttpServletRequest request) {
        return ApiResponse.ok(asyncAdapter.cancelTask(taskId), traceId(request), request.getRequestURI());
    }

    private static Long parseLong(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
