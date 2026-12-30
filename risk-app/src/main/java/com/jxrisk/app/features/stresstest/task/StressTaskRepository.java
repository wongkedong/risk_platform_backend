package com.jxrisk.app.features.stresstest.task;

import com.jxrisk.app.platform.config.PlatformDataSource;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * MySQL repository for {@code st_task_run}. All columns are mapped explicitly and rows are
 * never physically removed (logical deletion via {@code deleted}).
 */
@Repository
@ConditionalOnProperty(name = "features.stresstest.enabled", havingValue = "true", matchIfMissing = true)
public class StressTaskRepository {

    public static final String TABLE = "st_task_run";

    private static final String SELECT_COLUMNS =
            "id, task_id, template_snapshot_json, scenario_snapshot_json, biz_date, port_ids_json, "
                    + "engine_type, status, progress, error_message, duration_ms, "
                    + "created_by, created_at, updated_by, updated_at, deleted";

    private final JdbcTemplate jdbc;

    public StressTaskRepository(PlatformDataSource platformDataSource) {
        this.jdbc = platformDataSource.jdbcTemplate();
    }

    public long insert(TaskRunRow row) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO " + TABLE + " (task_id, template_snapshot_json, scenario_snapshot_json, "
                            + "biz_date, port_ids_json, engine_type, status, progress, error_message, "
                            + "duration_ms, created_by, created_at, updated_by, updated_at, deleted) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    new String[]{"id"});
            ps.setString(1, row.taskId());
            ps.setString(2, row.templateSnapshotJson());
            ps.setString(3, row.scenarioSnapshotJson());
            ps.setDate(4, Date.valueOf(row.bizDate()));
            ps.setString(5, row.portIdsJson());
            ps.setString(6, row.engineType());
            ps.setString(7, row.status());
            ps.setInt(8, row.progress());
            ps.setString(9, row.errorMessage());
            if (row.durationMs() == null) {
                ps.setNull(10, java.sql.Types.BIGINT);
            } else {
                ps.setLong(10, row.durationMs());
            }
            ps.setString(11, row.createdBy());
            ps.setTimestamp(12, Timestamp.valueOf(row.createdAt()));
            ps.setString(13, row.updatedBy());
            ps.setTimestamp(14, Timestamp.valueOf(row.updatedAt()));
            ps.setInt(15, row.deleted());
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("Failed to obtain generated id for st_task_run");
        }
        return key.longValue();
    }

    public TaskRunRow findByTaskId(String taskId) {
        List<TaskRunRow> rows = jdbc.query(
                "SELECT " + SELECT_COLUMNS + " FROM " + TABLE
                        + " WHERE task_id = ? AND deleted = 0",
                (rs, rowNum) -> mapRow(rs), taskId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public long count(String status, String engineType) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM " + TABLE + " WHERE deleted = 0");
        List<Object> args = new ArrayList<>();
        appendFilters(sql, args, status, engineType);
        Long total = jdbc.queryForObject(sql.toString(), Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public List<TaskRunRow> findPage(String status, String engineType, int offset, int limit) {
        StringBuilder sql = new StringBuilder("SELECT " + SELECT_COLUMNS + " FROM " + TABLE
                + " WHERE deleted = 0");
        List<Object> args = new ArrayList<>();
        appendFilters(sql, args, status, engineType);
        sql.append(" ORDER BY id DESC LIMIT ? OFFSET ?");
        args.add(limit);
        args.add(offset);
        return List.copyOf(jdbc.query(sql.toString(), (rs, rowNum) -> mapRow(rs), args.toArray()));
    }

    public int updateExecution(String taskId,
                               String status,
                               int progress,
                               String errorMessage,
                               Long durationMs,
                               String operator,
                               LocalDateTime now) {
        String sql = "UPDATE " + TABLE + " SET status = ?, progress = ?, error_message = ?, "
                + "duration_ms = ?, updated_by = ?, updated_at = ? WHERE task_id = ? AND deleted = 0";
        return jdbc.update(sql, status, progress, errorMessage, durationMs,
                operator, Timestamp.valueOf(now), taskId);
    }

    private static void appendFilters(StringBuilder sql, List<Object> args,
                                      String status, String engineType) {
        if (status != null && !status.isBlank()) {
            sql.append(" AND status = ?");
            args.add(status.trim());
        }
        if (engineType != null && !engineType.isBlank()) {
            sql.append(" AND engine_type = ?");
            args.add(engineType.trim());
        }
    }

    private static TaskRunRow mapRow(ResultSet rs) throws SQLException {
        java.sql.Date bizDate = rs.getDate("biz_date");
        long duration = rs.getLong("duration_ms");
        Long durationValue = rs.wasNull() ? null : duration;
        return new TaskRunRow(
                rs.getLong("id"),
                rs.getString("task_id"),
                rs.getString("template_snapshot_json"),
                rs.getString("scenario_snapshot_json"),
                bizDate == null ? null : bizDate.toLocalDate(),
                rs.getString("port_ids_json"),
                rs.getString("engine_type"),
                rs.getString("status"),
                rs.getInt("progress"),
                rs.getString("error_message"),
                durationValue,
                rs.getString("created_by"),
                dateTime(rs, "created_at"),
                rs.getString("updated_by"),
                dateTime(rs, "updated_at"),
                rs.getInt("deleted"));
    }

    private static LocalDateTime dateTime(ResultSet rs, String column) throws SQLException {
        Timestamp ts = rs.getTimestamp(column);
        return ts == null ? null : ts.toLocalDateTime();
    }

    public record TaskRunRow(
            Long id,
            String taskId,
            String templateSnapshotJson,
            String scenarioSnapshotJson,
            LocalDate bizDate,
            String portIdsJson,
            String engineType,
            String status,
            int progress,
            String errorMessage,
            Long durationMs,
            String createdBy,
            LocalDateTime createdAt,
            String updatedBy,
            LocalDateTime updatedAt,
            int deleted) {
    }
}
