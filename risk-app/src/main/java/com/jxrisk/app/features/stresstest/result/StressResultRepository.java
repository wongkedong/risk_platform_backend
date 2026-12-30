package com.jxrisk.app.features.stresstest.result;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Read-only ClickHouse repository for the stress-test result read models:
 * {@code tag_st_port_ind_value}, {@code tag_st_asset_ind_value},
 * {@code tag_st_port_ind_value_exp}, {@code tag_st_tag_daily_result} (whose
 * {@code VALID_DATE} is a {@code DateTime}) and {@code tag_st_tag_static_result}.
 * Every query uses an explicit column projection; no wildcard projection and no write SQL.
 */
@Repository
@ConditionalOnProperty(name = "features.stresstest.enabled", havingValue = "true", matchIfMissing = true)
public class StressResultRepository {

    public static final String TABLE_PORT_IND = "tag_st_port_ind_value";
    public static final String TABLE_ASSET_IND = "tag_st_asset_ind_value";
    public static final String TABLE_PORT_IND_EXP = "tag_st_port_ind_value_exp";
    public static final String TABLE_TAG_DAILY = "tag_st_tag_daily_result";
    public static final String TABLE_TAG_STATIC = "tag_st_tag_static_result";
    public static final String NARROW_SUMMARY_TABLE = "ads_stresstest_summary";

    public static final List<String> SUMMARY_COLUMNS = List.of(
            "TEST_ID", "PORT_ID", "NET_ASSET",
            "NV_FALL_AMT_LIGHT", "NV_FALL_AMT_MIDDLE", "NV_FALL_AMT_HEAVY",
            "NET_VALUE_FALL_LIGHT", "NET_VALUE_FALL_MIDDLE", "NET_VALUE_FALL_HEAVY",
            "FLOW_COMP_IND_LIGHT", "FLOW_COMP_IND_MIDDLE", "FLOW_COMP_IND_HEAVY");

    public static final List<String> PORT_COLUMNS = List.of(
            "TEST_ID", "PORT_ID", "NET_ASSET", "LEVER_RATIO", "NEXT_OPEN_START_DATE",
            "REDEEM_RATIO_LIGHT", "REDEEM_RATIO_MIDDLE", "REDEEM_RATIO_HEAVY",
            "NV_FALL_AMT_LIGHT", "NV_FALL_AMT_MIDDLE", "NV_FALL_AMT_HEAVY",
            "NET_VALUE_FALL_LIGHT", "NET_VALUE_FALL_MIDDLE", "NET_VALUE_FALL_HEAVY",
            "PRESS_NV_LIGHT", "PRESS_NV_MIDDLE", "PRESS_NV_HEAVY",
            "FLOW_COMP_IND_LIGHT", "FLOW_COMP_IND_MIDDLE", "FLOW_COMP_IND_HEAVY",
            "AVG_REMAIN_DURAION_CTH", "P_INVESTER_PERCENT", "I_INVESTER_PERCENT",
            "INPUT_TYPE", "CREATE_USER", "CREATE_TIME", "UPDATE_USER", "UPDATE_TIME", "REMARK");

    public static final List<String> ASSET_COLUMNS = List.of(
            "TEST_ID", "PORT_ID", "SEC_ID", "CODE", "MDATE", "ST_OBJ_TYPE",
            "LIQ_COEF_TYPE", "LIQ_COEF_LIGHT", "FULL_MV", "M_DURATION", "DAY_BETA",
            "NV_FALL_AMT_LIGHT", "NV_FALL_AMT_MIDDLE", "NV_FALL_AMT_HEAVY",
            "NET_VALUE_FALL_LIGHT", "NET_VALUE_FALL_MIDDLE", "NET_VALUE_FALL_HEAVY",
            "PRESS_NV_LIGHT", "PRESS_NV_MIDDLE", "PRESS_NV_HEAVY",
            "ESTIMATE_LOSS_LIGHT", "OUPON_SPECIES",
            "INPUT_TYPE", "CREATE_USER", "CREATE_TIME", "UPDATE_USER", "UPDATE_TIME", "REMARK");

    public static final List<String> EXP_COLUMNS = List.of(
            "TEST_ID", "PORT_ID", "CODE", "IND_ID", "LEVEL", "IND_VALUE", "CALC_PROC",
            "INPUT_TYPE", "CREATE_USER", "CREATE_TIME", "UPDATE_USER", "UPDATE_TIME");

    public static final List<String> DAILY_COLUMNS = List.of(
            "TAG_ID", "VALID_DATE", "TAG_VALUE", "TAG_TYPE", "TAG_ST_TYPE", "TAG_USER",
            "IS_UPLOAD", "INPUT_TYPE", "CREATE_USER", "CREATE_TIME", "UPDATE_USER",
            "UPDATE_TIME", "REMARK");

    public static final List<String> STATIC_COLUMNS = List.of(
            "TAG_ID", "TAG_VALUE", "TAG_TYPE", "TAG_ST_TYPE", "TAG_USER", "IS_UPLOAD",
            "INPUT_TYPE", "CREATE_USER", "CREATE_TIME", "UPDATE_USER", "UPDATE_TIME", "REMARK");

    private static final String SELECT_PORT = String.join(", ", PORT_COLUMNS);
    private static final String SELECT_ASSET = String.join(", ", ASSET_COLUMNS);
    private static final String SELECT_EXP = String.join(", ", EXP_COLUMNS);
    private static final String SELECT_DAILY = String.join(", ", DAILY_COLUMNS);
    private static final String SELECT_STATIC = String.join(", ", STATIC_COLUMNS);

    private final JdbcTemplate ckJdbc;
    private final boolean narrowViewsEnabled;

    public StressResultRepository(@Qualifier("clickHouseJdbcTemplate") JdbcTemplate ckJdbc) {
        this(ckJdbc, true);
    }

    @Autowired
    public StressResultRepository(@Qualifier("clickHouseJdbcTemplate") JdbcTemplate ckJdbc,
                                  @Value("${platform.clickhouse.narrow-views-enabled:true}")
                                  boolean narrowViewsEnabled) {
        this.ckJdbc = ckJdbc;
        this.narrowViewsEnabled = narrowViewsEnabled;
    }

    /**
     * High-frequency stress-test portfolio summary: reads the 12-column narrow table first
     * and falls back to the wide table when the narrow table is unavailable or empty.
     */
    public List<Map<String, Object>> findPortfolioSummary(String testId) {
        if (narrowViewsEnabled) {
            try {
                List<Map<String, Object>> narrow = queryPortfolioSummary(NARROW_SUMMARY_TABLE, false, testId);
                if (!narrow.isEmpty()) {
                    return narrow;
                }
            } catch (DataAccessException ex) {
                // degrade to wide table
            }
        }
        return queryPortfolioSummary(TABLE_PORT_IND, true, testId);
    }

    private List<Map<String, Object>> queryPortfolioSummary(String table, boolean collapsing, String testId) {
        StringBuilder sql = new StringBuilder("SELECT TEST_ID, PORT_ID");
        for (String column : SUMMARY_COLUMNS) {
            if ("TEST_ID".equals(column) || "PORT_ID".equals(column)) {
                continue;
            }
            sql.append(", any(").append(column).append(") AS ").append(column);
        }
        sql.append(" FROM ").append(table).append(" WHERE TEST_ID = ?");
        if (collapsing) {
            sql.append(" AND _sign = 1");
        }
        sql.append(" GROUP BY TEST_ID, PORT_ID ORDER BY PORT_ID");
        try {
            return List.copyOf(ckJdbc.query(sql.toString(),
                    (rs, rowNum) -> readRow(rs, SUMMARY_COLUMNS), testId));
        } catch (DataAccessException ex) {
            return List.of();
        }
    }

    public List<Map<String, Object>> findPortfolios(String testId) {
        String sql = "SELECT " + SELECT_PORT + " FROM " + TABLE_PORT_IND
                + " WHERE _sign = 1 AND TEST_ID = ? ORDER BY PORT_ID";
        return List.copyOf(ckJdbc.query(sql,
                (rs, rowNum) -> readRow(rs, PORT_COLUMNS), testId));
    }

    public long countAssets(String testId, String portId, String secId) {
        List<Object> args = new ArrayList<>();
        String where = buildAssetWhere(testId, portId, secId, args);
        Long total = ckJdbc.queryForObject(
                "SELECT COUNT(*) FROM " + TABLE_ASSET_IND + where, Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public List<Map<String, Object>> findAssets(String testId, String portId, String secId,
                                                int offset, int limit) {
        List<Object> args = new ArrayList<>();
        String where = buildAssetWhere(testId, portId, secId, args);
        String sql = "SELECT " + SELECT_ASSET + " FROM " + TABLE_ASSET_IND + where
                + " ORDER BY PORT_ID, SEC_ID, CODE LIMIT ? OFFSET ?";
        args.add(limit);
        args.add(offset);
        return List.copyOf(ckJdbc.query(sql,
                (rs, rowNum) -> readRow(rs, ASSET_COLUMNS), args.toArray()));
    }

    public List<Map<String, Object>> findExplain(String testId, String portId, String indId) {
        StringBuilder sql = new StringBuilder("SELECT " + SELECT_EXP + " FROM " + TABLE_PORT_IND_EXP
                + " WHERE _sign = 1 AND TEST_ID = ?");
        List<Object> args = new ArrayList<>();
        args.add(testId);
        if (portId != null && !portId.isBlank()) {
            sql.append(" AND PORT_ID = ?");
            args.add(portId.trim());
        }
        if (indId != null && !indId.isBlank()) {
            sql.append(" AND IND_ID = ?");
            args.add(indId.trim());
        }
        sql.append(" ORDER BY PORT_ID, IND_ID, CODE, "
                + "CASE LEVEL WHEN '轻' THEN 1 WHEN '中' THEN 2 WHEN '重' THEN 3 WHEN '无' THEN 4 ELSE 9 END");
        return List.copyOf(ckJdbc.query(sql.toString(),
                (rs, rowNum) -> readRow(rs, EXP_COLUMNS), args.toArray()));
    }

    public long countDailyResults(String tagId, String tagValue, String tagType,
                                  Timestamp startTime, Timestamp endTime) {
        List<Object> args = new ArrayList<>();
        String where = buildDailyWhere(tagId, tagValue, tagType, startTime, endTime, args);
        Long total = ckJdbc.queryForObject(
                "SELECT COUNT(*) FROM " + TABLE_TAG_DAILY + where, Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public List<Map<String, Object>> findDailyResults(String tagId, String tagValue, String tagType,
                                                      Timestamp startTime, Timestamp endTime,
                                                      int offset, int limit) {
        List<Object> args = new ArrayList<>();
        String where = buildDailyWhere(tagId, tagValue, tagType, startTime, endTime, args);
        String sql = "SELECT " + SELECT_DAILY + " FROM " + TABLE_TAG_DAILY + where
                + " ORDER BY VALID_DATE DESC, TAG_ID, TAG_VALUE LIMIT ? OFFSET ?";
        args.add(limit);
        args.add(offset);
        return List.copyOf(ckJdbc.query(sql,
                (rs, rowNum) -> readRow(rs, DAILY_COLUMNS), args.toArray()));
    }

    public long countStaticResults(String tagId, String tagValue, String tagType) {
        List<Object> args = new ArrayList<>();
        String where = buildStaticWhere(tagId, tagValue, tagType, args);
        Long total = ckJdbc.queryForObject(
                "SELECT COUNT(*) FROM " + TABLE_TAG_STATIC + where, Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public List<Map<String, Object>> findStaticResults(String tagId, String tagValue, String tagType,
                                                       int offset, int limit) {
        List<Object> args = new ArrayList<>();
        String where = buildStaticWhere(tagId, tagValue, tagType, args);
        String sql = "SELECT " + SELECT_STATIC + " FROM " + TABLE_TAG_STATIC + where
                + " ORDER BY TAG_ID, TAG_VALUE LIMIT ? OFFSET ?";
        args.add(limit);
        args.add(offset);
        return List.copyOf(ckJdbc.query(sql,
                (rs, rowNum) -> readRow(rs, STATIC_COLUMNS), args.toArray()));
    }

    private static String buildAssetWhere(String testId, String portId, String secId,
                                          List<Object> args) {
        StringBuilder where = new StringBuilder(" WHERE _sign = 1 AND TEST_ID = ?");
        args.add(testId);
        if (portId != null && !portId.isBlank()) {
            where.append(" AND PORT_ID = ?");
            args.add(portId.trim());
        }
        if (secId != null && !secId.isBlank()) {
            where.append(" AND SEC_ID = ?");
            args.add(secId.trim());
        }
        return where.toString();
    }

    private static String buildDailyWhere(String tagId, String tagValue, String tagType,
                                          Timestamp startTime, Timestamp endTime,
                                          List<Object> args) {
        StringBuilder where = new StringBuilder(" WHERE _sign = 1");
        if (tagId != null && !tagId.isBlank()) {
            where.append(" AND TAG_ID = ?");
            args.add(tagId.trim());
        }
        if (tagValue != null && !tagValue.isBlank()) {
            where.append(" AND TAG_VALUE = ?");
            args.add(tagValue.trim());
        }
        if (tagType != null && !tagType.isBlank()) {
            where.append(" AND TAG_TYPE = ?");
            args.add(tagType.trim());
        }
        if (startTime != null) {
            where.append(" AND VALID_DATE >= ?");
            args.add(startTime);
        }
        if (endTime != null) {
            where.append(" AND VALID_DATE <= ?");
            args.add(endTime);
        }
        return where.toString();
    }

    private static String buildStaticWhere(String tagId, String tagValue, String tagType,
                                           List<Object> args) {
        StringBuilder where = new StringBuilder(" WHERE _sign = 1");
        if (tagId != null && !tagId.isBlank()) {
            where.append(" AND TAG_ID = ?");
            args.add(tagId.trim());
        }
        if (tagValue != null && !tagValue.isBlank()) {
            where.append(" AND TAG_VALUE = ?");
            args.add(tagValue.trim());
        }
        if (tagType != null && !tagType.isBlank()) {
            where.append(" AND TAG_TYPE = ?");
            args.add(tagType.trim());
        }
        return where.toString();
    }

    private static Map<String, Object> readRow(ResultSet rs, List<String> columns) throws SQLException {
        Map<String, Object> row = new LinkedHashMap<>();
        ResultSetMetaData meta = rs.getMetaData();
        int count = meta.getColumnCount();
        for (int i = 1; i <= count; i++) {
            String label = meta.getColumnLabel(i);
            String key = label == null ? columns.get(i - 1) : label.toUpperCase(java.util.Locale.ROOT);
            row.put(key, rs.getObject(i));
        }
        return row;
    }
}
