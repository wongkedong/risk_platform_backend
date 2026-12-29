package com.jxrisk.app.acl.task;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * In-memory per-task event store for SSE push: snapshot first, monotonic progress events,
 * terminal event and 15s heartbeat, with Last-Event-ID resume support.
 */
@Component
public class AclTaskEventStore {

    private static final Logger log = LoggerFactory.getLogger(AclTaskEventStore.class);
    private static final long EMITTER_TIMEOUT_MS = 600_000L;
    private static final long HEARTBEAT_INTERVAL_SECONDS = 15L;

    private final ConcurrentMap<String, Channel> channels = new ConcurrentHashMap<>();
    private final ScheduledExecutorService heartbeatScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "acl-sse-heartbeat");
        thread.setDaemon(true);
        return thread;
    });

    public AclTaskEventStore() {
        heartbeatScheduler.scheduleAtFixedRate(this::sendHeartbeats,
                HEARTBEAT_INTERVAL_SECONDS, HEARTBEAT_INTERVAL_SECONDS, TimeUnit.SECONDS);
    }

    public AclTaskEvent publishProgress(String taskId,
                                        String state,
                                        String phase,
                                        int progressPercent,
                                        String message) {
        return publish(taskId, "progress", state, phase, progressPercent, message, null, false);
    }

    public AclTaskEvent publishTerminal(String taskId,
                                        String state,
                                        int progressPercent,
                                        String message,
                                        String errorCode) {
        return publish(taskId, "terminal", state, "TERMINAL", progressPercent, message, errorCode, true);
    }

    private AclTaskEvent publish(String taskId,
                                 String type,
                                 String state,
                                 String phase,
                                 int progressPercent,
                                 String message,
                                 String errorCode,
                                 boolean terminal) {
        Channel channel = channels.computeIfAbsent(taskId, key -> new Channel());
        synchronized (channel) {
            long seq = channel.seq + 1;
            channel.seq = seq;
            AclTaskEvent event = new AclTaskEvent(
                    seq, type, taskId, state, phase, progressPercent,
                    message == null ? "" : message, errorCode,
                    Instant.now().toString());
            channel.events.add(event);
            if (channel.events.size() > 1000) {
                channel.events.remove(0);
            }
            for (SseEmitter emitter : new ArrayList<>(channel.subscribers)) {
                try {
                    sendEvent(emitter, event);
                } catch (Exception ex) {
                    channel.subscribers.remove(emitter);
                    try {
                        emitter.completeWithError(ex);
                    } catch (Exception ignored) {
                        // emitter already closed
                    }
                }
            }
            if (terminal) {
                for (SseEmitter emitter : new ArrayList<>(channel.subscribers)) {
                    try {
                        emitter.complete();
                    } catch (Exception ignored) {
                        // emitter already closed
                    }
                }
                channel.subscribers.clear();
            }
            return event;
        }
    }

    public SseEmitter subscribe(String taskId, Long lastEventId, TaskSnapshot snapshot) {
        SseEmitter emitter = new SseEmitter(EMITTER_TIMEOUT_MS);
        Channel channel = channels.computeIfAbsent(taskId, key -> new Channel());
        emitter.onCompletion(() -> removeSubscriber(taskId, emitter));
        emitter.onTimeout(() -> {
            removeSubscriber(taskId, emitter);
            try {
                emitter.complete();
            } catch (Exception ignored) {
                // emitter already closed
            }
        });
        emitter.onError(ex -> removeSubscriber(taskId, emitter));

        synchronized (channel) {
            try {
                long snapshotSeq = channel.seq;
                Map<String, Object> snapshotData = new LinkedHashMap<>();
                snapshotData.put("type", "snapshot");
                snapshotData.put("taskId", taskId);
                snapshotData.put("seq", snapshotSeq);
                snapshotData.put("state", snapshot.state());
                snapshotData.put("phase", snapshot.phase());
                snapshotData.put("progressPercent", snapshot.progressPercent());
                snapshotData.put("message", snapshot.message() == null ? "" : snapshot.message());
                snapshotData.put("timestamp", Instant.now().toString());
                try {
                    emitter.send(SseEmitter.event()
                            .name("snapshot")
                            .id(String.valueOf(snapshotSeq))
                            .data(snapshotData, MediaType.APPLICATION_JSON));
                } catch (IOException ex) {
                    throw new IllegalStateException("SSE snapshot send failed", ex);
                }

                long afterSeq = lastEventId == null ? 0L : Math.max(0L, lastEventId);
                boolean terminalSent = snapshot.terminal();
                for (AclTaskEvent event : new ArrayList<>(channel.events)) {
                    if (event.seq() <= afterSeq) {
                        continue;
                    }
                    sendEvent(emitter, event);
                    if ("terminal".equals(event.type())) {
                        terminalSent = true;
                    }
                }
                if (terminalSent) {
                    emitter.complete();
                } else {
                    channel.subscribers.add(emitter);
                }
            } catch (Exception ex) {
                removeSubscriber(taskId, emitter);
                try {
                    emitter.completeWithError(ex);
                } catch (Exception ignored) {
                    // emitter already closed
                }
            }
        }
        return emitter;
    }

    public List<AclTaskEvent> eventsAfter(String taskId, Long afterSeq) {
        Channel channel = channels.get(taskId);
        if (channel == null) {
            return List.of();
        }
        synchronized (channel) {
            long after = afterSeq == null ? 0L : Math.max(0L, afterSeq);
            List<AclTaskEvent> result = new ArrayList<>();
            for (AclTaskEvent event : channel.events) {
                if (event.seq() > after) {
                    result.add(event);
                }
            }
            return List.copyOf(result);
        }
    }

    public List<AclTaskEvent> allEvents(String taskId) {
        return eventsAfter(taskId, 0L);
    }

    public void clear(String taskId) {
        channels.remove(taskId);
    }

    private void sendEvent(SseEmitter emitter, AclTaskEvent event) throws IOException {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("type", event.type());
        data.put("taskId", event.taskId());
        data.put("seq", event.seq());
        data.put("state", event.state());
        data.put("phase", event.phase());
        data.put("progressPercent", event.progressPercent());
        data.put("message", event.message());
        if (event.errorCode() != null) {
            data.put("errorCode", event.errorCode());
        }
        data.put("timestamp", event.timestamp());
        emitter.send(SseEmitter.event()
                .name(event.type())
                .id(String.valueOf(event.seq()))
                .data(data, MediaType.APPLICATION_JSON));
    }

    private void removeSubscriber(String taskId, SseEmitter emitter) {
        Channel channel = channels.get(taskId);
        if (channel != null) {
            synchronized (channel) {
                channel.subscribers.remove(emitter);
            }
        }
    }

    private void sendHeartbeats() {
        for (Map.Entry<String, Channel> entry : channels.entrySet()) {
            String taskId = entry.getKey();
            Channel channel = entry.getValue();
            synchronized (channel) {
                if (channel.subscribers.isEmpty()) {
                    continue;
                }
                Map<String, Object> data = new LinkedHashMap<>();
                data.put("type", "heartbeat");
                data.put("taskId", taskId);
                data.put("timestamp", Instant.now().toString());
                for (SseEmitter emitter : new ArrayList<>(channel.subscribers)) {
                    try {
                        emitter.send(SseEmitter.event()
                                .name("heartbeat")
                                .data(data, MediaType.APPLICATION_JSON));
                    } catch (Exception ex) {
                        channel.subscribers.remove(emitter);
                    }
                }
            }
        }
    }

    @PreDestroy
    public void shutdown() {
        heartbeatScheduler.shutdownNow();
    }

    private static final class Channel {
        private long seq;
        private final List<AclTaskEvent> events = new ArrayList<>();
        private final List<SseEmitter> subscribers = new ArrayList<>();
    }

    public record TaskSnapshot(
            String taskId,
            String state,
            String phase,
            int progressPercent,
            String message,
            boolean terminal) {
    }

    public record AclTaskEvent(
            long seq,
            String type,
            String taskId,
            String state,
            String phase,
            int progressPercent,
            String message,
            String errorCode,
            String timestamp) {
    }
}
