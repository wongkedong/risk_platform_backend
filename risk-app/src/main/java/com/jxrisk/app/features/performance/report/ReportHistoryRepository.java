package com.jxrisk.app.features.performance.report;

import com.jxrisk.app.platform.config.PlatformDataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * MySQL repository for {@code ptl_report_his_info} (10 columns, composite primary key
 * {@code REPORT_ID + PANEL_ID}) and the explicitly bound read-only ClickHouse query for
 * {@code ptl_report_his_compliance_info}.
 */
@Repository
@ConditionalOnProperty(name = "features.performance.enabled", havingValue = "true", matchIfMissing = true)
public class ReportHistoryRepository {

    public static final String TABLE = "ptl_report_his_info";
    public static final String TABLE_COMPLIANCE = "ptl_report_his_compliance_info";

    private static final String SELECT_COLUMNS =
            "REPORT_ID, PANEL_ID, REPORT_NAME, CONTENT, CREATE_USER, CREATE_TIME, UPDATE_USER, "
                    + "UPDATE_TIME, CREATE_DEPT, REMARK";

    private static final List<String> COMPLIANCE_COLUMNS = List.of(
            "ID", "REPORT_NAME", "REPORT_TYPE", "REPORT_CONTENT", "CREATE_USER", "CREATE_TIME");
    private static final String SELECT_COMPLIANCE = String.join(", ", COMPLIANCE_COLUMNS);

    private final JdbcTemplate jdbc;
    private final JdbcTemplate ckJdbc;

    public ReportHistoryRepository(PlatformDataSource platformDataSource,
                                   @Qualifier("clickHouseJdbcTemplate") JdbcTemplate ckJdbc) {
        this.jdbc = platformDataSource.jdbcTemplate();
        this.ckJdbc = ckJdbc;
    }

    public List<HistoryRow> findAll(String panelId, String reportId) {
        StringBuilder sql = new StringBuilder("SELECT " + SELECT_COLUMNS + " FROM " + TABLE + " WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (panelId != null && !panelId.isBlank()) {
            sql.append(" AND PANEL_ID = ?");
            args.add(panelId.trim());
        }
        if (reportId != null && !reportId.isBlank()) {
            sql.append(" AND REPORT_ID = ?");
            args.add(reportId.trim());
        }
        sql.append(" ORDER BY CREATE_TIME DESC, REPORT_ID, PANEL_ID");
        return List.copyOf(jdbc.query(sql.toString(), (rs, rowNum) -> mapRow(rs), args.toArray()));
    }

    public HistoryRow findByKey(String reportId, String panelId) {
        List<HistoryRow> rows = jdbc.query(
                "SELECT " + SELECT_COLUMNS + " FROM " + TABLE + " WHERE REPORT_ID = ? AND PANEL_ID = ?",
                (rs, rowNum) -> mapRow(rs), reportId, panelId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public int insert(HistoryRow row) {
        return jdbc.update(
                "INSERT INTO " + TABLE + " (REPORT_ID, PANEL_ID, REPORT_NAME, CONTENT, CREATE_USER, "
                        + "CREATE_TIME, UPDATE_USER, UPDATE_TIME, CREATE_DEPT, REMARK) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                row.reportId(),
                row.panelId(),
                row.reportName(),
                row.content(),
                row.createUser(),
                timestamp(row.createTime()),
                row.updateUser(),
                timestamp(row.updateTime()),
                row.createDept(),
                row.remark());
    }

    public int update(HistoryRow row) {
        return jdbc.update(
                "UPDATE " + TABLE + " SET REPORT_NAME = ?, CONTENT = ?, UPDATE_USER = ?, UPDATE_TIME = ?, "
                        + "CREATE_DEPT = ?, REMARK = ? WHERE REPORT_ID = ? AND PANEL_ID = ?",
                row.reportName(),
                row.content(),
                row.updateUser(),
                timestamp(row.updateTime()),
                row.createDept(),
                row.remark(),
                row.reportId(),
                row.panelId());
    }

    public int delete(String reportId, String panelId) {
        return jdbc.update("DELETE FROM " + TABLE + " WHERE REPORT_ID = ? AND PANEL_ID = ?",
                reportId, panelId);
    }

    /**
     * Read-only ClickHouse query against {@code ptl_report_his_compliance_info}; the
     * {@code clickHouseJdbcTemplate} bean is bound explicitly at construction time.
     */
    public List<Map<String, Object>> findCompliance(String reportId) {
        String sql = "SELECT " + SELECT_COMPLIANCE + " FROM " + TABLE_COMPLIANCE + " WHERE ID = ?";
        try {
            List<Map<String, Object>> result = new ArrayList<>();
            ckJdbc.query(sql, rs -> {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", rs.getString("ID"));
                row.put("reportName", rs.getString("REPORT_NAME"));
                row.put("reportType", rs.getString("REPORT_TYPE"));
                row.put("reportContent", rs.getString("REPORT_CONTENT"));
                row.put("createUser", rs.getString("CREATE_USER"));
                Timestamp createTime = rs.getTimestamp("CREATE_TIME");
                row.put("createTime", createTime == null ? null : createTime.toLocalDateTime().toString());
                result.add(row);
            }, reportId);
            return List.copyOf(result);
        } catch (DataAccessException ex) {
            return List.of();
        }
    }

    private static HistoryRow mapRow(ResultSet rs) throws SQLException {
        return new HistoryRow(
                rs.getString("REPORT_ID"),
                rs.getString("PANEL_ID"),
                rs.getString("REPORT_NAME"),
                rs.getString("CONTENT"),
                rs.getString("CREATE_USER"),
                dateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"),
                dateTime(rs, "UPDATE_TIME"),
                rs.getString("CREATE_DEPT"),
                rs.getString("REMARK"));
    }

    private static Timestamp timestamp(LocalDateTime value) {
        return value == null ? null : Timestamp.valueOf(value);
    }

    private static LocalDateTime dateTime(ResultSet rs, String column) throws SQLException {
        Timestamp ts = rs.getTimestamp(column);
        return ts == null ? null : ts.toLocalDateTime();
    }

    public record HistoryRow(
            String reportId,
            String panelId,
            String reportName,
            String content,
            String createUser,
            LocalDateTime createTime,
            String updateUser,
            LocalDateTime updateTime,
            String createDept,
            String remark) {
    }
}
