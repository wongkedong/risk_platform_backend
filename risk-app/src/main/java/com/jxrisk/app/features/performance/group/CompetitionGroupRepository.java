package com.jxrisk.app.features.performance.group;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Read-only ClickHouse repository for competition groups and performance ranking:
 * {@code tag_ptl_group} (60 columns, {@code SHARPE_MEDIAN_*}/{@code CALMAR_MEDIAN_*}),
 * {@code tag_ptl_group_fund} (50 columns, {@code SHARP_*}/{@code KARMA_*}) and
 * {@code tag_ptl_performance_rank} (25 columns, {@code START_DATE}/{@code END_DATE} are
 * {@code DateTime}). All queries use explicit column projection; no write SQL is issued.
 */
@Repository
@ConditionalOnProperty(name = "features.performance.enabled", havingValue = "true", matchIfMissing = true)
public class CompetitionGroupRepository {

    public static final String TABLE_GROUP = "tag_ptl_group";
    public static final String TABLE_GROUP_FUND = "tag_ptl_group_fund";
    public static final String TABLE_RANK = "tag_ptl_performance_rank";

    public static final List<String> GROUP_COLUMNS = List.of(
            "GROUP_ID", "GROUP_NAME", "VALID_DATE",
            "RETURN_1M", "RETURN_3M", "RETURN_6M", "RETURN_12M", "RETURN_1Y", "RETURN_S",
            "STD_1M", "STD_3M", "STD_6M", "STD_12M", "STD_1Y", "STD_S",
            "SEMIVAR_1M", "SEMIVAR_3M", "SEMIVAR_6M", "SEMIVAR_12M", "SEMIVAR_1Y", "SEMIVAR_S",
            "MAXDD_1M", "MAXDD_3M", "MAXDD_6M", "MAXDD_12M", "MAXDD_1Y", "MAXDD_S",
            "CREATE_USER", "CREATE_DEPT", "CREATE_TIME", "UPDATE_USER", "UPDATE_TIME", "INPUT_TYPE",
            "RETURN_MEDIAN_PERIOD", "RETURN_MEDIAN_1M", "RETURN_MEDIAN_3M", "RETURN_MEDIAN_6M",
            "RETURN_MEDIAN_1Y", "RETURN_MEDIAN_3Y",
            "STD_MEDIAN_PERIOD", "STD_MEDIAN_1M", "STD_MEDIAN_3M", "STD_MEDIAN_6M",
            "STD_MEDIAN_1Y", "STD_MEDIAN_3Y",
            "MDD_MEDIAN_PERIOD", "MDD_MEDIAN_1M", "MDD_MEDIAN_3M", "MDD_MEDIAN_6M",
            "MDD_MEDIAN_1Y", "MDD_MEDIAN_3Y",
            "SHARPE_MEDIAN_1M", "SHARPE_MEDIAN_3M", "SHARPE_MEDIAN_6M", "SHARPE_MEDIAN_1Y",
            "CALMAR_MEDIAN_1M", "CALMAR_MEDIAN_3M", "CALMAR_MEDIAN_6M", "CALMAR_MEDIAN_1Y");

    public static final List<String> GROUP_FUND_COLUMNS = List.of(
            "SEC_ID", "SEC_NAME", "GROUP_ID", "GROUP_NAME", "VALID_DATE",
            "RETURN_1M", "RETURN_3M", "RETURN_6M", "RETURN_12M", "RETURN_1Y", "RETURN_S",
            "STD_1M", "STD_3M", "STD_6M", "STD_12M", "STD_1Y", "STD_S",
            "SEMIVAR_1M", "SEMIVAR_3M", "SEMIVAR_6M", "SEMIVAR_12M", "SEMIVAR_1Y", "SEMIVAR_S",
            "MAXDD_1M", "MAXDD_3M", "MAXDD_6M", "MAXDD_12M", "MAXDD_1Y", "MAXDD_S",
            "CREATE_USER", "CREATE_DEPT", "CREATE_TIME", "UPDATE_USER", "UPDATE_TIME", "INPUT_TYPE",
            "DAY_YIELD", "RETURN_2Y",
            "SHARP_1M", "SHARP_3M", "SHARP_6M", "SHARP_12M", "SHARP_1Y", "SHARP_S",
            "KARMA_1M", "KARMA_3M", "KARMA_6M", "KARMA_12M", "KARMA_1Y", "KARMA_S");

    public static final List<String> RANK_COLUMNS = List.of(
            "PORT_ID", "PORT_NAME", "START_DATE", "END_DATE", "RANK", "RANK_SCORE",
            "NAV_S_RATE_RETURN_RATE", "DURATION_RETURN_RATE", "CREDIT_RETURN_RATE",
            "SPEC_RETURN_RATE", "TRADE_ERROR_RATE", "LEVER_EFFECT_RATE",
            "STATIC_SCORE", "STATIC_RANK", "DURATION_SCORE", "DURATION_RANK",
            "CREDIT_SCORE", "CREDIT_RANK", "SPEC_SCORE", "SPEC_RANK",
            "TRADE_ERROR_SCORE", "TRADE_ERROR_RANK", "LEVER_EFFECT_SCORE", "LEVER_EFFECT_RANK");

    private static final String SELECT_GROUP = String.join(", ", GROUP_COLUMNS);
    private static final String SELECT_GROUP_FUND = String.join(", ", GROUP_FUND_COLUMNS);
    private static final String SELECT_RANK = String.join(", ", RANK_COLUMNS);

    private final JdbcTemplate ckJdbc;

    public CompetitionGroupRepository(@Qualifier("clickHouseJdbcTemplate") JdbcTemplate ckJdbc) {
        this.ckJdbc = ckJdbc;
    }

    public long countGroups(String groupId, String keyword, LocalDate validDate) {
        List<Object> args = new ArrayList<>();
        String where = buildGroupWhere(groupId, keyword, validDate, args);
        Long total = ckJdbc.queryForObject(
                "SELECT COUNT(*) FROM " + TABLE_GROUP + where, Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public List<Map<String, Object>> findGroupPage(String groupId, String keyword, LocalDate validDate,
                                                   int offset, int limit) {
        List<Object> args = new ArrayList<>();
        String where = buildGroupWhere(groupId, keyword, validDate, args);
        String sql = "SELECT " + SELECT_GROUP + " FROM " + TABLE_GROUP + where
                + " ORDER BY VALID_DATE DESC, GROUP_ID LIMIT ? OFFSET ?";
        args.add(limit);
        args.add(offset);
        return List.copyOf(ckJdbc.query(sql, (rs, rowNum) -> readRow(rs, GROUP_COLUMNS), args.toArray()));
    }

    private static String buildGroupWhere(String groupId, String keyword, LocalDate validDate,
                                          List<Object> args) {
        StringBuilder where = new StringBuilder(" WHERE _sign = 1");
        if (groupId != null && !groupId.isBlank()) {
            where.append(" AND GROUP_ID = ?");
            args.add(groupId.trim());
        }
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (GROUP_ID LIKE ? OR GROUP_NAME LIKE ?)");
            String like = "%" + keyword.trim() + "%";
            args.add(like);
            args.add(like);
        }
        if (validDate != null) {
            where.append(" AND VALID_DATE = ?");
            args.add(validDate);
        }
        return where.toString();
    }

    public List<Map<String, Object>> findFunds(String groupId, LocalDate validDate) {
        StringBuilder sql = new StringBuilder("SELECT " + SELECT_GROUP_FUND + " FROM " + TABLE_GROUP_FUND
                + " WHERE _sign = 1");
        List<Object> args = new ArrayList<>();
        if (groupId != null && !groupId.isBlank()) {
            sql.append(" AND GROUP_ID = ?");
            args.add(groupId.trim());
        }
        if (validDate != null) {
            sql.append(" AND VALID_DATE = ?");
            args.add(validDate);
        }
        sql.append(" ORDER BY VALID_DATE DESC, GROUP_ID, SEC_ID");
        return List.copyOf(ckJdbc.query(sql.toString(),
                (rs, rowNum) -> readRow(rs, GROUP_FUND_COLUMNS), args.toArray()));
    }

    public long countRanks(String portId, LocalDate startDate, LocalDate endDate) {
        List<Object> args = new ArrayList<>();
        String where = buildRankWhere(portId, startDate, endDate, args);
        Long total = ckJdbc.queryForObject(
                "SELECT COUNT(*) FROM " + TABLE_RANK + where, Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public List<Map<String, Object>> findRankPage(String portId, LocalDate startDate, LocalDate endDate,
                                                  int offset, int limit) {
        List<Object> args = new ArrayList<>();
        String where = buildRankWhere(portId, startDate, endDate, args);
        String sql = "SELECT " + SELECT_RANK + " FROM " + TABLE_RANK + where
                + " ORDER BY START_DATE DESC, END_DATE DESC, PORT_ID LIMIT ? OFFSET ?";
        args.add(limit);
        args.add(offset);
        return List.copyOf(ckJdbc.query(sql, (rs, rowNum) -> readRow(rs, RANK_COLUMNS), args.toArray()));
    }

    private static String buildRankWhere(String portId, LocalDate startDate, LocalDate endDate,
                                         List<Object> args) {
        StringBuilder where = new StringBuilder(" WHERE _sign = 1");
        if (portId != null && !portId.isBlank()) {
            where.append(" AND PORT_ID = ?");
            args.add(portId.trim());
        }
        if (startDate != null) {
            where.append(" AND START_DATE >= ?");
            args.add(Timestamp.valueOf(startDate.atStartOfDay()));
        }
        if (endDate != null) {
            where.append(" AND END_DATE <= ?");
            args.add(Timestamp.valueOf(endDate.atTime(23, 59, 59)));
        }
        return where.toString();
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
