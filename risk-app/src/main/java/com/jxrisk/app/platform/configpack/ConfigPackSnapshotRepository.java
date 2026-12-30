package com.jxrisk.app.platform.configpack;

import com.jxrisk.app.platform.config.PlatformDataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * MySQL repository owning {@code sys_config_pack_history}: versioned import/export history
 * with pre-import rollback snapshots.
 */
@Repository
public class ConfigPackSnapshotRepository {

    private final JdbcTemplate jdbc;

    public ConfigPackSnapshotRepository(PlatformDataSource platformDataSource) {
        this.jdbc = platformDataSource.jdbcTemplate();
    }

    public long insert(HistoryRow row) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO sys_config_pack_history "
                            + "(pack_name, schema_version, checksum, operation, status, summary_json, "
                            + "pack_json, snapshot_json, operated_by, created_at, rolled_back, "
                            + "rollback_of_history_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    new String[]{"id"});
            ps.setString(1, row.packName());
            ps.setString(2, row.schemaVersion());
            ps.setString(3, row.checksum());
            ps.setString(4, row.operation());
            ps.setString(5, row.status());
            ps.setString(6, row.summaryJson());
            ps.setString(7, row.packJson());
            ps.setString(8, row.snapshotJson());
            ps.setString(9, row.operatedBy());
            ps.setTimestamp(10, Timestamp.valueOf(
                    row.createdAt() == null ? LocalDateTime.now() : row.createdAt()));
            ps.setInt(11, row.rolledBack() ? 1 : 0);
            if (row.rollbackOfHistoryId() == null) {
                ps.setNull(12, java.sql.Types.BIGINT);
            } else {
                ps.setLong(12, row.rollbackOfHistoryId());
            }
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null && keyHolder.getKeys() != null) {
            for (java.util.Map.Entry<String, Object> entry : keyHolder.getKeys().entrySet()) {
                if (entry.getKey() != null && entry.getKey().equalsIgnoreCase("id")
                        && entry.getValue() instanceof Number number) {
                    key = number;
                    break;
                }
            }
        }
        if (key == null) {
            throw new IllegalStateException("Failed to obtain generated historyId");
        }
        return key.longValue();
    }

    public Optional<HistoryRow> findById(long id) {
        List<HistoryRow> rows = jdbc.query(
                "SELECT id, pack_name, schema_version, checksum, operation, status, summary_json, "
                        + "pack_json, snapshot_json, operated_by, created_at, rolled_back, "
                        + "rolled_back_at, rollback_of_history_id "
                        + "FROM sys_config_pack_history WHERE id = ?",
                (rs, rowNum) -> mapRow(rs), id);
        return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
    }

    public void markRolledBack(long id, LocalDateTime rolledBackAt) {
        jdbc.update("UPDATE sys_config_pack_history SET rolled_back = 1, rolled_back_at = ? WHERE id = ?",
                Timestamp.valueOf(rolledBackAt), id);
    }

    private static HistoryRow mapRow(ResultSet rs) throws SQLException {
        long rollbackIdValue = rs.getLong("rollback_of_history_id");
        Long rollbackOf = rs.wasNull() ? null : rollbackIdValue;
        Timestamp createdAt = rs.getTimestamp("created_at");
        Timestamp rolledBackAt = rs.getTimestamp("rolled_back_at");
        return new HistoryRow(
                rs.getLong("id"),
                rs.getString("pack_name"),
                rs.getString("schema_version"),
                rs.getString("checksum"),
                rs.getString("operation"),
                rs.getString("status"),
                rs.getString("summary_json"),
                rs.getString("pack_json"),
                rs.getString("snapshot_json"),
                rs.getString("operated_by"),
                createdAt == null ? null : createdAt.toLocalDateTime(),
                rs.getInt("rolled_back") != 0,
                rolledBackAt == null ? null : rolledBackAt.toLocalDateTime(),
                rollbackOf);
    }

    public record HistoryRow(
            Long id,
            String packName,
            String schemaVersion,
            String checksum,
            String operation,
            String status,
            String summaryJson,
            String packJson,
            String snapshotJson,
            String operatedBy,
            LocalDateTime createdAt,
            boolean rolledBack,
            LocalDateTime rolledBackAt,
            Long rollbackOfHistoryId) {
    }
}
