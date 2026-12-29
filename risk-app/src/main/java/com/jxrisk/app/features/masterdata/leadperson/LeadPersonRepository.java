package com.jxrisk.app.features.masterdata.leadperson;

import com.jxdatamid.plugin.dialect.clickhouse.ClickHouseCollapseWriter;
import com.jxdatamid.spi.dialect.DataSourceDialectSpi;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.beans.factory.annotation.Qualifier;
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
import java.util.UUID;

/**
 * ClickHouse repository for {@code lead_person_deploy}.
 */
@Repository
public class LeadPersonRepository {

    public static final String TABLE = "lead_person_deploy";

    private static final List<String> COLUMNS = List.of(
            "ID", "USERID", "GROUP_LEADER", "INT_INDU_TYPE", "INT_FIRST_INDU", "PROVINCE",
            "INPUT_TYPE", "CREATE_USER", "CREATE_TIME", "UPDATE_USER", "UPDATE_TIME");
    private static final String SELECT_COLUMNS = String.join(", ", COLUMNS);

    private final JdbcTemplate ckJdbc;
    private final ClickHouseCollapseWriter collapseWriter;

    public LeadPersonRepository(@Qualifier("clickHouseJdbcTemplate") JdbcTemplate ckJdbc,
                                @Qualifier("clickHouseCollapseWriter") ClickHouseCollapseWriter collapseWriter) {
        this.ckJdbc = ckJdbc;
        this.collapseWriter = collapseWriter;
    }

    public List<LeadPersonRow> list(String keyword) {
        StringBuilder sql = new StringBuilder("SELECT " + SELECT_COLUMNS + " FROM " + TABLE
                + " WHERE _sign = 1");
        List<Object> args = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            String pattern = "%" + keyword.trim() + "%";
            sql.append(" AND (USERID LIKE ? OR GROUP_LEADER LIKE ? OR PROVINCE LIKE ?)");
            args.add(pattern);
            args.add(pattern);
            args.add(pattern);
        }
        sql.append(" ORDER BY ID");
        return List.copyOf(ckJdbc.query(sql.toString(), (rs, rowNum) -> mapRow(rs), args.toArray()));
    }

    public LeadPersonRow findById(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        List<LeadPersonRow> rows = ckJdbc.query(
                "SELECT " + SELECT_COLUMNS + " FROM " + TABLE
                        + " WHERE _sign = 1 AND ID = ? ORDER BY UPDATE_TIME DESC LIMIT 1",
                (rs, rowNum) -> mapRow(rs), id.trim());
        return rows.isEmpty() ? null : rows.get(0);
    }

    public LeadPersonRow save(LeadPersonRow row, String operator) {
        if (row == null || row.userId() == null || row.userId().isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "牵头人用户编号不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        String id = row.id() == null || row.id().isBlank()
                ? "LP" + UUID.randomUUID().toString().replace("-", "").substring(0, 30)
                : row.id().trim();
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("ID", id);
        values.put("USERID", row.userId().trim());
        values.put("GROUP_LEADER", row.groupLeader());
        values.put("INT_INDU_TYPE", row.intInduType());
        values.put("INT_FIRST_INDU", row.intFirstIndu());
        values.put("PROVINCE", row.province());
        values.put("INPUT_TYPE", row.inputType());
        values.put("CREATE_USER", row.createUser() == null || row.createUser().isBlank()
                ? defaultString(operator) : row.createUser());
        values.put("CREATE_TIME", row.createTime() == null ? Timestamp.valueOf(now)
                : Timestamp.valueOf(row.createTime()));
        values.put("UPDATE_USER", defaultString(operator));
        values.put("UPDATE_TIME", Timestamp.valueOf(now));
        DataSourceDialectSpi.BatchWritePlan plan = new DataSourceDialectSpi.BatchWritePlan(
                TABLE, List.of("ID"), COLUMNS, List.of(values),
                DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPSERT, 1, true);
        DataSourceDialectSpi.BatchWriteResult result = collapseWriter.write(plan);
        if (result == null || !result.committed()) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR,
                    "牵头人写入失败: " + (result == null ? "无返回" : result.errorMessage()));
        }
        return new LeadPersonRow(id, row.userId().trim(), row.groupLeader(), row.intInduType(),
                row.intFirstIndu(), row.province(), row.inputType(),
                values.get("CREATE_USER").toString(),
                row.createTime() == null ? now : row.createTime(), operator, now);
    }

    private static LeadPersonRow mapRow(ResultSet rs) throws SQLException {
        return new LeadPersonRow(
                rs.getString("ID"),
                rs.getString("USERID"),
                rs.getString("GROUP_LEADER"),
                rs.getString("INT_INDU_TYPE"),
                rs.getString("INT_FIRST_INDU"),
                rs.getString("PROVINCE"),
                rs.getString("INPUT_TYPE"),
                rs.getString("CREATE_USER"),
                toLocalDateTime(rs.getTimestamp("CREATE_TIME")),
                rs.getString("UPDATE_USER"),
                toLocalDateTime(rs.getTimestamp("UPDATE_TIME")));
    }

    private static LocalDateTime toLocalDateTime(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toLocalDateTime();
    }

    private static String defaultString(String value) {
        return value == null ? "" : value;
    }

    public record LeadPersonRow(String id,
                                String userId,
                                String groupLeader,
                                String intInduType,
                                String intFirstIndu,
                                String province,
                                String inputType,
                                String createUser,
                                LocalDateTime createTime,
                                String updateUser,
                                LocalDateTime updateTime) {
    }
}
