package com.jxrisk.app.features.stresstest.config;

import com.jxrisk.app.platform.config.PlatformDataSource;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * MySQL repository for {@code st_scenario}. All columns are mapped explicitly and deletion
 * is logical ({@code deleted = 1}).
 */
@Repository
@ConditionalOnProperty(name = "features.stresstest.enabled", havingValue = "true", matchIfMissing = true)
public class ScenarioRepository {

    public static final String TABLE = "st_scenario";

    private static final String SELECT_COLUMNS =
            "id, scenario_code, scenario_name, scenario_type, shock_params_json, status, "
                    + "created_by, created_at, updated_by, updated_at, deleted";

    private final JdbcTemplate jdbc;

    public ScenarioRepository(PlatformDataSource platformDataSource) {
        this.jdbc = platformDataSource.jdbcTemplate();
    }

    public List<ScenarioRow> findAll() {
        return List.copyOf(jdbc.query(
                "SELECT " + SELECT_COLUMNS + " FROM " + TABLE
                        + " WHERE deleted = 0 ORDER BY id",
                (rs, rowNum) -> mapRow(rs)));
    }

    public ScenarioRow findById(long id) {
        List<ScenarioRow> rows = jdbc.query(
                "SELECT " + SELECT_COLUMNS + " FROM " + TABLE
                        + " WHERE id = ? AND deleted = 0",
                (rs, rowNum) -> mapRow(rs), id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public ScenarioRow findByCode(String scenarioCode) {
        List<ScenarioRow> rows = jdbc.query(
                "SELECT " + SELECT_COLUMNS + " FROM " + TABLE
                        + " WHERE scenario_code = ? AND deleted = 0",
                (rs, rowNum) -> mapRow(rs), scenarioCode);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public long insert(ScenarioRow row) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO " + TABLE + " (scenario_code, scenario_name, scenario_type, "
                            + "shock_params_json, status, created_by, created_at, updated_by, "
                            + "updated_at, deleted) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    new String[]{"id"});
            ps.setString(1, row.scenarioCode());
            ps.setString(2, row.scenarioName());
            ps.setString(3, row.scenarioType());
            ps.setString(4, row.shockParamsJson());
            ps.setString(5, row.status());
            ps.setString(6, row.createdBy());
            ps.setTimestamp(7, Timestamp.valueOf(row.createdAt()));
            ps.setString(8, row.updatedBy());
            ps.setTimestamp(9, Timestamp.valueOf(row.updatedAt()));
            ps.setInt(10, row.deleted());
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("Failed to obtain generated id for st_scenario");
        }
        return key.longValue();
    }

    public int update(ScenarioRow row) {
        return jdbc.update(
                "UPDATE " + TABLE + " SET scenario_code = ?, scenario_name = ?, scenario_type = ?, "
                        + "shock_params_json = ?, status = ?, updated_by = ?, updated_at = ? "
                        + "WHERE id = ? AND deleted = 0",
                row.scenarioCode(), row.scenarioName(), row.scenarioType(), row.shockParamsJson(),
                row.status(), row.updatedBy(), Timestamp.valueOf(row.updatedAt()), row.id());
    }

    public int softDelete(long id, String operator, LocalDateTime now) {
        return jdbc.update(
                "UPDATE " + TABLE + " SET deleted = 1, updated_by = ?, updated_at = ? "
                        + "WHERE id = ? AND deleted = 0",
                operator, Timestamp.valueOf(now), id);
    }

    private static ScenarioRow mapRow(ResultSet rs) throws SQLException {
        return new ScenarioRow(
                rs.getLong("id"),
                rs.getString("scenario_code"),
                rs.getString("scenario_name"),
                rs.getString("scenario_type"),
                rs.getString("shock_params_json"),
                rs.getString("status"),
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

    public record ScenarioRow(
            Long id,
            String scenarioCode,
            String scenarioName,
            String scenarioType,
            String shockParamsJson,
            String status,
            String createdBy,
            LocalDateTime createdAt,
            String updatedBy,
            LocalDateTime updatedAt,
            int deleted) {

        public ScenarioRow withId(long newId) {
            return new ScenarioRow(newId, scenarioCode, scenarioName, scenarioType, shockParamsJson,
                    status, createdBy, createdAt, updatedBy, updatedAt, deleted);
        }
    }
}
