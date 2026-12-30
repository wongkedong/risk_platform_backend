package com.jxrisk.app.features.performance.winrate;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Read-only ClickHouse repository for the wide daily performance/risk/finance tables:
 * {@code tag_ptl_perform_daily} (558 columns, including legacy typo {@code SHARP_RTIO_THIS}),
 * {@code tag_ptl_risk_daily} (483 columns, including 9 {@code WIN_RATE_*} columns and both
 * {@code SEMIVAR_*} / {@code SEMI_VAR_*} families) and
 * {@code tag_ptl_fin_daily} (147 columns). Every SQL statement uses explicit column
 * projection of 7-26 columns; no wildcard projection is used.
 */
@Repository
@ConditionalOnProperty(name = "features.performance.enabled", havingValue = "true", matchIfMissing = true)
public class WinRateRepository {

    public static final String TABLE_PERFORM = "tag_ptl_perform_daily";
    public static final String TABLE_RISK = "tag_ptl_risk_daily";
    public static final String TABLE_FIN = "tag_ptl_fin_daily";
    public static final String NARROW_RANK_TABLE = "ads_performance_rank_narrow";

    private static final List<String> NARROW_PERFORM_METRICS = List.of(
            "PORT_RETURN_1D", "PORT_RETURN_1Y", "SHARPE_1M", "SHARPE_1Y",
            "SHARP_RTIO_THIS", "NET_CHANGE", "NET_CHANGE_PERCENT", "TOTAL_RETURN");

    private static final List<String> NARROW_RISK_METRICS = List.of(
            "WIN_RATE_1M", "WIN_RATE_12M", "WIN_RATE_1Y", "WIN_RATE_TIC",
            "MAX_DRAWDOWN_1M", "MAX_DRAWDOWN_1Y", "MAX_DRAWDOWN_TIC",
            "MAXDD_AMT_1M", "STD_1M", "SEMIVAR_1M");

    public static final List<String> PERFORM_SUMMARY_COLUMNS = List.of(
            "PORT_ID", "VALID_DATE", "PORT_RETURN_1D", "PORT_RETURN_1M", "PORT_RETURN_3M",
            "PORT_RETURN_1Y", "SHARPE_1M", "SHARPE_3M", "SHARPE_6M", "SHARPE_12M", "SHARPE_1Y",
            "SHARP_RTIO_THIS", "NET_CHANGE", "NET_CHANGE_PERCENT", "TOTAL_RETURN");

    public static final List<String> RISK_SUMMARY_COLUMNS = List.of(
            "PORT_ID", "VALID_DATE", "STD_1M", "STD_3M", "STD_6M", "STD_1Y",
            "SEMIVAR_1M", "SEMIVAR_3M", "SEMIVAR_6M",
            "SEMI_VAR_1M", "SEMI_VAR_3M", "SEMI_VAR_6M",
            "WIN_RATE_1M", "WIN_RATE_3M", "WIN_RATE_6M", "WIN_RATE_12M", "WIN_RATE_1Y",
            "WIN_RATE_2Y", "WIN_RATE_Y", "WIN_RATE_B", "WIN_RATE_TIC",
            "MAX_DRAWDOWN_1M", "MAX_DRAWDOWN_3M", "MAX_DRAWDOWN_1Y", "MAX_DRAWDOWN_B",
            "MAXDD_AMT_1M");

    public static final List<String> FIN_SUMMARY_COLUMNS = List.of(
            "PORT_ID", "VALID_DATE", "NAV", "LJ_NAV", "FQ_NAV", "NET_ASSET", "TOTAL_ASSET",
            "SHARES", "JZRZZL", "JZNZZL", "PORT_NI_RATE", "PORT_NV_RATE", "SUB_SHARES",
            "RED_SHARES", "NET_RED_SHARES");

    public static final List<String> TIMESERIES_PERFORM_COLUMNS = List.of(
            "PORT_ID", "VALID_DATE", "PORT_RETURN_1D", "NET_CHANGE", "NET_CHANGE_PERCENT", "SHARPE_1M");

    public static final List<String> TIMESERIES_RISK_COLUMNS = List.of(
            "PORT_ID", "VALID_DATE", "MAX_DRAWDOWN_1M", "STD_1M", "WIN_RATE_1M",
            "SEMIVAR_1M", "SEMI_VAR_1M");

    public static final List<String> TIMESERIES_FIN_COLUMNS = List.of(
            "PORT_ID", "VALID_DATE", "NAV", "FQ_NAV", "LJ_NAV", "NET_ASSET", "TOTAL_ASSET", "JZRZZL");

    public static final List<String> METRICS_RISK_COLUMNS = List.of(
            "PORT_ID", "VALID_DATE",
            "WIN_RATE_1M", "WIN_RATE_3M", "WIN_RATE_6M", "WIN_RATE_12M", "WIN_RATE_1Y",
            "WIN_RATE_2Y", "WIN_RATE_Y", "WIN_RATE_B", "WIN_RATE_TIC",
            "SEMIVAR_1M", "SEMI_VAR_1M", "STD_1M", "MAX_DRAWDOWN_1M", "MAX_DRAWDOWN_1Y");

    public static final List<String> METRICS_PERFORM_COLUMNS = List.of(
            "PORT_ID", "VALID_DATE", "PORT_RETURN_1D", "PORT_RETURN_1M", "PORT_RETURN_3M",
            "PORT_RETURN_1Y", "SHARPE_1M", "SHARPE_3M", "SHARPE_6M", "SHARPE_1Y",
            "SHARP_RTIO_THIS", "NET_CHANGE", "NET_CHANGE_PERCENT");

    private static final String SELECT_PERFORM_SUMMARY = String.join(", ", PERFORM_SUMMARY_COLUMNS);
    private static final String SELECT_RISK_SUMMARY = String.join(", ", RISK_SUMMARY_COLUMNS);
    private static final String SELECT_FIN_SUMMARY = String.join(", ", FIN_SUMMARY_COLUMNS);
    private static final String SELECT_TS_PERFORM = String.join(", ", TIMESERIES_PERFORM_COLUMNS);
    private static final String SELECT_TS_RISK = String.join(", ", TIMESERIES_RISK_COLUMNS);
    private static final String SELECT_TS_FIN = String.join(", ", TIMESERIES_FIN_COLUMNS);
    private static final String SELECT_METRICS_RISK = String.join(", ", METRICS_RISK_COLUMNS);

    private final JdbcTemplate ckJdbc;
    private final boolean narrowViewsEnabled;

    public WinRateRepository(@Qualifier("clickHouseJdbcTemplate") JdbcTemplate ckJdbc) {
        this(ckJdbc, true);
    }

    @Autowired
    public WinRateRepository(@Qualifier("clickHouseJdbcTemplate") JdbcTemplate ckJdbc,
                             @Value("${platform.clickhouse.narrow-views-enabled:true}")
                             boolean narrowViewsEnabled) {
        this.ckJdbc = ckJdbc;
        this.narrowViewsEnabled = narrowViewsEnabled;
    }

    public List<Map<String, Object>> findPerformSummary(List<String> portIds, LocalDate bizDate) {
        if (narrowViewsEnabled) {
            List<Map<String, Object>> narrow = findNarrowSummary(
                    portIds, bizDate, NARROW_PERFORM_METRICS);
            if (!narrow.isEmpty()) {
                return narrow;
            }
        }
        List<Object> args = new ArrayList<>();
        String where = buildDateWhere(portIds, bizDate, args);
        String sql = "SELECT " + SELECT_PERFORM_SUMMARY + " FROM " + TABLE_PERFORM + where
                + " ORDER BY PORT_ID, VALID_DATE DESC";
        return queryQuietly(sql, PERFORM_SUMMARY_COLUMNS, args);
    }

    public List<Map<String, Object>> findRiskSummary(List<String> portIds, LocalDate bizDate) {
        if (narrowViewsEnabled) {
            List<Map<String, Object>> narrow = findNarrowSummary(
                    portIds, bizDate, NARROW_RISK_METRICS);
            if (!narrow.isEmpty()) {
                return narrow;
            }
        }
        List<Object> args = new ArrayList<>();
        String where = buildDateWhere(portIds, bizDate, args);
        String sql = "SELECT " + SELECT_RISK_SUMMARY + " FROM " + TABLE_RISK + where
                + " ORDER BY PORT_ID, VALID_DATE DESC";
        return queryQuietly(sql, RISK_SUMMARY_COLUMNS, args);
    }

    public List<Map<String, Object>> findNarrowSummary(List<String> portIds, LocalDate bizDate,
                                                       List<String> metrics) {
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder("SELECT PORT_ID, VALID_DATE");
        for (String metric : metrics) {
            sql.append(", max(").append(metric).append(") AS ").append(metric);
        }
        sql.append(" FROM ").append(NARROW_RANK_TABLE).append(" WHERE 1 = 1");
        appendPortFilter(sql, args, portIds);
        if (bizDate != null) {
            sql.append(" AND VALID_DATE <= ?");
            args.add(bizDate);
        }
        sql.append(" GROUP BY PORT_ID, VALID_DATE ORDER BY PORT_ID, VALID_DATE DESC");
        List<String> columns = new ArrayList<>();
        columns.add("PORT_ID");
        columns.add("VALID_DATE");
        columns.addAll(metrics);
        return queryQuietly(sql.toString(), columns, args);
    }

    public List<Map<String, Object>> findFinSummary(List<String> portIds, LocalDate bizDate) {
        List<Object> args = new ArrayList<>();
        String where = buildDateWhere(portIds, bizDate, args);
        String sql = "SELECT " + SELECT_FIN_SUMMARY + " FROM " + TABLE_FIN + where
                + " ORDER BY PORT_ID, VALID_DATE DESC";
        return queryQuietly(sql, FIN_SUMMARY_COLUMNS, args);
    }

    public List<Map<String, Object>> findTimeseriesPerform(String portId, LocalDate startDate, LocalDate endDate) {
        List<Object> args = new ArrayList<>();
        String where = buildPortRangeWhere(portId, startDate, endDate, args);
        String sql = "SELECT " + SELECT_TS_PERFORM + " FROM " + TABLE_PERFORM + where
                + " ORDER BY VALID_DATE";
        return queryQuietly(sql, TIMESERIES_PERFORM_COLUMNS, args);
    }

    public List<Map<String, Object>> findTimeseriesRisk(String portId, LocalDate startDate, LocalDate endDate) {
        List<Object> args = new ArrayList<>();
        String where = buildPortRangeWhere(portId, startDate, endDate, args);
        String sql = "SELECT " + SELECT_TS_RISK + " FROM " + TABLE_RISK + where
                + " ORDER BY VALID_DATE";
        return queryQuietly(sql, TIMESERIES_RISK_COLUMNS, args);
    }

    public List<Map<String, Object>> findTimeseriesFin(String portId, LocalDate startDate, LocalDate endDate) {
        List<Object> args = new ArrayList<>();
        String where = buildPortRangeWhere(portId, startDate, endDate, args);
        String sql = "SELECT " + SELECT_TS_FIN + " FROM " + TABLE_FIN + where
                + " ORDER BY VALID_DATE";
        return queryQuietly(sql, TIMESERIES_FIN_COLUMNS, args);
    }

    public long countMetrics(List<String> portIds, LocalDate startDate, LocalDate endDate) {
        List<Object> args = new ArrayList<>();
        String where = buildRangeWhere(portIds, startDate, endDate, args);
        try {
            Long total = ckJdbc.queryForObject(
                    "SELECT COUNT(*) FROM " + TABLE_RISK + where, Long.class, args.toArray());
            return total == null ? 0L : total;
        } catch (DataAccessException ex) {
            return 0L;
        }
    }

    public List<Map<String, Object>> findMetricsPage(List<String> portIds, LocalDate startDate,
                                                     LocalDate endDate, int offset, int limit) {
        List<Object> args = new ArrayList<>();
        String where = buildRangeWhere(portIds, startDate, endDate, args);
        String sql = "SELECT " + SELECT_METRICS_RISK + " FROM " + TABLE_RISK + where
                + " ORDER BY VALID_DATE DESC, PORT_ID LIMIT ? OFFSET ?";
        args.add(limit);
        args.add(offset);
        return queryQuietly(sql, METRICS_RISK_COLUMNS, args);
    }

    public List<Map<String, Object>> findPerformMetrics(List<String> portIds, LocalDate startDate,
                                                        LocalDate endDate) {
        List<Object> args = new ArrayList<>();
        String where = buildRangeWhere(portIds, startDate, endDate, args);
        String sql = "SELECT " + String.join(", ", METRICS_PERFORM_COLUMNS) + " FROM " + TABLE_PERFORM
                + where + " ORDER BY VALID_DATE, PORT_ID";
        return queryQuietly(sql, METRICS_PERFORM_COLUMNS, args);
    }

    private List<Map<String, Object>> queryQuietly(String sql, List<String> columns, List<Object> args) {
        try {
            return List.copyOf(ckJdbc.query(sql,
                    (rs, rowNum) -> readRow(rs, columns), args.toArray()));
        } catch (DataAccessException ex) {
            return List.of();
        }
    }

    private static String buildPortRangeWhere(String portId, LocalDate startDate, LocalDate endDate,
                                              List<Object> args) {
        StringBuilder where = new StringBuilder(" WHERE _sign = 1");
        if (portId != null && !portId.isBlank()) {
            where.append(" AND PORT_ID = ?");
            args.add(portId.trim());
        }
        if (startDate != null) {
            where.append(" AND VALID_DATE >= ?");
            args.add(startDate);
        }
        if (endDate != null) {
            where.append(" AND VALID_DATE <= ?");
            args.add(endDate);
        }
        return where.toString();
    }

    private static String buildDateWhere(List<String> portIds, LocalDate bizDate, List<Object> args) {
        StringBuilder where = new StringBuilder(" WHERE _sign = 1");
        appendPortFilter(where, args, portIds);
        if (bizDate != null) {
            where.append(" AND VALID_DATE <= ?");
            args.add(bizDate);
        }
        return where.toString();
    }

    private static String buildRangeWhere(List<String> portIds, LocalDate startDate, LocalDate endDate,
                                          List<Object> args) {
        StringBuilder where = new StringBuilder(" WHERE _sign = 1");
        appendPortFilter(where, args, portIds);
        if (startDate != null) {
            where.append(" AND VALID_DATE >= ?");
            args.add(startDate);
        }
        if (endDate != null) {
            where.append(" AND VALID_DATE <= ?");
            args.add(endDate);
        }
        return where.toString();
    }

    private static void appendPortFilter(StringBuilder where, List<Object> args, List<String> portIds) {
        if (portIds == null || portIds.isEmpty()) {
            return;
        }
        String placeholders = String.join(",", Collections.nCopies(portIds.size(), "?"));
        where.append(" AND PORT_ID IN (").append(placeholders).append(")");
        args.addAll(portIds);
    }

    private static Map<String, Object> readRow(ResultSet rs, List<String> columns) throws SQLException {
        Map<String, Object> row = new LinkedHashMap<>();
        for (String column : columns) {
            row.put(column, readValue(rs, column));
        }
        return row;
    }

    private static Object readValue(ResultSet rs, String column) throws SQLException {
        Object raw = rs.getObject(column);
        if (raw == null) {
            return null;
        }
        if (raw instanceof BigDecimal decimal) {
            return decimal;
        }
        if (raw instanceof Number number) {
            return new BigDecimal(number.toString());
        }
        if (raw instanceof Timestamp timestamp) {
            return timestamp.toLocalDateTime().toString();
        }
        if (raw instanceof java.sql.Date date) {
            return date.toLocalDate().toString();
        }
        if (raw instanceof LocalDate || raw instanceof LocalDateTime) {
            return raw.toString();
        }
        return raw;
    }
}
