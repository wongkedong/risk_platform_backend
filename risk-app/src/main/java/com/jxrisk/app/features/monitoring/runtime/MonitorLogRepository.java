package com.jxrisk.app.features.monitoring.runtime;

import com.jxrisk.app.platform.config.PlatformDataSource;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Strictly read-only MySQL repository for the batch-produced {@code li_isup_log} table.
 * It only exposes paginated SELECT queries; the table remains owned by the batch producer.
 */
@Repository
@ConditionalOnProperty(name = "features.monitoring.enabled", havingValue = "true", matchIfMissing = true)
public class MonitorLogRepository {

    private static final String TABLE = "li_isup_log";
    private static final String SELECT_COLUMNS =
            "LOG_ID, FUNCTION_ID, PORTFOLIO_ID, IND_ID, LOG_LVL, MESSAGE, LOG_TIME, "
                    + "CREATE_USER, CREATE_DEPT, CREATE_TIME";

    private final JdbcTemplate jdbc;

    public MonitorLogRepository(PlatformDataSource platformDataSource) {
        this.jdbc = platformDataSource.jdbcTemplate();
    }

    public long count(LogFilter filter) {
        LogFilter safe = filter == null ? LogFilter.empty() : filter;
        List<Object> args = new ArrayList<>();
        String where = buildWhere(safe, args);
        Long total = jdbc.queryForObject(
                "SELECT COUNT(*) FROM " + TABLE + where, Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public List<LogRow> findPage(LogFilter filter, int offset, int limit) {
        LogFilter safe = filter == null ? LogFilter.empty() : filter;
        List<Object> args = new ArrayList<>();
        String where = buildWhere(safe, args);
        StringBuilder sql = new StringBuilder("SELECT " + SELECT_COLUMNS + " FROM " + TABLE
                + where + " ORDER BY LOG_TIME DESC, LOG_ID DESC LIMIT ? OFFSET ?");
        args.add(limit);
        args.add(offset);
        return List.copyOf(jdbc.query(sql.toString(), (rs, rowNum) -> mapRow(rs), args.toArray()));
    }

    private static String buildWhere(LogFilter filter, List<Object> args) {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        LocalDate start = filter.startDate();
        LocalDate end = filter.endDate();
        if (filter.logDate() != null) {
            start = filter.logDate();
            end = filter.logDate();
        }
        if (start != null) {
            where.append(" AND LOG_TIME >= ?");
            args.add(Timestamp.valueOf(start.atStartOfDay()));
        }
        if (end != null) {
            where.append(" AND LOG_TIME < ?");
            args.add(Timestamp.valueOf(end.plusDays(1).atStartOfDay()));
        }
        if (notBlank(filter.logLvl())) {
            where.append(" AND LOG_LVL = ?");
            args.add(filter.logLvl().trim());
        }
        if (notBlank(filter.portfolioId())) {
            where.append(" AND PORTFOLIO_ID = ?");
            args.add(filter.portfolioId().trim());
        }
        if (notBlank(filter.indId())) {
            where.append(" AND IND_ID = ?");
            args.add(filter.indId().trim());
        }
        if (notBlank(filter.functionId())) {
            where.append(" AND FUNCTION_ID = ?");
            args.add(filter.functionId().trim());
        }
        if (notBlank(filter.keyword())) {
            where.append(" AND (LOG_ID LIKE ? OR MESSAGE LIKE ?)");
            String like = "%" + filter.keyword().trim() + "%";
            args.add(like);
            args.add(like);
        }
        return where.toString();
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    private static LogRow mapRow(ResultSet rs) throws SQLException {
        Timestamp logTime = rs.getTimestamp("LOG_TIME");
        Timestamp createTime = rs.getTimestamp("CREATE_TIME");
        return new LogRow(
                rs.getString("LOG_ID"),
                rs.getString("FUNCTION_ID"),
                rs.getString("PORTFOLIO_ID"),
                rs.getString("IND_ID"),
                rs.getString("LOG_LVL"),
                rs.getString("MESSAGE"),
                logTime == null ? null : logTime.toLocalDateTime(),
                rs.getString("CREATE_USER"),
                rs.getString("CREATE_DEPT"),
                createTime == null ? null : createTime.toLocalDateTime());
    }

    public record LogFilter(
            LocalDate logDate,
            LocalDate startDate,
            LocalDate endDate,
            String logLvl,
            String portfolioId,
            String indId,
            String functionId,
            String keyword) {

        public static LogFilter empty() {
            return new LogFilter(null, null, null, null, null, null, null, null);
        }
    }

    public record LogRow(
            String logId,
            String functionId,
            String portfolioId,
            String indId,
            String logLvl,
            String message,
            LocalDateTime logTime,
            String createUser,
            String createDept,
            LocalDateTime createTime) {
    }
}
