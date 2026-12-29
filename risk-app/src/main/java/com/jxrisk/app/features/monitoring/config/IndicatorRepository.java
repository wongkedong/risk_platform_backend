package com.jxrisk.app.features.monitoring.config;

import com.jxrisk.app.platform.config.PlatformDataSource;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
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
 * MySQL repository for {@code li_isup_indicator}. Explicitly bound to the platform
 * MySQL pool (never the ClickHouse pool).
 */
@Repository
@ConditionalOnProperty(name = "features.monitoring.enabled", havingValue = "true", matchIfMissing = true)
public class IndicatorRepository {

    public static final String TABLE = "li_isup_indicator";
    public static final String DATA_SOURCE = "platformMysql";

    private static final String SELECT_COLUMNS =
            "IND_ID, IND_NAME, IND_TYPE, EXPR, SUP_TYPE, TIME_POINT, SUP_FREQUENCY, SUP_DIRECTION, "
                    + "WARN_COND, APPROVE_COND, FOUL_COND, IS_ADJUST, ADJUST, IS_ENABLED, MEMO, "
                    + "CREATE_USER, CREATE_DEPT, CREATE_TIME, UPDATE_USER, UPDATE_TIME, "
                    + "IS_EXCP_WHEN_DIV_ZERO, COMPARE_DAYS, IS_DISPLAY_ORIGINAL, STATUS, li_ind_label, "
                    + "INDEX_STYLE_CLASSIFY, ADJUSTCALENDAR, PENETRATION_RULE, RISK_CATE, METRIC_PROP, "
                    + "METRIC_FREQ, LEAD_MANAGE, RESPONSIBLE_DEPART, REGULATORY_REQUIRE, DECIMAL_METHOD, "
                    + "IND_NUMBER";

    private final JdbcTemplate jdbc;

    public IndicatorRepository(PlatformDataSource platformDataSource) {
        this.jdbc = platformDataSource.jdbcTemplate();
    }

    public long count(String keyword, String supType, String indType, String riskCate) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM " + TABLE + " WHERE 1=1");
        List<Object> args = new ArrayList<>();
        appendFilters(sql, args, keyword, supType, indType, riskCate);
        Long total = jdbc.queryForObject(sql.toString(), Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public List<IndicatorRow> findPage(String keyword, String supType, String indType, String riskCate,
                                       int offset, int limit) {
        StringBuilder sql = new StringBuilder("SELECT " + SELECT_COLUMNS + " FROM " + TABLE + " WHERE 1=1");
        List<Object> args = new ArrayList<>();
        appendFilters(sql, args, keyword, supType, indType, riskCate);
        sql.append(" ORDER BY IND_ID LIMIT ? OFFSET ?");
        args.add(limit);
        args.add(offset);
        return List.copyOf(jdbc.query(sql.toString(), (rs, rowNum) -> mapRow(rs), args.toArray()));
    }

    private static void appendFilters(StringBuilder sql, List<Object> args, String keyword,
                                      String supType, String indType, String riskCate) {
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (IND_ID LIKE ? OR IND_NAME LIKE ?)");
            String like = "%" + keyword.trim() + "%";
            args.add(like);
            args.add(like);
        }
        if (supType != null && !supType.isBlank()) {
            sql.append(" AND SUP_TYPE = ?");
            args.add(supType.trim());
        }
        if (indType != null && !indType.isBlank()) {
            sql.append(" AND IND_TYPE = ?");
            args.add(indType.trim());
        }
        if (riskCate != null && !riskCate.isBlank()) {
            sql.append(" AND RISK_CATE = ?");
            args.add(riskCate.trim());
        }
    }

    public IndicatorRow findById(String indId) {
        if (indId == null || indId.isBlank()) {
            return null;
        }
        List<IndicatorRow> rows = jdbc.query(
                "SELECT " + SELECT_COLUMNS + " FROM " + TABLE + " WHERE IND_ID = ?",
                (rs, rowNum) -> mapRow(rs), indId.trim());
        return rows.isEmpty() ? null : rows.get(0);
    }

    public void insert(IndicatorRow r) {
        String sql = "INSERT INTO " + TABLE + " (" + SELECT_COLUMNS + ") VALUES ("
                + "?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
        jdbc.update(sql, insertArgs(r));
    }

    public void update(IndicatorRow r) {
        String sql = "UPDATE " + TABLE + " SET IND_NAME=?, IND_TYPE=?, EXPR=?, SUP_TYPE=?, TIME_POINT=?, "
                + "SUP_FREQUENCY=?, SUP_DIRECTION=?, WARN_COND=?, APPROVE_COND=?, FOUL_COND=?, IS_ADJUST=?, "
                + "ADJUST=?, IS_ENABLED=?, MEMO=?, CREATE_USER=?, CREATE_DEPT=?, CREATE_TIME=?, UPDATE_USER=?, "
                + "UPDATE_TIME=?, IS_EXCP_WHEN_DIV_ZERO=?, COMPARE_DAYS=?, IS_DISPLAY_ORIGINAL=?, STATUS=?, "
                + "li_ind_label=?, INDEX_STYLE_CLASSIFY=?, ADJUSTCALENDAR=?, PENETRATION_RULE=?, RISK_CATE=?, "
                + "METRIC_PROP=?, METRIC_FREQ=?, LEAD_MANAGE=?, RESPONSIBLE_DEPART=?, REGULATORY_REQUIRE=?, "
                + "DECIMAL_METHOD=?, IND_NUMBER=? WHERE IND_ID=?";
        List<Object> args = new ArrayList<>();
        args.add(r.indName());
        args.add(r.indType());
        args.add(r.expr());
        args.add(r.supType());
        args.add(r.timePoint());
        args.add(r.supFrequency());
        args.add(r.supDirection());
        args.add(r.warnCond());
        args.add(r.approveCond());
        args.add(r.foulCond());
        args.add(r.isAdjust());
        args.add(r.adjust());
        args.add(r.isEnabled());
        args.add(r.memo());
        args.add(r.createUser());
        args.add(r.createDept());
        args.add(timestamp(r.createTime()));
        args.add(r.updateUser());
        args.add(timestamp(r.updateTime()));
        args.add(r.isExcpWhenDivZero());
        args.add(r.compareDays());
        args.add(r.isDisplayOriginal());
        args.add(r.status());
        args.add(r.liIndLabel());
        args.add(r.indexStyleClassify());
        args.add(r.adjustcalendar());
        args.add(r.penetrationRule());
        args.add(r.riskCate());
        args.add(r.metricProp());
        args.add(r.metricFreq());
        args.add(r.leadManage());
        args.add(r.responsibleDepart());
        args.add(r.regulatoryRequire());
        args.add(r.decimalMethod());
        args.add(r.indNumber());
        args.add(r.indId());
        jdbc.update(sql, args.toArray());
    }

    private static Object[] insertArgs(IndicatorRow r) {
        return new Object[]{
                r.indId(), r.indName(), r.indType(), r.expr(), r.supType(), r.timePoint(),
                r.supFrequency(), r.supDirection(), r.warnCond(), r.approveCond(), r.foulCond(),
                r.isAdjust(), r.adjust(), r.isEnabled(), r.memo(), r.createUser(), r.createDept(),
                timestamp(r.createTime()), r.updateUser(), timestamp(r.updateTime()),
                r.isExcpWhenDivZero(), r.compareDays(), r.isDisplayOriginal(), r.status(),
                r.liIndLabel(), r.indexStyleClassify(), r.adjustcalendar(), r.penetrationRule(),
                r.riskCate(), r.metricProp(), r.metricFreq(), r.leadManage(), r.responsibleDepart(),
                r.regulatoryRequire(), r.decimalMethod(), r.indNumber()
        };
    }

    private static IndicatorRow mapRow(ResultSet rs) throws SQLException {
        return new IndicatorRow(
                rs.getString("IND_ID"),
                rs.getString("IND_NAME"),
                rs.getString("IND_TYPE"),
                rs.getString("EXPR"),
                rs.getString("SUP_TYPE"),
                rs.getString("TIME_POINT"),
                rs.getString("SUP_FREQUENCY"),
                rs.getString("SUP_DIRECTION"),
                rs.getString("WARN_COND"),
                rs.getString("APPROVE_COND"),
                rs.getString("FOUL_COND"),
                rs.getString("IS_ADJUST"),
                integer(rs, "ADJUST"),
                rs.getString("IS_ENABLED"),
                rs.getString("MEMO"),
                rs.getString("CREATE_USER"),
                rs.getString("CREATE_DEPT"),
                dateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"),
                dateTime(rs, "UPDATE_TIME"),
                rs.getString("IS_EXCP_WHEN_DIV_ZERO"),
                integer(rs, "COMPARE_DAYS"),
                rs.getString("IS_DISPLAY_ORIGINAL"),
                rs.getString("STATUS"),
                rs.getString("li_ind_label"),
                rs.getString("INDEX_STYLE_CLASSIFY"),
                rs.getString("ADJUSTCALENDAR"),
                rs.getString("PENETRATION_RULE"),
                rs.getString("RISK_CATE"),
                rs.getString("METRIC_PROP"),
                rs.getString("METRIC_FREQ"),
                rs.getString("LEAD_MANAGE"),
                rs.getString("RESPONSIBLE_DEPART"),
                rs.getString("REGULATORY_REQUIRE"),
                rs.getString("DECIMAL_METHOD"),
                rs.getString("IND_NUMBER"));
    }

    public static Map<String, Object> toMap(IndicatorRow row) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("indId", row.indId());
        map.put("indName", row.indName());
        map.put("indType", row.indType());
        map.put("expr", row.expr());
        map.put("supType", row.supType());
        map.put("timePoint", row.timePoint());
        map.put("supFrequency", row.supFrequency());
        map.put("supDirection", row.supDirection());
        map.put("warnCond", row.warnCond());
        map.put("approveCond", row.approveCond());
        map.put("foulCond", row.foulCond());
        map.put("isAdjust", row.isAdjust());
        map.put("adjust", row.adjust());
        map.put("isEnabled", row.isEnabled());
        map.put("memo", row.memo());
        map.put("isExcpWhenDivZero", row.isExcpWhenDivZero());
        map.put("compareDays", row.compareDays());
        map.put("isDisplayOriginal", row.isDisplayOriginal());
        map.put("status", row.status());
        map.put("liIndLabel", row.liIndLabel());
        map.put("indexStyleClassify", row.indexStyleClassify());
        map.put("adjustcalendar", row.adjustcalendar());
        map.put("penetrationRule", row.penetrationRule());
        map.put("riskCate", row.riskCate());
        map.put("metricProp", row.metricProp());
        map.put("metricFreq", row.metricFreq());
        map.put("leadManage", row.leadManage());
        map.put("responsibleDepart", row.responsibleDepart());
        map.put("regulatoryRequire", row.regulatoryRequire());
        map.put("decimalMethod", row.decimalMethod());
        map.put("indNumber", row.indNumber());
        map.put("createUser", row.createUser());
        map.put("createDept", row.createDept());
        map.put("createTime", row.createTime() == null ? null : row.createTime().toString());
        map.put("updateUser", row.updateUser());
        map.put("updateTime", row.updateTime() == null ? null : row.updateTime().toString());
        return map;
    }

    static Integer integer(ResultSet rs, String column) throws SQLException {
        Object value = rs.getObject(column);
        return value == null ? null : ((Number) value).intValue();
    }

    static LocalDateTime dateTime(ResultSet rs, String column) throws SQLException {
        Timestamp ts = rs.getTimestamp(column);
        return ts == null ? null : ts.toLocalDateTime();
    }

    static Timestamp timestamp(LocalDateTime value) {
        return value == null ? null : Timestamp.valueOf(value);
    }

    public record IndicatorRow(
            String indId,
            String indName,
            String indType,
            String expr,
            String supType,
            String timePoint,
            String supFrequency,
            String supDirection,
            String warnCond,
            String approveCond,
            String foulCond,
            String isAdjust,
            Integer adjust,
            String isEnabled,
            String memo,
            String createUser,
            String createDept,
            LocalDateTime createTime,
            String updateUser,
            LocalDateTime updateTime,
            String isExcpWhenDivZero,
            Integer compareDays,
            String isDisplayOriginal,
            String status,
            String liIndLabel,
            String indexStyleClassify,
            String adjustcalendar,
            String penetrationRule,
            String riskCate,
            String metricProp,
            String metricFreq,
            String leadManage,
            String responsibleDepart,
            String regulatoryRequire,
            String decimalMethod,
            String indNumber) {
    }
}
