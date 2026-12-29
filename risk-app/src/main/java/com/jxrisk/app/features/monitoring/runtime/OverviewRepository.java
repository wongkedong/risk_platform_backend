package com.jxrisk.app.features.monitoring.runtime;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Read-only ClickHouse repository for the supervision overview. It only issues SELECT
 * queries against {@code li_isup_point_val} and {@code dwd_risk_appetite}; the latter
 * always carries a {@code VALID_DATE} range predicate to hit the monthly partition
 * {@code toYYYYMM(VALID_DATE)}.
 */
@Repository
@ConditionalOnProperty(name = "features.monitoring.enabled", havingValue = "true", matchIfMissing = true)
public class OverviewRepository {

    private static final String POINT_TABLE = "li_isup_point_val";
    private static final String APPETITE_TABLE = "dwd_risk_appetite";

    private final JdbcTemplate ckJdbc;

    public OverviewRepository(@Qualifier("clickHouseJdbcTemplate") JdbcTemplate ckJdbc) {
        this.ckJdbc = ckJdbc;
    }

    public PointSummary fetchPointSummary(LocalDate bizDate) {
        LocalDate date = bizDate == null ? LocalDate.now() : bizDate;
        Timestamp start = Timestamp.valueOf(date.atStartOfDay());
        Timestamp end = Timestamp.valueOf(date.plusDays(1).atStartOfDay());
        String sql = "SELECT COUNT(*) AS TOTAL_CNT, "
                + "SUM(CASE WHEN SUP_STAT = 'NORMAL' THEN 1 ELSE 0 END) AS NORMAL_CNT, "
                + "SUM(CASE WHEN SUP_STAT IN ('WARNING', '预警') THEN 1 ELSE 0 END) AS WARNING_CNT, "
                + "SUM(CASE WHEN SUP_STAT IN ('APPROVE', 'APPROVAL', 'APPROVED', '审批') THEN 1 ELSE 0 END) AS APPROVAL_CNT, "
                + "SUM(CASE WHEN SUP_STAT IN ('VIOLATION', 'FOUL', '违规') THEN 1 ELSE 0 END) AS VIOLATION_CNT, "
                + "COUNT(DISTINCT PORTFOLIO_ID) AS PORTFOLIO_CNT, "
                + "COUNT(DISTINCT IND_ID) AS INDICATOR_CNT "
                + "FROM " + POINT_TABLE + " WHERE _sign = 1 AND SUP_DATE >= ? AND SUP_DATE < ?";
        List<PointSummary> rows = ckJdbc.query(sql,
                (rs, rowNum) -> new PointSummary(
                        longValue(rs, "TOTAL_CNT"),
                        longValue(rs, "NORMAL_CNT"),
                        longValue(rs, "WARNING_CNT"),
                        longValue(rs, "APPROVAL_CNT"),
                        longValue(rs, "VIOLATION_CNT"),
                        longValue(rs, "PORTFOLIO_CNT"),
                        longValue(rs, "INDICATOR_CNT")),
                start, end);
        return rows.isEmpty() ? PointSummary.ZERO : rows.get(0);
    }

    public List<DailyPointCount> fetchPointTrend(LocalDate startDate, LocalDate endDate) {
        LocalDate start = startDate == null ? LocalDate.now() : startDate;
        LocalDate end = endDate == null ? start : endDate;
        Timestamp startTs = Timestamp.valueOf(start.atStartOfDay());
        Timestamp endTs = Timestamp.valueOf(end.plusDays(1).atStartOfDay());
        String sql = "SELECT CAST(SUP_DATE AS DATE) AS SUP_DAY, COUNT(*) AS TOTAL_CNT, "
                + "SUM(CASE WHEN SUP_STAT = 'NORMAL' THEN 1 ELSE 0 END) AS NORMAL_CNT, "
                + "SUM(CASE WHEN SUP_STAT IN ('WARNING', '预警') THEN 1 ELSE 0 END) AS WARNING_CNT, "
                + "SUM(CASE WHEN SUP_STAT IN ('APPROVE', 'APPROVAL', 'APPROVED', '审批') THEN 1 ELSE 0 END) AS APPROVAL_CNT, "
                + "SUM(CASE WHEN SUP_STAT IN ('VIOLATION', 'FOUL', '违规') THEN 1 ELSE 0 END) AS VIOLATION_CNT "
                + "FROM " + POINT_TABLE + " WHERE _sign = 1 AND SUP_DATE >= ? AND SUP_DATE < ? "
                + "GROUP BY CAST(SUP_DATE AS DATE) ORDER BY SUP_DAY";
        List<DailyPointCount> result = new ArrayList<>();
        ckJdbc.query(sql, rs -> {
            Date day = rs.getDate("SUP_DAY");
            result.add(new DailyPointCount(
                    day == null ? null : day.toLocalDate(),
                    longValue(rs, "TOTAL_CNT"),
                    longValue(rs, "NORMAL_CNT"),
                    longValue(rs, "WARNING_CNT"),
                    longValue(rs, "APPROVAL_CNT"),
                    longValue(rs, "VIOLATION_CNT")));
        }, startTs, endTs);
        return List.copyOf(result);
    }

    public AppetiteSummary fetchAppetiteSummary(LocalDate bizDate) {
        LocalDate date = bizDate == null ? LocalDate.now() : bizDate;
        Date day = Date.valueOf(date);
        String sql = "SELECT COUNT(*) AS TOTAL_CNT, "
                + "SUM(CASE WHEN IS_WARN IN ('是', 'Y', '1') THEN 1 ELSE 0 END) AS WARN_CNT, "
                + "SUM(CASE WHEN IS_VIOLATE IN ('是', 'Y', '1') THEN 1 ELSE 0 END) AS VIOLATE_CNT "
                + "FROM " + APPETITE_TABLE
                + " WHERE _sign = 1 AND VALID_DATE >= ? AND VALID_DATE <= ?";
        List<AppetiteSummary> rows = ckJdbc.query(sql,
                (rs, rowNum) -> new AppetiteSummary(
                        longValue(rs, "TOTAL_CNT"),
                        longValue(rs, "WARN_CNT"),
                        longValue(rs, "VIOLATE_CNT")),
                day, day);
        return rows.isEmpty() ? AppetiteSummary.ZERO : rows.get(0);
    }

    public List<DailyAppetiteCount> fetchAppetiteTrend(LocalDate startDate, LocalDate endDate) {
        LocalDate start = startDate == null ? LocalDate.now() : startDate;
        LocalDate end = endDate == null ? start : endDate;
        String sql = "SELECT VALID_DATE AS VALID_DAY, COUNT(*) AS TOTAL_CNT, "
                + "SUM(CASE WHEN IS_WARN IN ('是', 'Y', '1') THEN 1 ELSE 0 END) AS WARN_CNT, "
                + "SUM(CASE WHEN IS_VIOLATE IN ('是', 'Y', '1') THEN 1 ELSE 0 END) AS VIOLATE_CNT "
                + "FROM " + APPETITE_TABLE
                + " WHERE _sign = 1 AND VALID_DATE >= ? AND VALID_DATE <= ? "
                + "GROUP BY VALID_DATE ORDER BY VALID_DATE";
        List<DailyAppetiteCount> result = new ArrayList<>();
        ckJdbc.query(sql, rs -> {
            Date day = rs.getDate("VALID_DAY");
            result.add(new DailyAppetiteCount(
                    day == null ? null : day.toLocalDate(),
                    longValue(rs, "TOTAL_CNT"),
                    longValue(rs, "WARN_CNT"),
                    longValue(rs, "VIOLATE_CNT")));
        }, Date.valueOf(start), Date.valueOf(end));
        return List.copyOf(result);
    }

    private static long longValue(ResultSet rs, String column) throws SQLException {
        Object value = rs.getObject(column);
        if (value == null) {
            return 0L;
        }
        if (value instanceof BigDecimal decimal) {
            return decimal.longValue();
        }
        return ((Number) value).longValue();
    }

    public record PointSummary(
            long total,
            long normal,
            long warning,
            long approval,
            long violation,
            long portfolioCount,
            long indicatorCount) {
        public static final PointSummary ZERO = new PointSummary(0L, 0L, 0L, 0L, 0L, 0L, 0L);
    }

    public record AppetiteSummary(long total, long warn, long violate) {
        public static final AppetiteSummary ZERO = new AppetiteSummary(0L, 0L, 0L);
    }

    public record DailyPointCount(
            LocalDate day,
            long total,
            long normal,
            long warning,
            long approval,
            long violation) {
    }

    public record DailyAppetiteCount(LocalDate day, long total, long warn, long violate) {
    }
}
