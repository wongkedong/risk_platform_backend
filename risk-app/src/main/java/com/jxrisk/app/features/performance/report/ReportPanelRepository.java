package com.jxrisk.app.features.performance.report;

import com.jxrisk.app.platform.config.PlatformDataSource;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * MySQL repository for {@code ptl_panel_info} (16 columns) with explicit column
 * projection and bound parameters.
 */
@Repository
@ConditionalOnProperty(name = "features.performance.enabled", havingValue = "true", matchIfMissing = true)
public class ReportPanelRepository {

    public static final String TABLE = "ptl_panel_info";

    private static final String SELECT_COLUMNS =
            "PANEL_ID, PANEL_NAME, PARENT_PANEL_ID, DIS_ORDER, CONTENT, PANEL_TYPE, PANEL_CLASSIFY, "
                    + "CREATE_USER, CREATE_DEPT, CREATE_TIME, UPDATE_USER, UPDATE_TIME, PORT_TYPE, "
                    + "CONTENT_TYPE, IS_DEFAULT, RELATE_ID";

    private final JdbcTemplate jdbc;

    public ReportPanelRepository(PlatformDataSource platformDataSource) {
        this.jdbc = platformDataSource.jdbcTemplate();
    }

    public List<PanelRow> findAll(String panelType, String classify, String relateId, String keyword) {
        StringBuilder sql = new StringBuilder("SELECT " + SELECT_COLUMNS + " FROM " + TABLE + " WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (notBlank(panelType)) {
            sql.append(" AND PANEL_TYPE = ?");
            args.add(panelType.trim());
        }
        if (notBlank(classify)) {
            sql.append(" AND PANEL_CLASSIFY = ?");
            args.add(classify.trim());
        }
        if (notBlank(relateId)) {
            sql.append(" AND RELATE_ID = ?");
            args.add(relateId.trim());
        }
        if (notBlank(keyword)) {
            sql.append(" AND (PANEL_NAME LIKE ? OR PANEL_ID LIKE ?)");
            String like = "%" + keyword.trim() + "%";
            args.add(like);
            args.add(like);
        }
        sql.append(" ORDER BY DIS_ORDER, CREATE_TIME, PANEL_ID");
        return List.copyOf(jdbc.query(sql.toString(), (rs, rowNum) -> mapRow(rs), args.toArray()));
    }

    public PanelRow findById(String panelId) {
        List<PanelRow> rows = jdbc.query(
                "SELECT " + SELECT_COLUMNS + " FROM " + TABLE + " WHERE PANEL_ID = ?",
                (rs, rowNum) -> mapRow(rs), panelId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public int insert(PanelRow row) {
        return jdbc.update(
                "INSERT INTO " + TABLE + " (PANEL_ID, PANEL_NAME, PARENT_PANEL_ID, DIS_ORDER, CONTENT, "
                        + "PANEL_TYPE, PANEL_CLASSIFY, CREATE_USER, CREATE_DEPT, CREATE_TIME, UPDATE_USER, "
                        + "UPDATE_TIME, PORT_TYPE, CONTENT_TYPE, IS_DEFAULT, RELATE_ID) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                row.panelId(),
                row.panelName(),
                row.parentPanelId(),
                row.disOrder(),
                row.content(),
                row.panelType(),
                row.panelClassify(),
                row.createUser(),
                row.createDept(),
                timestamp(row.createTime()),
                row.updateUser(),
                timestamp(row.updateTime()),
                row.portType(),
                row.contentType(),
                row.isDefault(),
                row.relateId());
    }

    public int update(PanelRow row) {
        return jdbc.update(
                "UPDATE " + TABLE + " SET PANEL_NAME = ?, PARENT_PANEL_ID = ?, DIS_ORDER = ?, "
                        + "CONTENT = ?, PANEL_TYPE = ?, PANEL_CLASSIFY = ?, UPDATE_USER = ?, UPDATE_TIME = ?, "
                        + "PORT_TYPE = ?, CONTENT_TYPE = ?, IS_DEFAULT = ?, RELATE_ID = ? WHERE PANEL_ID = ?",
                row.panelName(),
                row.parentPanelId(),
                row.disOrder(),
                row.content(),
                row.panelType(),
                row.panelClassify(),
                row.updateUser(),
                timestamp(row.updateTime()),
                row.portType(),
                row.contentType(),
                row.isDefault(),
                row.relateId(),
                row.panelId());
    }

    public int delete(String panelId) {
        return jdbc.update("DELETE FROM " + TABLE + " WHERE PANEL_ID = ?", panelId);
    }

    private static PanelRow mapRow(ResultSet rs) throws SQLException {
        long disOrderValue = rs.getLong("DIS_ORDER");
        Long disOrder = rs.wasNull() ? null : disOrderValue;
        int isDefaultValue = rs.getInt("IS_DEFAULT");
        Integer isDefault = rs.wasNull() ? null : isDefaultValue;
        return new PanelRow(
                rs.getString("PANEL_ID"),
                rs.getString("PANEL_NAME"),
                rs.getString("PARENT_PANEL_ID"),
                disOrder,
                rs.getString("CONTENT"),
                rs.getString("PANEL_TYPE"),
                rs.getString("PANEL_CLASSIFY"),
                rs.getString("CREATE_USER"),
                rs.getString("CREATE_DEPT"),
                dateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"),
                dateTime(rs, "UPDATE_TIME"),
                rs.getString("PORT_TYPE"),
                rs.getString("CONTENT_TYPE"),
                isDefault,
                rs.getString("RELATE_ID"));
    }

    private static Timestamp timestamp(LocalDateTime value) {
        return value == null ? null : Timestamp.valueOf(value);
    }

    private static LocalDateTime dateTime(ResultSet rs, String column) throws SQLException {
        Timestamp ts = rs.getTimestamp(column);
        return ts == null ? null : ts.toLocalDateTime();
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    public record PanelRow(
            String panelId,
            String panelName,
            String parentPanelId,
            Long disOrder,
            String content,
            String panelType,
            String panelClassify,
            String createUser,
            String createDept,
            LocalDateTime createTime,
            String updateUser,
            LocalDateTime updateTime,
            String portType,
            String contentType,
            Integer isDefault,
            String relateId) {
    }
}
