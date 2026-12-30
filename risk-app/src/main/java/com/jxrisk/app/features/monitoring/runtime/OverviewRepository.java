package com.jxrisk.app.features.monitoring.runtime;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
    public static final String NARROW_OVERVIEW_TABLE = "ads_monitoring_overview_daily";

    private final JdbcTemplate ckJdbc;
    private final boolean narrowViewsEnabled;

    public OverviewRepository(@Qualifier("clickHouseJdbcTemplate") JdbcTemplate ckJdbc) {
        this(ckJdbc, true);
    }

    @Autowired
    public OverviewRepository(@Qualifier("clickHouseJdbcTemplate") JdbcTemplate ckJdbc,
                              @Value("${platform.clickhouse.narrow-views-enabled:true}")
                              boolean narrowViewsEnabled) {
        this.ckJdbc = ckJdbc;
        this.narrowViewsEnabled = narrowViewsEnabled;
    }

    public PointSummary fetchPointSummary(LocalDate bizDate) {
        LocalDate date = bizDate == null ? LocalDate.now() : bizDate;
        if (narrowViewsEnabled) {
            try {
                PointSummary narrow = fetchPointSummaryFromNarrow(date);
                if (narrow != null) {
                    return narrow;
                }
            } catch (DataAccessException ex) {
                // 窄表尚未部署或不可用，静默降级到宽表
            }
        }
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
        if (narrowViewsEnabled) {
            try {
                List<DailyPointCount> narrow = fetchPointTrendFromNarrow(start, end);
                if (!narrow.isEmpty()) {
                    return narrow;
                }
            } catch (DataAccessException ex) {
                // 降级到宽表
            }
        }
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

    public PointSummary fetchPointSummaryFromNarrow(LocalDate date) {
        Date start = Date.valueOf(date);
        Date end = Date.valueOf(date.plusDays(1));
        String statusSql = "SELECT SUP_STAT AS SUP_STAT, countMerge(POINT_CNT) AS CNT FROM "
                + NARROW_OVERVIEW_TABLE
                + " WHERE SUP_DATE >= ? AND SUP_DATE < ? GROUP BY SUP_STAT";
        List<Map<String, Object>> statusRows = ckJdbc.query(statusSql,
                (rs, rowNum) -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("stat", rs.getString("SUP_STAT"));
                    row.put("cnt", longValue(rs, "CNT"));
                    return row;
                }, start, end);
        long total = 0L;
        long normal = 0L;
        long warning = 0L;
        long approval = 0L;
        long violation = 0L;
        for (Map<String, Object> row : statusRows) {
            long cnt = ((Number) row.get("cnt")).longValue();
            total += cnt;
            String stat = row.get("stat") == null ? "" : String.valueOf(row.get("stat")).trim().toUpperCase();
            if ("NORMAL".equals(stat)) {
                normal += cnt;
            } else if ("WARNING".equals(stat) || "预警".equals(stat)) {
                warning += cnt;
            } else if ("APPROVE".equals(stat) || "APPROVAL".equals(stat)
                    || "APPROVED".equals(stat) || "审批".equals(stat)) {
                approval += cnt;
            } else if ("VIOLATION".equals(stat) || "FOUL".equals(stat) || "违规".equals(stat)) {
                violation += cnt;
            }
        }
        if (total == 0L) {
            return null;
        }
        String uniqSql = "SELECT uniqExactMerge(PORTFOLIO_UNIQ) AS PORTFOLIO_CNT, "
                + "uniqExactMerge(IND_UNIQ) AS INDICATOR_CNT FROM " + NARROW_OVERVIEW_TABLE
                + " WHERE SUP_DATE >= ? AND SUP_DATE < ?";
        List<long[]> uniqRows = ckJdbc.query(uniqSql,
                (rs, rowNum) -> new long[]{longValue(rs, "PORTFOLIO_CNT"), longValue(rs, "INDICATOR_CNT")},
                start, end);
        long portfolioCnt = uniqRows.isEmpty() ? 0L : uniqRows.get(0)[0];
        long indicatorCnt = uniqRows.isEmpty() ? 0L : uniqRows.get(0)[1];
        return new PointSummary(total, normal, warning, approval, violation, portfolioCnt, indicatorCnt);
    }

    public List<DailyPointCount> fetchPointTrendFromNarrow(LocalDate start, LocalDate end) {
        String sql = "SELECT SUP_DATE AS SUP_DAY, SUP_STAT AS SUP_STAT, countMerge(POINT_CNT) AS CNT FROM "
                + NARROW_OVERVIEW_TABLE
                + " WHERE SUP_DATE >= ? AND SUP_DATE <= ? GROUP BY SUP_DATE, SUP_STAT ORDER BY SUP_DAY";
        Map<LocalDate, long[]> byDay = new LinkedHashMap<>();
        ckJdbc.query(sql, rs -> {
            Date day = rs.getDate("SUP_DAY");
            if (day == null) {
                return;
            }
            long[] counts = byDay.computeIfAbsent(day.toLocalDate(), key -> new long[5]);
            long cnt = longValue(rs, "CNT");
            String stat = rs.getString("SUP_STAT");
            String normalized = stat == null ? "" : stat.trim().toUpperCase();
            counts[0] += cnt;
            if ("NORMAL".equals(normalized)) {
                counts[1] += cnt;
            } else if ("WARNING".equals(normalized) || "预警".equals(normalized)) {
                counts[2] += cnt;
            } else if ("APPROVE".equals(normalized) || "APPROVAL".equals(normalized)
                    || "APPROVED".equals(normalized) || "审批".equals(normalized)) {
                counts[3] += cnt;
            } else if ("VIOLATION".equals(normalized) || "FOUL".equals(normalized) || "违规".equals(normalized)) {
                counts[4] += cnt;
            }
        }, Date.valueOf(start), Date.valueOf(end));
        List<DailyPointCount> result = new ArrayList<>();
        for (Map.Entry<LocalDate, long[]> entry : byDay.entrySet()) {
            long[] c = entry.getValue();
            result.add(new DailyPointCount(entry.getKey(), c[0], c[1], c[2], c[3], c[4]));
        }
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
