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
import java.util.List;

/**
 * MySQL repository for {@code st_factor_calc_preset}. All columns are mapped explicitly and
 * deletion is logical ({@code deleted = 1}).
 */
@Repository
@ConditionalOnProperty(name = "features.stresstest.enabled", havingValue = "true", matchIfMissing = true)
public class FactorPresetRepository {

    public static final String TABLE = "st_factor_calc_preset";

    private static final String SELECT_COLUMNS =
            "id, preset_code, preset_name, params_json, created_by, created_at, updated_by, "
                    + "updated_at, deleted";

    private final JdbcTemplate jdbc;

    public FactorPresetRepository(PlatformDataSource platformDataSource) {
        this.jdbc = platformDataSource.jdbcTemplate();
    }

    public List<FactorPresetRow> findAll() {
        return List.copyOf(jdbc.query(
                "SELECT " + SELECT_COLUMNS + " FROM " + TABLE
                        + " WHERE deleted = 0 ORDER BY id",
                (rs, rowNum) -> mapRow(rs)));
    }

    public FactorPresetRow findById(long id) {
        List<FactorPresetRow> rows = jdbc.query(
                "SELECT " + SELECT_COLUMNS + " FROM " + TABLE
                        + " WHERE id = ? AND deleted = 0",
                (rs, rowNum) -> mapRow(rs), id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public FactorPresetRow findByCode(String presetCode) {
        List<FactorPresetRow> rows = jdbc.query(
                "SELECT " + SELECT_COLUMNS + " FROM " + TABLE
                        + " WHERE preset_code = ? AND deleted = 0",
                (rs, rowNum) -> mapRow(rs), presetCode);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public long insert(FactorPresetRow row) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO " + TABLE + " (preset_code, preset_name, params_json, "
                            + "created_by, created_at, updated_by, updated_at, deleted) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                    new String[]{"id"});
            ps.setString(1, row.presetCode());
            ps.setString(2, row.presetName());
            ps.setString(3, row.paramsJson());
            ps.setString(4, row.createdBy());
            ps.setTimestamp(5, Timestamp.valueOf(row.createdAt()));
            ps.setString(6, row.updatedBy());
            ps.setTimestamp(7, Timestamp.valueOf(row.updatedAt()));
            ps.setInt(8, row.deleted());
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("Failed to obtain generated id for st_factor_calc_preset");
        }
        return key.longValue();
    }

    public int softDelete(long id, String operator, LocalDateTime now) {
        return jdbc.update(
                "UPDATE " + TABLE + " SET deleted = 1, updated_by = ?, updated_at = ? "
                        + "WHERE id = ? AND deleted = 0",
                operator, Timestamp.valueOf(now), id);
    }

    private static FactorPresetRow mapRow(ResultSet rs) throws SQLException {
        return new FactorPresetRow(
                rs.getLong("id"),
                rs.getString("preset_code"),
                rs.getString("preset_name"),
                rs.getString("params_json"),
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

    public record FactorPresetRow(
            Long id,
            String presetCode,
            String presetName,
            String paramsJson,
            String createdBy,
            LocalDateTime createdAt,
            String updatedBy,
            LocalDateTime updatedAt,
            int deleted) {

        public FactorPresetRow withId(long newId) {
            return new FactorPresetRow(newId, presetCode, presetName, paramsJson, createdBy,
                    createdAt, updatedBy, updatedAt, deleted);
        }
    }
}
