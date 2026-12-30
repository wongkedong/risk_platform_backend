package com.jxrisk.app.features.stresstest.result;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Read-only ClickHouse repository for the liquidity risk wide read model
 * {@code tag_ptl_liquidity_risk} (82 columns incl. {@code _sign}). All queries use an
 * explicit column projection of the core liquidity metrics; no wildcard projection and
 * no write SQL.
 */
@Repository
@ConditionalOnProperty(name = "features.stresstest.enabled", havingValue = "true", matchIfMissing = true)
public class LiquidityRiskRepository {

    public static final String TABLE = "tag_ptl_liquidity_risk";

    public static final List<String> COLUMNS = List.of(
            "PORT_ID", "VALID_DATE", "CASH_MV", "CASH_RATIO",
            "TB_MV_1Y", "TB_RATIO_1Y", "CBB_MV_1Y", "CBB_RATIO_1Y", "PFB_MV_1Y", "PFB_RATIO_1Y",
            "CASH_TCPBOND_MV", "CASH_TCPBOND_RATIO", "CASH_TCPBOND_OTHER_MV_5D",
            "CASH_TCPBOND_OTHER_RATIO_5D", "REPO_MV_7D", "REPO_RATIO_7D",
            "DEPOSIT_MV_7D", "DEPOSIT_RATIO_7D", "DEPOSIT_RECEIPT_MV", "DEPOSIT_RECEIPT_RATIO",
            "ASSET_MV_7D", "ASSET_RATIO_7D", "LEVER_RATIO", "AVG_REMAIN_MATURITY",
            "AVG_REMAIN_DURAION", "INVESTER_RATIO_TOP10", "INVESTER_RATIO_TOP1",
            "NET_RED_PERCENT", "NET_RED_10PER", "NET_RED_HIS_MAX",
            "LIMIT_LIQUIDITY_MV", "LIMIT_LIQUIDITY_RATIO", "LIMIT_LIQUIDITY_MV_NEW",
            "OOBJJGJ_RATIO", "OFOLC_RATIO", "ZHG_RATIO", "YFKX_RATIO",
            "PENETRATE_CLASS", "RDPT_PRPN", "HST_MAX_RDPT_PRPN",
            "CREATE_USER", "CREATE_TIME", "UPDATE_USER", "UPDATE_TIME", "CREATE_DEPT", "INPUT_TYPE");

    private static final String SELECT_COLUMNS = String.join(", ", COLUMNS);

    private final JdbcTemplate ckJdbc;

    public LiquidityRiskRepository(@Qualifier("clickHouseJdbcTemplate") JdbcTemplate ckJdbc) {
        this.ckJdbc = ckJdbc;
    }

    public long count(String portId, LocalDate bizDate, String penetrateClass) {
        List<Object> args = new ArrayList<>();
        String where = buildWhere(portId, bizDate, penetrateClass, args);
        Long total = ckJdbc.queryForObject(
                "SELECT COUNT(*) FROM " + TABLE + where, Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public List<Map<String, Object>> findPage(String portId, LocalDate bizDate, String penetrateClass,
                                              int offset, int limit) {
        List<Object> args = new ArrayList<>();
        String where = buildWhere(portId, bizDate, penetrateClass, args);
        String sql = "SELECT " + SELECT_COLUMNS + " FROM " + TABLE + where
                + " ORDER BY VALID_DATE DESC, PORT_ID, PENETRATE_CLASS LIMIT ? OFFSET ?";
        args.add(limit);
        args.add(offset);
        return List.copyOf(ckJdbc.query(sql,
                (rs, rowNum) -> readRow(rs), args.toArray()));
    }

    private static String buildWhere(String portId, LocalDate bizDate, String penetrateClass,
                                     List<Object> args) {
        StringBuilder where = new StringBuilder(" WHERE _sign = 1");
        if (portId != null && !portId.isBlank()) {
            where.append(" AND PORT_ID = ?");
            args.add(portId.trim());
        }
        if (bizDate != null) {
            where.append(" AND VALID_DATE = ?");
            args.add(Date.valueOf(bizDate));
        }
        if (penetrateClass != null && !penetrateClass.isBlank()) {
            where.append(" AND PENETRATE_CLASS = ?");
            args.add(penetrateClass.trim());
        }
        return where.toString();
    }

    private static Map<String, Object> readRow(ResultSet rs) throws SQLException {
        Map<String, Object> row = new LinkedHashMap<>();
        ResultSetMetaData meta = rs.getMetaData();
        for (int i = 1; i <= meta.getColumnCount(); i++) {
            String label = meta.getColumnLabel(i);
            row.put(label == null ? "COL_" + i : label.toUpperCase(Locale.ROOT), rs.getObject(i));
        }
        return row;
    }
}
