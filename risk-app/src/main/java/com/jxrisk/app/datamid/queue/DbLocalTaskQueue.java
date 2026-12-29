package com.jxrisk.app.datamid.queue;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxdatamid.spi.infra.TaskQueueSpi;
import com.jxdatamid.spi.model.TaskState;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Lightweight database-backed local task queue using {@code jx_acl_task} and
 * {@code jx_acl_idempotency}. All state changes are CAS guarded by state + lock_version.
 */
public class DbLocalTaskQueue implements TaskQueueSpi {

    private static final Duration DEFAULT_LEASE = Duration.ofMinutes(5);
    private static final TypeReference<LinkedHashMap<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private static final String INSERT_TASK =
            "INSERT INTO jx_acl_task (task_id, instance_id, parent_instance_id, queue_name, task_type, state, "
                    + "progress_percent, idempotency_key, biz_date, payload_json, retry_count, max_retry, "
                    + "lock_version, created_at, updated_at) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String SELECT_COLUMNS =
            "SELECT task_id, instance_id, parent_instance_id, queue_name, task_type, state, "
                    + "progress_percent, idempotency_key, biz_date, payload_json, result_ref_json, "
                    + "error_code, error_message, retry_count, max_retry, lock_version, lease_expire_at, "
                    + "created_at, updated_at FROM jx_acl_task ";

    private final DataSource dataSource;
    private final ObjectMapper objectMapper;
    private final TaskStateMachine stateMachine;
    private final Duration defaultLease;

    public DbLocalTaskQueue(DataSource dataSource) {
        this(dataSource, new ObjectMapper(), new TaskStateMachine(dataSource), DEFAULT_LEASE);
    }

    public DbLocalTaskQueue(DataSource dataSource, ObjectMapper objectMapper) {
        this(dataSource, objectMapper, new TaskStateMachine(dataSource), DEFAULT_LEASE);
    }

    public DbLocalTaskQueue(DataSource dataSource, TaskStateMachine stateMachine) {
        this(dataSource, new ObjectMapper(), stateMachine, DEFAULT_LEASE);
    }

    public DbLocalTaskQueue(DataSource dataSource,
                            ObjectMapper objectMapper,
                            TaskStateMachine stateMachine,
                            Duration defaultLease) {
        if (dataSource == null) {
            throw new IllegalArgumentException("dataSource must not be null");
        }
        this.dataSource = dataSource;
        this.objectMapper = objectMapper == null ? new ObjectMapper() : objectMapper;
        this.stateMachine = stateMachine == null ? new TaskStateMachine(dataSource) : stateMachine;
        this.defaultLease = defaultLease == null || defaultLease.isNegative() || defaultLease.isZero()
                ? DEFAULT_LEASE : defaultLease;
    }

    @Override
    public String enqueue(QueueSubmission submission) {
        if (submission == null) {
            throw new IllegalArgumentException("submission must not be null");
        }
        String idempotencyKey = submission.idempotencyKey();
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            Optional<String> existing = findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                return existing.get();
            }
        }
        Instant now = Instant.now();
        String payloadJson = writePayload(submission.payload());
        String bizDate = extractBizDate(submission.payload());
        try (Connection conn = dataSource.getConnection()) {
            if (idempotencyKey != null && !idempotencyKey.isBlank()) {
                Optional<String> existing = findByIdempotencyKey(conn, idempotencyKey, now);
                if (existing.isPresent()) {
                    return existing.get();
                }
            }
            try (PreparedStatement ps = conn.prepareStatement(INSERT_TASK)) {
                ps.setString(1, submission.taskId());
                ps.setString(2, submission.instanceId());
                ps.setString(3, submission.parentInstanceId());
                ps.setString(4, submission.queueName());
                ps.setString(5, submission.taskType());
                ps.setString(6, TaskState.QUEUED.name());
                ps.setInt(7, 0);
                ps.setString(8, idempotencyKey);
                ps.setString(9, bizDate);
                ps.setString(10, payloadJson);
                ps.setInt(11, 0);
                ps.setInt(12, submission.maxRetry());
                ps.setLong(13, 0L);
                Timestamp ts = Timestamp.from(now);
                ps.setTimestamp(14, ts);
                ps.setTimestamp(15, ts);
                ps.executeUpdate();
            } catch (SQLException ex) {
                if (isConstraintViolation(ex) && idempotencyKey != null && !idempotencyKey.isBlank()) {
                    Optional<String> existing = findByIdempotencyKey(idempotencyKey);
                    if (existing.isPresent()) {
                        return existing.get();
                    }
                }
                throw new IllegalStateException("Failed to enqueue task " + submission.taskId() + ": " + ex.getMessage(), ex);
            }
            if (idempotencyKey != null && !idempotencyKey.isBlank()) {
                String sql = "INSERT INTO jx_acl_idempotency "
                        + "(idempotency_key, scope, task_id, request_digest, created_at, expire_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?)";
                try (PreparedStatement ps = conn.prepareStatement(sql)) {
                    ps.setString(1, idempotencyKey);
                    ps.setString(2, submission.queueName());
                    ps.setString(3, submission.taskId());
                    ps.setString(4, String.valueOf(submission.payload().hashCode()));
                    ps.setTimestamp(5, Timestamp.from(now));
                    ps.setTimestamp(6, Timestamp.from(now.plus(Duration.ofDays(1))));
                    ps.executeUpdate();
                } catch (SQLException ex) {
                    if (!isConstraintViolation(ex)) {
                        throw new IllegalStateException("Failed to persist idempotency key: " + ex.getMessage(), ex);
                    }
                }
            }
            return submission.taskId();
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to enqueue task " + submission.taskId() + ": " + ex.getMessage(), ex);
        }
    }

    private Optional<String> findByIdempotencyKey(String idempotencyKey) {
        try (Connection conn = dataSource.getConnection()) {
            return findByIdempotencyKey(conn, idempotencyKey, Instant.now());
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to lookup idempotency key: " + ex.getMessage(), ex);
        }
    }

    private Optional<String> findByIdempotencyKey(Connection conn, String idempotencyKey, Instant now)
            throws SQLException {
        String sql = "SELECT task_id, expire_at FROM jx_acl_idempotency WHERE idempotency_key = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, idempotencyKey);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Timestamp expireAt = rs.getTimestamp(2);
                    if (expireAt == null || expireAt.toInstant().isAfter(now)) {
                        return Optional.of(rs.getString(1));
                    }
                }
            }
        }
        String taskSql = "SELECT task_id FROM jx_acl_task WHERE idempotency_key = ? ORDER BY created_at ASC";
        try (PreparedStatement ps = conn.prepareStatement(taskSql)) {
            ps.setString(1, idempotencyKey);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(rs.getString(1));
                }
            }
        }
        return Optional.empty();
    }

    @Override
    public Optional<QueuedTask> find(String taskId) {
        if (taskId == null || taskId.isBlank()) {
            return Optional.empty();
        }
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_COLUMNS + "WHERE task_id = ?")) {
            ps.setString(1, taskId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapTask(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to load task " + taskId + ": " + ex.getMessage(), ex);
        }
    }

    @Override
    public List<QueuedTask> poll(String queueName, int maxCount, String workerId) {
        if (queueName == null || queueName.isBlank() || maxCount <= 0) {
            return List.of();
        }
        String sql = SELECT_COLUMNS
                + "WHERE queue_name = ? AND state = ? ORDER BY created_at ASC, task_id ASC LIMIT ?";
        List<QueuedTask> claimed = new ArrayList<>();
        Instant now = Instant.now();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, queueName);
            ps.setString(2, TaskState.QUEUED.name());
            ps.setInt(3, maxCount);
            List<QueuedTask> candidates = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    candidates.add(mapTask(rs));
                }
            }
            for (QueuedTask candidate : candidates) {
                Instant lease = now.plus(defaultLease);
                String update = "UPDATE jx_acl_task SET state = ?, lease_expire_at = ?, updated_at = ?, "
                        + "lock_version = lock_version + 1 WHERE task_id = ? AND state = ? AND lock_version = ?";
                try (PreparedStatement ups = conn.prepareStatement(update)) {
                    ups.setString(1, TaskState.RUNNING.name());
                    ups.setTimestamp(2, Timestamp.from(lease));
                    ups.setTimestamp(3, Timestamp.from(now));
                    ups.setString(4, candidate.taskId());
                    ups.setString(5, TaskState.QUEUED.name());
                    ups.setLong(6, candidate.lockVersion());
                    if (ups.executeUpdate() == 1) {
                        claimed.add(new QueuedTask(
                                candidate.taskId(), candidate.instanceId(), candidate.parentInstanceId(),
                                candidate.queueName(), candidate.taskType(), TaskState.RUNNING,
                                candidate.lockVersion() + 1, candidate.retryCount(), candidate.maxRetry(),
                                candidate.payload(), candidate.createdAt(), now, lease));
                    }
                }
            }
            return List.copyOf(claimed);
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to poll queue " + queueName + ": " + ex.getMessage(), ex);
        }
    }

    @Override
    public boolean updateState(String taskId, TaskState expected, TaskState target, long lockVersion) {
        return stateMachine.updateState(taskId, expected, target, lockVersion);
    }

    @Override
    public boolean cancel(String taskId) {
        Optional<QueuedTask> found = find(taskId);
        if (found.isEmpty()) {
            return false;
        }
        QueuedTask task = found.get();
        TaskState current = task.state();
        if (current == null || current.isTerminal()) {
            return false;
        }
        TaskState target = switch (current) {
            case PENDING_SUBMIT, QUEUED -> TaskState.CANCELLED;
            case RUNNING -> TaskState.CANCELLING;
            case CANCELLING -> TaskState.CANCELLED;
            default -> null;
        };
        if (target == null) {
            return false;
        }
        return stateMachine.updateState(taskId, current, target, task.lockVersion());
    }

    public boolean markRunning(String taskId) {
        return transitionFromCurrent(taskId, TaskState.RUNNING);
    }

    public boolean markSucceeded(String taskId) {
        return transitionFromCurrent(taskId, TaskState.SUCCEEDED);
    }

    public boolean markFailed(String taskId, String errorCode, String errorMessage) {
        Optional<QueuedTask> found = find(taskId);
        if (found.isEmpty()) {
            return false;
        }
        QueuedTask task = found.get();
        if (task.state() == null || task.state().isTerminal()) {
            return false;
        }
        if (!TaskStateMachine.canTransition(task.state(), TaskState.FAILED)) {
            return false;
        }
        String sql = "UPDATE jx_acl_task SET state = ?, error_code = ?, error_message = ?, "
                + "lock_version = lock_version + 1, updated_at = ? "
                + "WHERE task_id = ? AND state = ? AND lock_version = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, TaskState.FAILED.name());
            ps.setString(2, errorCode);
            ps.setString(3, errorMessage);
            ps.setTimestamp(4, Timestamp.from(Instant.now()));
            ps.setString(5, taskId);
            ps.setString(6, task.state().name());
            ps.setLong(7, task.lockVersion());
            return ps.executeUpdate() == 1;
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to mark task FAILED: " + ex.getMessage(), ex);
        }
    }

    public boolean updateProgress(String taskId, int progressPercent) {
        int clamped = Math.max(0, Math.min(100, progressPercent));
        String sql = "UPDATE jx_acl_task SET progress_percent = ?, updated_at = ? WHERE task_id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, clamped);
            ps.setTimestamp(2, Timestamp.from(Instant.now()));
            ps.setString(3, taskId);
            return ps.executeUpdate() == 1;
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to update task progress: " + ex.getMessage(), ex);
        }
    }

    private boolean transitionFromCurrent(String taskId, TaskState target) {
        Optional<QueuedTask> found = find(taskId);
        if (found.isEmpty()) {
            return false;
        }
        QueuedTask task = found.get();
        if (task.state() == null || !TaskStateMachine.canTransition(task.state(), target)) {
            return false;
        }
        return stateMachine.updateState(taskId, task.state(), target, task.lockVersion());
    }

    private QueuedTask mapTask(ResultSet rs) throws SQLException {
        String taskId = rs.getString("task_id");
        TaskState state;
        try {
            state = TaskState.valueOf(rs.getString("state"));
        } catch (IllegalArgumentException | NullPointerException ex) {
            state = TaskState.PENDING_SUBMIT;
        }
        return new QueuedTask(
                taskId,
                rs.getString("instance_id"),
                rs.getString("parent_instance_id"),
                rs.getString("queue_name"),
                rs.getString("task_type"),
                state,
                rs.getLong("lock_version"),
                rs.getInt("retry_count"),
                rs.getInt("max_retry"),
                readPayload(rs.getString("payload_json")),
                toInstant(rs.getTimestamp("created_at")),
                toInstant(rs.getTimestamp("updated_at")),
                toInstant(rs.getTimestamp("lease_expire_at")));
    }

    private Map<String, Object> readPayload(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            LinkedHashMap<String, Object> map = objectMapper.readValue(json, MAP_TYPE);
            return map == null ? Map.of() : map;
        } catch (Exception ex) {
            return Map.of();
        }
    }

    private String writePayload(Map<String, Object> payload) {
        try {
            return objectMapper.writeValueAsString(payload == null ? Map.of() : payload);
        } catch (Exception ex) {
            throw new IllegalArgumentException("Unable to serialize task payload: " + ex.getMessage(), ex);
        }
    }

    private static String extractBizDate(Map<String, Object> payload) {
        if (payload == null) {
            return null;
        }
        Object value = payload.get("bizDate");
        if (value == null) {
            value = payload.get("biz_date");
        }
        return value == null ? null : String.valueOf(value);
    }

    private static Instant toInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }

    private static boolean isConstraintViolation(SQLException ex) {
        if (ex instanceof SQLIntegrityConstraintViolationException) {
            return true;
        }
        String state = ex.getSQLState();
        return state != null && state.startsWith("23");
    }
}
