package com.jxrisk.app.features.monitoring.runtime;

import org.springframework.beans.factory.annotation.Qualifier;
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
 * Read-only ClickHouse repository for risk analysis queries against
 * {@code li_isup_point_val} and {@code li_isup_point_det_val}. Only SELECT statements
 * are issued; the two tables remain owned exclusively by the batch producer.
 */
@Repository
@ConditionalOnProperty(name = "features.monitoring.enabled", havingValue = "true", matchIfMissing = true)
public class RiskAnalyzeRepository {

    private static final String POINT_TABLE = "li_isup_point_val";
    private static final String DETAIL_TABLE = "li_isup_point_det_val";

    private static final String RESULT_COLUMNS =
            "PORTFOLIO_ID, IND_ID, SUP_DATE, SUP_FREQUENCY, SUP_VAL, SUP_STAT, SUP_UNITE_STAT, "
                    + "WARN_COND, APPROVE_COND, FOUL_COND, FOUL_DAYS, MATH_PROCESS, CON_FOUL_DAYS";

    private static final String DETAIL_COLUMNS =
            "PORTFOLIO_ID, IND_ID, SUP_DATE, SUP_FREQUENCY, ASSET_CODE, ASSET_NAME, SUP_VAL, "
                    + "MATH_PROCESS, SUP_STAT, rvalue_long_text, asset_long_code";

    private final JdbcTemplate ckJdbc;

    public RiskAnalyzeRepository(@Qualifier("clickHouseJdbcTemplate") JdbcTemplate ckJdbc) {
        this.ckJdbc = ckJdbc;
    }

    public long countResults(ResultFilter filter) {
        ResultFilter safe = filter == null ? ResultFilter.empty() : filter;
        List<Object> args = new ArrayList<>();
        String where = buildResultWhere(safe, args);
        Long total = ckJdbc.queryForObject(
                "SELECT COUNT(*) FROM " + POINT_TABLE + where, Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public List<PointRow> findResults(ResultFilter filter, int offset, int limit) {
        ResultFilter safe = filter == null ? ResultFilter.empty() : filter;
        List<Object> args = new ArrayList<>();
        String where = buildResultWhere(safe, args);
        StringBuilder sql = new StringBuilder("SELECT " + RESULT_COLUMNS + " FROM " + POINT_TABLE
                + where + " ORDER BY SUP_DATE DESC, PORTFOLIO_ID, IND_ID LIMIT ? OFFSET ?");
        args.add(limit);
        args.add(offset);
        return List.copyOf(ckJdbc.query(sql.toString(), (rs, rowNum) -> mapPoint(rs), args.toArray()));
    }

    public List<DetailRow> findDetails(String indId, DetailFilter filter) {
        if (indId == null || indId.isBlank()) {
            return List.of();
        }
        DetailFilter safe = filter == null ? DetailFilter.empty() : filter;
        StringBuilder sql = new StringBuilder("SELECT " + DETAIL_COLUMNS + " FROM " + DETAIL_TABLE
                + " WHERE _sign = 1 AND IND_ID = ?");
        List<Object> args = new ArrayList<>();
        args.add(indId.trim());
        if (notBlank(safe.portfolioId())) {
            sql.append(" AND PORTFOLIO_ID = ?");
            args.add(safe.portfolioId().trim());
        }
        if (notBlank(safe.assetCode())) {
            sql.append(" AND ASSET_CODE LIKE ?");
            args.add("%" + safe.assetCode().trim() + "%");
        }
        if (notBlank(safe.status())) {
            sql.append(" AND SUP_STAT = ?");
            args.add(safe.status().trim());
        }
        if (safe.startDate() != null) {
            sql.append(" AND SUP_DATE >= ?");
            args.add(Timestamp.valueOf(safe.startDate().atStartOfDay()));
        }
        if (safe.endDate() != null) {
            sql.append(" AND SUP_DATE < ?");
            args.add(Timestamp.valueOf(safe.endDate().plusDays(1).atStartOfDay()));
        }
        sql.append(" ORDER BY SUP_DATE DESC, ASSET_CODE");
        return List.copyOf(ckJdbc.query(sql.toString(), (rs, rowNum) -> mapDetail(rs), args.toArray()));
    }

    private static String buildResultWhere(ResultFilter filter, List<Object> args) {
        StringBuilder where = new StringBuilder(" WHERE _sign = 1");
        if (notBlank(filter.portfolioId())) {
            where.append(" AND PORTFOLIO_ID = ?");
            args.add(filter.portfolioId().trim());
        }
        if (notBlank(filter.indId())) {
            where.append(" AND IND_ID = ?");
            args.add(filter.indId().trim());
        }
        if (filter.statuses() != null && !filter.statuses().isEmpty()) {
            where.append(" AND SUP_STAT IN (");
            for (int i = 0; i < filter.statuses().size(); i++) {
                if (i > 0) {
                    where.append(',');
                }
                where.append('?');
                args.add(filter.statuses().get(i));
            }
            where.append(')');
        }
        if (notBlank(filter.keyword())) {
            where.append(" AND (PORTFOLIO_ID LIKE ? OR IND_ID LIKE ?)");
            String like = "%" + filter.keyword().trim() + "%";
            args.add(like);
            args.add(like);
        }
        if (filter.startDate() != null) {
            where.append(" AND SUP_DATE >= ?");
            args.add(Timestamp.valueOf(filter.startDate().atStartOfDay()));
        }
        if (filter.endDate() != null) {
            where.append(" AND SUP_DATE < ?");
            args.add(Timestamp.valueOf(filter.endDate().plusDays(1).atStartOfDay()));
        }
        return where.toString();
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    private static LocalDateTime localDateTime(ResultSet rs, String column) throws SQLException {
        Timestamp ts = rs.getTimestamp(column);
        return ts == null ? null : ts.toLocalDateTime();
    }

    private static Integer integer(ResultSet rs, String column) throws SQLException {
        Object value = rs.getObject(column);
        return value == null ? null : ((Number) value).intValue();
    }

    private static PointRow mapPoint(ResultSet rs) throws SQLException {
        return new PointRow(
                rs.getString("PORTFOLIO_ID"),
                rs.getString("IND_ID"),
                localDateTime(rs, "SUP_DATE"),
                rs.getString("SUP_FREQUENCY"),
                rs.getString("SUP_VAL"),
                rs.getString("SUP_STAT"),
                rs.getString("SUP_UNITE_STAT"),
                rs.getString("WARN_COND"),
                rs.getString("APPROVE_COND"),
                rs.getString("FOUL_COND"),
                integer(rs, "FOUL_DAYS"),
                rs.getString("MATH_PROCESS"),
                integer(rs, "CON_FOUL_DAYS"));
    }

    private static DetailRow mapDetail(ResultSet rs) throws SQLException {
        return new DetailRow(
                rs.getString("PORTFOLIO_ID"),
                rs.getString("IND_ID"),
                localDateTime(rs, "SUP_DATE"),
                rs.getString("SUP_FREQUENCY"),
                rs.getString("ASSET_CODE"),
                rs.getString("ASSET_NAME"),
                rs.getString("SUP_VAL"),
                rs.getString("MATH_PROCESS"),
                rs.getString("SUP_STAT"),
                rs.getString("rvalue_long_text"),
                rs.getString("asset_long_code"));
    }

    public record ResultFilter(
            String portfolioId,
            String indId,
            List<String> statuses,
            String keyword,
            LocalDate startDate,
            LocalDate endDate) {

        public ResultFilter {
            statuses = statuses == null ? List.of() : List.copyOf(statuses);
        }

        public static ResultFilter empty() {
            return new ResultFilter(null, null, List.of(), null, null, null);
        }
    }

    public record DetailFilter(
            String portfolioId,
            String assetCode,
            String status,
            LocalDate startDate,
            LocalDate endDate) {

        public static DetailFilter empty() {
            return new DetailFilter(null, null, null, null, null);
        }
    }

    public record PointRow(
            String portfolioId,
            String indId,
            LocalDateTime supDate,
            String supFrequency,
            String supVal,
            String supStat,
            String supUniteStat,
            String warnCond,
            String approveCond,
            String foulCond,
            Integer foulDays,
            String mathProcess,
            Integer conFoulDays) {
    }

    public record DetailRow(
            String portfolioId,
            String indId,
            LocalDateTime supDate,
            String supFrequency,
            String assetCode,
            String assetName,
            String supVal,
            String mathProcess,
            String supStat,
            String rvalueLongText,
            String assetLongCode) {
    }
}
