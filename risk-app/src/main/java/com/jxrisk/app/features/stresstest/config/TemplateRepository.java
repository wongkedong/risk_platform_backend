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
 * MySQL repository for {@code st_template}. All columns are mapped explicitly and deletion
 * is logical ({@code deleted = 1}).
 */
@Repository
@ConditionalOnProperty(name = "features.stresstest.enabled", havingValue = "true", matchIfMissing = true)
public class TemplateRepository {

    public static final String TABLE = "st_template";

    private static final String SELECT_COLUMNS =
            "id, template_code, template_name, scenario_ids_json, output_indicators_json, "
                    + "port_ids_json, is_default, created_by, created_at, updated_by, updated_at, deleted";

    private final JdbcTemplate jdbc;

    public TemplateRepository(PlatformDataSource platformDataSource) {
        this.jdbc = platformDataSource.jdbcTemplate();
    }

    public List<TemplateRow> findAll() {
        return List.copyOf(jdbc.query(
                "SELECT " + SELECT_COLUMNS + " FROM " + TABLE
                        + " WHERE deleted = 0 ORDER BY id",
                (rs, rowNum) -> mapRow(rs)));
    }

    public TemplateRow findById(long id) {
        List<TemplateRow> rows = jdbc.query(
                "SELECT " + SELECT_COLUMNS + " FROM " + TABLE
                        + " WHERE id = ? AND deleted = 0",
                (rs, rowNum) -> mapRow(rs), id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public TemplateRow findByCode(String templateCode) {
        List<TemplateRow> rows = jdbc.query(
                "SELECT " + SELECT_COLUMNS + " FROM " + TABLE
                        + " WHERE template_code = ? AND deleted = 0",
                (rs, rowNum) -> mapRow(rs), templateCode);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public List<TemplateRow> findActiveByPortReference() {
        return List.copyOf(jdbc.query(
                "SELECT " + SELECT_COLUMNS + " FROM " + TABLE
                        + " WHERE deleted = 0 ORDER BY id",
                (rs, rowNum) -> mapRow(rs)));
    }

    public long insert(TemplateRow row) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO " + TABLE + " (template_code, template_name, scenario_ids_json, "
                            + "output_indicators_json, port_ids_json, is_default, created_by, "
                            + "created_at, updated_by, updated_at, deleted) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    new String[]{"id"});
            ps.setString(1, row.templateCode());
            ps.setString(2, row.templateName());
            ps.setString(3, row.scenarioIdsJson());
            ps.setString(4, row.outputIndicatorsJson());
            ps.setString(5, row.portIdsJson());
            ps.setInt(6, row.isDefault());
            ps.setString(7, row.createdBy());
            ps.setTimestamp(8, Timestamp.valueOf(row.createdAt()));
            ps.setString(9, row.updatedBy());
            ps.setTimestamp(10, Timestamp.valueOf(row.updatedAt()));
            ps.setInt(11, row.deleted());
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("Failed to obtain generated id for st_template");
        }
        return key.longValue();
    }

    public int update(TemplateRow row) {
        return jdbc.update(
                "UPDATE " + TABLE + " SET template_code = ?, template_name = ?, scenario_ids_json = ?, "
                        + "output_indicators_json = ?, port_ids_json = ?, is_default = ?, "
                        + "updated_by = ?, updated_at = ? WHERE id = ? AND deleted = 0",
                row.templateCode(), row.templateName(), row.scenarioIdsJson(),
                row.outputIndicatorsJson(), row.portIdsJson(), row.isDefault(),
                row.updatedBy(), Timestamp.valueOf(row.updatedAt()), row.id());
    }

    public int clearDefaultExcept(Long keepId, String operator, LocalDateTime now) {
        return jdbc.update(
                "UPDATE " + TABLE + " SET is_default = 0, updated_by = ?, updated_at = ? "
                        + "WHERE deleted = 0 AND is_default = 1 AND id <> ?",
                operator, Timestamp.valueOf(now), keepId == null ? -1L : keepId);
    }

    public int softDelete(long id, String operator, LocalDateTime now) {
        return jdbc.update(
                "UPDATE " + TABLE + " SET deleted = 1, updated_by = ?, updated_at = ? "
                        + "WHERE id = ? AND deleted = 0",
                operator, Timestamp.valueOf(now), id);
    }

    private static TemplateRow mapRow(ResultSet rs) throws SQLException {
        return new TemplateRow(
                rs.getLong("id"),
                rs.getString("template_code"),
                rs.getString("template_name"),
                rs.getString("scenario_ids_json"),
                rs.getString("output_indicators_json"),
                rs.getString("port_ids_json"),
                rs.getInt("is_default"),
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

    public record TemplateRow(
            Long id,
            String templateCode,
            String templateName,
            String scenarioIdsJson,
            String outputIndicatorsJson,
            String portIdsJson,
            int isDefault,
            String createdBy,
            LocalDateTime createdAt,
            String updatedBy,
            LocalDateTime updatedAt,
            int deleted) {

        public TemplateRow withId(long newId) {
            return new TemplateRow(newId, templateCode, templateName, scenarioIdsJson,
                    outputIndicatorsJson, portIdsJson, isDefault, createdBy, createdAt,
                    updatedBy, updatedAt, deleted);
        }
    }
}
