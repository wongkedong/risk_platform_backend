package com.jxrisk.app.datamid.queue;

import com.jxdatamid.spi.model.TaskState;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Unified 8-state task state machine with CAS (optimistic lock) updates.
 * Terminal states never accept any further state transition.
 */
public class TaskStateMachine {

    private static final Map<TaskState, Set<TaskState>> TRANSITIONS = buildTransitions();

    private static final String CAS_UPDATE =
            "UPDATE jx_acl_task SET state = ?, lock_version = lock_version + 1, updated_at = ? "
                    + "WHERE task_id = ? AND state = ? AND lock_version = ?";

    private final DataSource dataSource;

    public TaskStateMachine() {
        this(null);
    }

    public TaskStateMachine(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    private static Map<TaskState, Set<TaskState>> buildTransitions() {
        Map<TaskState, Set<TaskState>> map = new EnumMap<>(TaskState.class);
        map.put(TaskState.PENDING_SUBMIT, EnumSet.of(
                TaskState.QUEUED, TaskState.CANCELLED, TaskState.FAILED, TaskState.TIMEOUT));
        map.put(TaskState.QUEUED, EnumSet.of(
                TaskState.RUNNING, TaskState.CANCELLING, TaskState.CANCELLED, TaskState.FAILED, TaskState.TIMEOUT));
        map.put(TaskState.RUNNING, EnumSet.of(
                TaskState.CANCELLING, TaskState.SUCCEEDED, TaskState.FAILED, TaskState.CANCELLED, TaskState.TIMEOUT));
        map.put(TaskState.CANCELLING, EnumSet.of(
                TaskState.CANCELLED, TaskState.FAILED, TaskState.TIMEOUT));
        map.put(TaskState.SUCCEEDED, EnumSet.noneOf(TaskState.class));
        map.put(TaskState.FAILED, EnumSet.noneOf(TaskState.class));
        map.put(TaskState.CANCELLED, EnumSet.noneOf(TaskState.class));
        map.put(TaskState.TIMEOUT, EnumSet.noneOf(TaskState.class));
        return Collections.unmodifiableMap(map);
    }

    public static boolean canTransition(TaskState from, TaskState to) {
        if (from == null || to == null || from == to || from.isTerminal()) {
            return false;
        }
        return TRANSITIONS.getOrDefault(from, Set.of()).contains(to);
    }

    public static boolean isTerminal(TaskState state) {
        return state != null && state.isTerminal();
    }

    public static Set<TaskState> allowedTargets(TaskState from) {
        if (from == null) {
            return Set.of();
        }
        return Collections.unmodifiableSet(TRANSITIONS.getOrDefault(from, Set.of()));
    }

    public boolean updateState(String taskId, TaskState expected, TaskState target, long lockVersion) {
        if (dataSource == null) {
            throw new IllegalStateException("TaskStateMachine has no DataSource configured");
        }
        try (Connection conn = dataSource.getConnection()) {
            return transitionWithCas(conn, taskId, expected, target, lockVersion);
        } catch (SQLException ex) {
            throw new IllegalStateException("Task state CAS update failed: " + ex.getMessage(), ex);
        }
    }

    public boolean transition(String taskId, TaskState expected, TaskState target, long lockVersion) {
        return updateState(taskId, expected, target, lockVersion);
    }

    static boolean transitionWithCas(Connection conn,
                                     String taskId,
                                     TaskState expected,
                                     TaskState target,
                                     long lockVersion) throws SQLException {
        if (taskId == null || taskId.isBlank()) {
            return false;
        }
        if (!canTransition(expected, target)) {
            return false;
        }
        try (PreparedStatement ps = conn.prepareStatement(CAS_UPDATE)) {
            ps.setString(1, target.name());
            ps.setTimestamp(2, Timestamp.from(Instant.now()));
            ps.setString(3, taskId);
            ps.setString(4, expected.name());
            ps.setLong(5, lockVersion);
            return ps.executeUpdate() == 1;
        }
    }

    static TaskState readState(Connection conn, String taskId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT state FROM jx_acl_task WHERE task_id = ?")) {
            ps.setString(1, taskId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    try {
                        return TaskState.valueOf(rs.getString(1));
                    } catch (IllegalArgumentException ex) {
                        return null;
                    }
                }
                return null;
            }
        }
    }
}
