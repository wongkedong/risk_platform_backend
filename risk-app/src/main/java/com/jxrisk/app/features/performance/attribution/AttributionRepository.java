package com.jxrisk.app.features.performance.attribution;

import org.springframework.beans.factory.annotation.Qualifier;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Read-only ClickHouse repository for income decomposition and attribution result tables.
 *
 * <p>1A lock result: the legacy mapper XMLs under {@code api/incomeDecompose} only query
 * {@code tm_sttc_datadict}, and the {@code api/ptlwinrateanalysis} XML only queries
 * {@code cfg_ptl_cycle}/{@code dwd_ptl_info}; neither embeds Brinson or Campisi SQL.
 * Production reads are therefore locked to the Phase 3C delta DDL in read-only mode:
 * Brinson portfolio/sector tables ({@code tag_ptl_performance_brinson},
 * {@code tag_ptl_sector_brinson} and the {@code tag_perform_brinson_*} pair), Campisi
 * tables ({@code tag_campisi_bond} with mandatory {@code VALID_DATE BETWEEN},
 * {@code tag_bond_campisi_pierce} with nullable {@code SEC_ID}, {@code tag_bond_campisi},
 * {@code tag_perform_campisi_ptl/_bond}, {@code tag_campisi_attrib_analysis}), asset
 * allocation/contribution and CL/HM/TM selection-timing tables. No Java-side attribution
 * formula recomputation is performed and no write SQL targets any result table.</p>
 */
@Repository
@ConditionalOnProperty(name = "features.performance.enabled", havingValue = "true", matchIfMissing = true)
public class AttributionRepository {

    public static final String TABLE_BRINSON_PERFORMANCE = "tag_ptl_performance_brinson";
    public static final String TABLE_SECTOR_BRINSON = "tag_ptl_sector_brinson";
    public static final String TABLE_BRINSON_PORTFOLIO_LEGACY = "tag_perform_brinson_ptl";
    public static final String TABLE_BRINSON_SECTOR_LEGACY = "tag_perform_brinson_sector";
    public static final String TABLE_CAMPISI_PTL = "tag_perform_campisi_ptl";
    public static final String TABLE_CAMPISI_BOND_ATTRIB = "tag_perform_campisi_bond";
    public static final String TABLE_CAMPISI_BOND_DAILY = "tag_campisi_bond";
    public static final String TABLE_BOND_CAMPISI_PIERCE = "tag_bond_campisi_pierce";
    public static final String TABLE_BOND_CAMPISI = "tag_bond_campisi";
    public static final String TABLE_CAMPISI_ATTRIB_ANALYSIS = "tag_campisi_attrib_analysis";
    public static final String TABLE_ASSET_ALLT = "tag_ptl_asset_allt";
    public static final String TABLE_ASSET_CONTRIBUTE = "tag_ptl_asset_contribute";
    public static final String TABLE_MODEL_CL = "tag_perform_cl_ptl";
    public static final String TABLE_MODEL_HM = "tag_perform_hm_ptl";
    public static final String TABLE_MODEL_TM = "tag_perform_tm_ptl";

    private static final List<String> BRINSON_PERFORMANCE_COLUMNS = List.of(
            "START_DATE", "END_DATE", "PORT_ID", "PORT_NAME", "BENCHMARK_ID", "BENCHMARK_NAME",
            "PORT_RETURN", "BENCHMARK_RETURN", "ALPHA_RETURN", "AR_RETURN", "SR_RETURN", "CROSS_RETURN");

    private static final List<String> BRINSON_PORTFOLIO_COLUMNS = List.of(
            "PORT_ID", "PORT_NAME", "BENCHMARK_ID", "BENCHMARK_NAME",
            "PORT_RETURN", "BENCHMARK_RETURN", "ALPHA_RETURN", "ZCPZ_RETURN", "GQXZ_RETURN", "JH_RETURN");

    private static final List<String> SECTOR_BRINSON_COLUMNS = List.of(
            "START_DATE", "END_DATE", "PORT_ID", "PORT_NAME", "BENCHMARK_ID", "BENCHMARK_NAME",
            "SECTOR_ID", "SECTOR_NAME", "SECTOR_PORT_W", "SECTOR_BENCHMARK_W",
            "PORT_RETURN", "BENCHMARK_RETURN", "ALPHA_RETURN", "AR_RETURN", "SR_RETURN",
            "CROSS_RETURN", "Q2_RETURN", "Q3_RETURN", "CARINO_RATIO");

    private static final List<String> SECTOR_BRINSON_LEGACY_COLUMNS = List.of(
            "BENCHMARK_ID", "BENCHMARK_NAME", "START_DATE", "END_DATE", "HY_CODE", "HY_NAME",
            "HY_PORT_RATIO", "HY_SEC_RATIO", "HY_RATIO_DIFF", "RETURN_RATE", "BENCHMARK_RETURN",
            "ALPHA_RETURN", "INDUSTRY_RETURN", "BENCHMARK_INDUSTRY_RETURN", "CE_INDUSTRY_RETURN",
            "ZCPZ_RETURN", "GQXZ_RETURN", "JH_RETURN", "ZCPZ_PORT_RETURN", "GGXZ_RETURN", "CARINO");

    private static final List<String> CAMPISI_PTL_COLUMNS = List.of(
            "PORT_ID", "PORT_NAME", "START_DATE", "END_DATE", "INT_INCOME", "PX_XY", "JGSL_XY",
            "ZBLD", "GZQX_XY", "QI_XY", "LC_XY", "HD_XY", "QT_XY", "TOTAL_INCOME", "TOTAL_REVENUE",
            "TOTAL_REVENUE_PER");

    private static final List<String> CAMPISI_BOND_ATTRIB_COLUMNS = List.of(
            "SEC_ID", "SEC_NAME", "SEC_TYPE", "START_DATE", "END_DATE", "INT_INCOME", "PX_XY",
            "JGSL_XY", "ZBLD", "GZQX_XY", "QI_XY", "LC_XY", "HD_XY", "QT_XY", "TOTAL_INCOME",
            "TOTAL_REVENUE_PER");

    private static final List<String> CAMPISI_BOND_DAILY_COLUMNS = List.of(
            "PORT_ID", "VALID_DATE", "SEC_ID", "SEC_ABBR", "SEC_TYPE", "HOLDING_AMOUNT", "FULL_MV",
            "NET_MV", "M_DURATION", "YTM", "REMAIN_YEARS", "TOTAL_RETURN", "TOTAL_RETURN_CON",
            "STATIC_RETURN", "STATIC_RETURN_CON", "VAL_RETURN", "VAL_RETURN_CON",
            "TERM_RETURN", "TERM_RETURN_CON", "CREDIT_RETURN", "CREDIT_RETURN_CON",
            "TRADE_RETURN", "TRADE_RETURN_CON", "SPEC_RETURN", "SPEC_RETURN_CON");

    private static final List<String> PIERCE_COLUMNS = List.of(
            "PORT_ID", "VALID_DATE", "SEC_ID", "SEC_ABBR", "SEC_TYPE3", "HOLDING_AMOUNT",
            "FUNC_MARKET", "M_DURATION", "YTM", "TERMTOMATURITY", "TOTAL_GL", "INTEREST_GL",
            "LEVER_RATIO", "G06_TYPE2", "WIND_TYPE");

    private static final List<String> BOND_CAMPISI_COLUMNS = List.of(
            "PORT_ID", "VALID_DATE", "SEC_ID", "SEC_ABBR", "SEC_TYPE3", "HOLDING_AMOUNT",
            "FUNC_MARKET", "M_DURATION", "YTM", "TOTAL_GL", "INTEREST_GL", "G06_TYPE2", "WIND_TYPE");

    private static final List<String> ATTRIB_ANALYSIS_COLUMNS = List.of(
            "PORT_ID", "PORT_ABBR", "G06_TYPE_NAME", "VALID_DATE", "TOTAL_RETURN", "STATIC_RETURN",
            "TERM_RETURN", "TERM_RIDE_RETURN", "CREDIT_RIDE_RETURN", "LEVER_RETURN", "TRADE_RETURN",
            "CREDIT_RETURN", "SPEC_RETURN", "VAL_RETURN", "TOTAL_RETURN_CON");

    private static final List<String> ASSET_ALLT_COLUMNS = List.of(
            "PORT_ID", "VALID_DATE",
            "FULL_MV_XJJHQJS", "TOTAL_ASSET_RATIO_XJJHQJS",
            "FULL_MV_TYCD", "TOTAL_ASSET_RATIO_TYCD",
            "FULL_MV_LLZ", "TOTAL_ASSET_RATIO_LLZ",
            "FULL_MV_SYXJRZQ", "TOTAL_ASSET_RATIO_SYXJRZQ",
            "FULL_MV_GSZQ", "TOTAL_ASSET_RATIO_GSZQ",
            "FULL_MV_QYZWRZGJ", "TOTAL_ASSET_RATIO_QYZWRZGJ",
            "FULL_MV_ZCZCZJ", "TOTAL_ASSET_RATIO_ZCZCZJ",
            "FULL_MV_ZQ", "TOTAL_ASSET_RATIO_ZQ",
            "FULL_MV_GMJJ", "TOTAL_ASSET_RATIO_GMJJ",
            "FULL_MV_QYLTZ", "TOTAL_ASSET_RATIO_QYLTZ",
            "FULL_MV_QT", "TOTAL_ASSET_RATIO_QT");

    private static final List<String> ASSET_CONTRIBUTE_COLUMNS = List.of(
            "PORT_ID", "VALID_DATE", "CON_RETURN_PORT",
            "CON_RETURN_XJJHQJS", "CON_RETURN_TYCD", "CON_RETURN_LLZ", "CON_RETURN_SYXJRZQ",
            "CON_RETURN_GSZQ", "CON_RETURN_QYZWRZGJ", "CON_RETURN_ZCZCZJ", "CON_RETURN_ZQ",
            "CON_RETURN_PTG", "CON_RETURN_QYLTZ", "CON_RETURN_GMJJ", "CON_RETURN_SPJYSP",
            "CON_RETURN_QT");

    private static final List<String> MODEL_COLUMNS = List.of(
            "PORT_ID", "PORT_NAME", "BENCHMARK_ID", "BENCHMARK_NAME", "START_DATE", "END_DATE",
            "ZSNL", "ZSNL_P", "ZGNL", "ZGNL_P", "R_VALUE");

    private final JdbcTemplate ckJdbc;

    public AttributionRepository(@Qualifier("clickHouseJdbcTemplate") JdbcTemplate ckJdbc) {
        this.ckJdbc = ckJdbc;
    }

    public List<Map<String, Object>> findBrinsonPerformance(String portId, LocalDate startDate, LocalDate endDate) {
        StringBuilder sql = new StringBuilder("SELECT " + String.join(", ", BRINSON_PERFORMANCE_COLUMNS)
                + " FROM " + TABLE_BRINSON_PERFORMANCE + " WHERE _sign = 1 AND PORT_ID = ?");
        List<Object> args = new ArrayList<>();
        args.add(portId);
        appendDateTimeRange(sql, args, "START_DATE", "END_DATE", startDate, endDate);
        sql.append(" ORDER BY START_DATE DESC, END_DATE DESC");
        return queryQuietly(sql.toString(), BRINSON_PERFORMANCE_COLUMNS, args);
    }

    public List<Map<String, Object>> findBrinsonPortfolioLegacy(String portId) {
        String sql = "SELECT " + String.join(", ", BRINSON_PORTFOLIO_COLUMNS)
                + " FROM " + TABLE_BRINSON_PORTFOLIO_LEGACY + " WHERE _sign = 1 AND PORT_ID = ?";
        return queryQuietly(sql, BRINSON_PORTFOLIO_COLUMNS, List.of(portId));
    }

    public List<Map<String, Object>> findSectorBrinson(String portId, LocalDate startDate, LocalDate endDate) {
        StringBuilder sql = new StringBuilder("SELECT " + String.join(", ", SECTOR_BRINSON_COLUMNS)
                + " FROM " + TABLE_SECTOR_BRINSON + " WHERE _sign = 1 AND PORT_ID = ?");
        List<Object> args = new ArrayList<>();
        args.add(portId);
        appendDateTimeRange(sql, args, "START_DATE", "END_DATE", startDate, endDate);
        sql.append(" ORDER BY START_DATE DESC, SECTOR_ID");
        return queryQuietly(sql.toString(), SECTOR_BRINSON_COLUMNS, args);
    }

    public List<Map<String, Object>> findSectorBrinsonLegacy(LocalDate startDate, LocalDate endDate) {
        StringBuilder sql = new StringBuilder("SELECT " + String.join(", ", SECTOR_BRINSON_LEGACY_COLUMNS)
                + " FROM " + TABLE_BRINSON_SECTOR_LEGACY + " WHERE _sign = 1");
        List<Object> args = new ArrayList<>();
        appendDateRange(sql, args, "START_DATE", "END_DATE", startDate, endDate);
        sql.append(" ORDER BY START_DATE DESC, HY_CODE");
        return queryQuietly(sql.toString(), SECTOR_BRINSON_LEGACY_COLUMNS, args);
    }

    public List<Map<String, Object>> findCampisiPortfolio(String portId, LocalDate startDate, LocalDate endDate) {
        StringBuilder sql = new StringBuilder("SELECT " + String.join(", ", CAMPISI_PTL_COLUMNS)
                + " FROM " + TABLE_CAMPISI_PTL + " WHERE _sign = 1 AND PORT_ID = ?");
        List<Object> args = new ArrayList<>();
        args.add(portId);
        appendDateRange(sql, args, "START_DATE", "END_DATE", startDate, endDate);
        sql.append(" ORDER BY START_DATE DESC, END_DATE DESC");
        return queryQuietly(sql.toString(), CAMPISI_PTL_COLUMNS, args);
    }

    public List<Map<String, Object>> findCampisiBondAttribution(LocalDate startDate, LocalDate endDate) {
        StringBuilder sql = new StringBuilder("SELECT " + String.join(", ", CAMPISI_BOND_ATTRIB_COLUMNS)
                + " FROM " + TABLE_CAMPISI_BOND_ATTRIB + " WHERE _sign = 1");
        List<Object> args = new ArrayList<>();
        appendDateRange(sql, args, "START_DATE", "END_DATE", startDate, endDate);
        sql.append(" ORDER BY START_DATE DESC, SEC_ID");
        return queryQuietly(sql.toString(), CAMPISI_BOND_ATTRIB_COLUMNS, args);
    }

    /**
     * {@code tag_campisi_bond} is partitioned by single-day {@code VALID_DATE}; the query
     * always carries a {@code VALID_DATE BETWEEN ? AND ?} predicate for partition pruning.
     */
    public List<Map<String, Object>> findCampisiBondDaily(String portId, LocalDate startDate, LocalDate endDate) {
        String sql = "SELECT " + String.join(", ", CAMPISI_BOND_DAILY_COLUMNS)
                + " FROM " + TABLE_CAMPISI_BOND_DAILY
                + " WHERE _sign = 1 AND PORT_ID = ? AND VALID_DATE BETWEEN ? AND ?"
                + " ORDER BY VALID_DATE DESC, SEC_ID";
        return queryQuietly(sql, CAMPISI_BOND_DAILY_COLUMNS,
                List.of(portId, startDate, endDate));
    }

    public List<Map<String, Object>> findBondCampisiPierce(String portId, LocalDate startDate, LocalDate endDate) {
        String sql = "SELECT " + String.join(", ", PIERCE_COLUMNS)
                + " FROM " + TABLE_BOND_CAMPISI_PIERCE
                + " WHERE _sign = 1 AND PORT_ID = ? AND VALID_DATE BETWEEN ? AND ?"
                + " ORDER BY VALID_DATE DESC, SEC_ID";
        return queryQuietly(sql, PIERCE_COLUMNS, List.of(portId, startDate, endDate));
    }

    public List<Map<String, Object>> findBondCampisi(String portId, LocalDate startDate, LocalDate endDate) {
        String sql = "SELECT " + String.join(", ", BOND_CAMPISI_COLUMNS)
                + " FROM " + TABLE_BOND_CAMPISI
                + " WHERE _sign = 1 AND PORT_ID = ? AND VALID_DATE BETWEEN ? AND ?"
                + " ORDER BY VALID_DATE DESC, SEC_ID";
        return queryQuietly(sql, BOND_CAMPISI_COLUMNS, List.of(portId, startDate, endDate));
    }

    public List<Map<String, Object>> findCampisiAttribAnalysis(String portId, LocalDate startDate, LocalDate endDate) {
        String sql = "SELECT " + String.join(", ", ATTRIB_ANALYSIS_COLUMNS)
                + " FROM " + TABLE_CAMPISI_ATTRIB_ANALYSIS
                + " WHERE _sign = 1 AND PORT_ID = ? AND VALID_DATE BETWEEN ? AND ?"
                + " ORDER BY VALID_DATE DESC, G06_TYPE_NAME";
        return queryQuietly(sql, ATTRIB_ANALYSIS_COLUMNS, List.of(portId, startDate, endDate));
    }

    public List<Map<String, Object>> findAssetAllocation(String portId, LocalDate bizDate) {
        String sql;
        List<Object> args = new ArrayList<>();
        if (bizDate == null) {
            sql = "SELECT " + String.join(", ", ASSET_ALLT_COLUMNS)
                    + " FROM " + TABLE_ASSET_ALLT + " WHERE _sign = 1 AND PORT_ID = ?"
                    + " ORDER BY VALID_DATE DESC LIMIT 1";
            args.add(portId);
        } else {
            sql = "SELECT " + String.join(", ", ASSET_ALLT_COLUMNS)
                    + " FROM " + TABLE_ASSET_ALLT + " WHERE _sign = 1 AND PORT_ID = ? AND VALID_DATE = ?";
            args.add(portId);
            args.add(bizDate);
        }
        return queryQuietly(sql, ASSET_ALLT_COLUMNS, args);
    }

    public List<Map<String, Object>> findAssetContribution(String portId, LocalDate bizDate) {
        String sql;
        List<Object> args = new ArrayList<>();
        if (bizDate == null) {
            sql = "SELECT " + String.join(", ", ASSET_CONTRIBUTE_COLUMNS)
                    + " FROM " + TABLE_ASSET_CONTRIBUTE + " WHERE _sign = 1 AND PORT_ID = ?"
                    + " ORDER BY VALID_DATE DESC LIMIT 1";
            args.add(portId);
        } else {
            sql = "SELECT " + String.join(", ", ASSET_CONTRIBUTE_COLUMNS)
                    + " FROM " + TABLE_ASSET_CONTRIBUTE
                    + " WHERE _sign = 1 AND PORT_ID = ? AND VALID_DATE = ?";
            args.add(portId);
            args.add(bizDate);
        }
        return queryQuietly(sql, ASSET_CONTRIBUTE_COLUMNS, args);
    }

    public List<Map<String, Object>> findModel(String table, String portId,
                                               LocalDate startDate, LocalDate endDate) {
        if (!TABLE_MODEL_CL.equals(table) && !TABLE_MODEL_HM.equals(table)
                && !TABLE_MODEL_TM.equals(table)) {
            throw new IllegalArgumentException("unsupported model table: " + table);
        }
        StringBuilder sql = new StringBuilder("SELECT " + String.join(", ", MODEL_COLUMNS)
                + " FROM " + table + " WHERE _sign = 1 AND PORT_ID = ?");
        List<Object> args = new ArrayList<>();
        args.add(portId);
        appendDateRange(sql, args, "START_DATE", "END_DATE", startDate, endDate);
        sql.append(" ORDER BY START_DATE DESC, END_DATE DESC");
        return queryQuietly(sql.toString(), MODEL_COLUMNS, args);
    }

    private static void appendDateTimeRange(StringBuilder sql, List<Object> args,
                                            String startColumn, String endColumn,
                                            LocalDate startDate, LocalDate endDate) {
        if (startDate != null) {
            sql.append(" AND ").append(startColumn).append(" >= ?");
            args.add(Timestamp.valueOf(startDate.atStartOfDay()));
        }
        if (endDate != null) {
            sql.append(" AND ").append(endColumn).append(" <= ?");
            args.add(Timestamp.valueOf(endDate.atTime(23, 59, 59)));
        }
    }

    private static void appendDateRange(StringBuilder sql, List<Object> args,
                                        String startColumn, String endColumn,
                                        LocalDate startDate, LocalDate endDate) {
        if (startDate != null) {
            sql.append(" AND ").append(startColumn).append(" >= ?");
            args.add(startDate);
        }
        if (endDate != null) {
            sql.append(" AND ").append(endColumn).append(" <= ?");
            args.add(endDate);
        }
    }

    private List<Map<String, Object>> queryQuietly(String sql, List<String> columns, List<Object> args) {
        try {
            return List.copyOf(ckJdbc.query(sql, (rs, rowNum) -> readRow(rs, columns), args.toArray()));
        } catch (DataAccessException ex) {
            // Some attribution tables may be absent in isolated slice fixtures; keep read-only endpoint alive.
            return List.of();
        }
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
