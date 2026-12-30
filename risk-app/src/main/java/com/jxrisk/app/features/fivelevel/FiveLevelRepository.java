package com.jxrisk.app.features.fivelevel;

import com.jxdatamid.plugin.dialect.clickhouse.ClickHouseCollapseWriter;
import com.jxdatamid.spi.dialect.DataSourceDialectSpi;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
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
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * ClickHouse repository for five-level classification tables:
 * {@code tag_five_classify}, {@code tag_five_classify_his},
 * {@code tag_five_classify_his_temp} and {@code tag_five_risk_log}.
 * Historical column spelling {@code FUND_SORCE} is preserved verbatim.
 */
@Repository
@ConditionalOnProperty(name = "features.fivelevel.enabled", havingValue = "true", matchIfMissing = true)
public class FiveLevelRepository {

    public static final String TABLE_CLASSIFY = "tag_five_classify";
    public static final String TABLE_CLASSIFY_HIS = "tag_five_classify_his";
    public static final String TABLE_CLASSIFY_TEMP = "tag_five_classify_his_temp";
    public static final String TABLE_RISK_LOG = "tag_five_risk_log";
    public static final String NARROW_SUMMARY_TABLE = "ads_fivelevel_summary_daily";

    public static final List<String> CLASSIFY_KEY_COLUMNS = List.of(
            "SEC_ID", "FUND_SORCE", "ACCT_TYPE", "ASSET_MAN_DEPT");
    public static final List<String> HISTORY_KEY_COLUMNS = List.of(
            "SEC_ID", "FUND_SORCE", "ACCT_TYPE", "ASSET_MAN_DEPT", "BATCH_DATE");
    public static final List<String> RISK_LOG_KEY_COLUMNS = List.of("SEC_ID", "COMMENT_TIME");

    private final JdbcTemplate ckJdbc;
    private final ClickHouseCollapseWriter collapseWriter;
    private final boolean narrowViewsEnabled;

    public FiveLevelRepository(@Qualifier("clickHouseJdbcTemplate") JdbcTemplate ckJdbc,
                               @Qualifier("clickHouseCollapseWriter") ClickHouseCollapseWriter collapseWriter) {
        this(ckJdbc, collapseWriter, true);
    }

    @Autowired
    public FiveLevelRepository(@Qualifier("clickHouseJdbcTemplate") JdbcTemplate ckJdbc,
                               @Qualifier("clickHouseCollapseWriter") ClickHouseCollapseWriter collapseWriter,
                               @Value("${platform.clickhouse.narrow-views-enabled:true}")
                               boolean narrowViewsEnabled) {
        this.ckJdbc = ckJdbc;
        this.collapseWriter = collapseWriter;
        this.narrowViewsEnabled = narrowViewsEnabled;
    }

    /**
     * High-frequency five-level daily summary: prefers the narrow pre-aggregated table and
     * falls back to the wide history table when the narrow table is missing or empty.
     */
    public List<Map<String, Object>> findDailySummary(String batchDate, String fundSource) {
        if (narrowViewsEnabled) {
            try {
                List<Map<String, Object>> narrow = queryDailySummary(NARROW_SUMMARY_TABLE, false,
                        batchDate, fundSource);
                if (!narrow.isEmpty()) {
                    return narrow;
                }
            } catch (DataAccessException ex) {
                // degrade to wide history table
            }
        }
        return queryDailySummary(TABLE_CLASSIFY_HIS, true, batchDate, fundSource);
    }

    private List<Map<String, Object>> queryDailySummary(String table, boolean collapsing,
                                                        String batchDate, String fundSource) {
        String aggregate = collapsing
                ? "count(*) AS ASSET_CNT, sum(ifNull(BUS_BALANCE, 0)) AS BALANCE_SUM"
                : "sum(ASSET_CNT) AS ASSET_CNT, sum(BALANCE_SUM) AS BALANCE_SUM";
        StringBuilder inner = new StringBuilder("SELECT BATCH_DATE, FUND_SORCE, "
                + "ifNull(PERIOD_REVIEW_RES, '') AS REVIEW_RES, " + aggregate
                + " FROM " + table + " WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (collapsing) {
            inner.append(" AND _sign = 1");
        }
        if (batchDate != null && !batchDate.isBlank()) {
            inner.append(" AND BATCH_DATE = ?");
            args.add(batchDate.trim());
        }
        if (fundSource != null && !fundSource.isBlank()) {
            inner.append(" AND FUND_SORCE = ?");
            args.add(fundSource.trim());
        }
        inner.append(" GROUP BY BATCH_DATE, FUND_SORCE, REVIEW_RES");
        String sql = "SELECT BATCH_DATE, FUND_SORCE, REVIEW_RES AS PERIOD_REVIEW_RES, "
                + "ASSET_CNT, BALANCE_SUM FROM (" + inner + ") "
                + "ORDER BY BATCH_DATE DESC, FUND_SORCE, PERIOD_REVIEW_RES";
        return List.copyOf(ckJdbc.query(sql, (rs, rowNum) -> readRow(rs), args.toArray()));
    }

    public Map<String, Object> findClassifyRow(String secId, String fundSource,
                                               String acctType, String assetManDept) {
        if (secId == null || secId.isBlank()) {
            return null;
        }
        StringBuilder sql = new StringBuilder("SELECT * FROM " + TABLE_CLASSIFY
                + " WHERE _sign = 1 AND SEC_ID = ?");
        List<Object> args = new ArrayList<>();
        args.add(secId.trim());
        appendIfPresent(sql, args, "FUND_SORCE", fundSource);
        appendIfPresent(sql, args, "ACCT_TYPE", acctType);
        appendIfPresent(sql, args, "ASSET_MAN_DEPT", assetManDept);
        sql.append(" ORDER BY SEC_ID, FUND_SORCE, ACCT_TYPE, ASSET_MAN_DEPT LIMIT 1");
        Map<String, Object> row = ckJdbc.query(sql.toString(),
                rs -> rs.next() ? readRow(rs) : null, args.toArray());
        return row;
    }

    public long countClassify(ClassifyFilter filter) {
        List<Object> args = new ArrayList<>();
        String where = buildClassifyWhere(filter, args);
        Long total = ckJdbc.queryForObject(
                "SELECT COUNT(*) FROM " + TABLE_CLASSIFY + where, Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public List<Map<String, Object>> findClassifyPage(ClassifyFilter filter, int offset, int limit) {
        List<Object> args = new ArrayList<>();
        String where = buildClassifyWhere(filter, args);
        StringBuilder sql = new StringBuilder("SELECT * FROM " + TABLE_CLASSIFY + where
                + " ORDER BY SEC_ID, FUND_SORCE, ACCT_TYPE, ASSET_MAN_DEPT LIMIT ? OFFSET ?");
        args.add(limit);
        args.add(offset);
        return List.copyOf(ckJdbc.query(sql.toString(),
                (rs, rowNum) -> readRow(rs), args.toArray()));
    }

    private static String buildClassifyWhere(ClassifyFilter filter, List<Object> args) {
        StringBuilder where = new StringBuilder(" WHERE _sign = 1");
        if (filter == null) {
            return where.toString();
        }
        appendIfPresent(where, args, "SEC_ID", filter.secId());
        appendIfPresent(where, args, "FUND_SORCE", filter.fundSource());
        appendIfPresent(where, args, "ACCT_TYPE", filter.acctType());
        appendIfPresent(where, args, "ASSET_MAN_DEPT", filter.assetManDept());
        appendIfPresent(where, args, "PERIOD_REVIEW_RES", filter.periodReviewRes());
        appendIfPresent(where, args, "TYPE_STATUS", filter.typeStatus());
        appendIfPresent(where, args, "BATCH_DATE", filter.batchDate());
        return where.toString();
    }

    public void writeClassify(Map<String, Object> row, boolean update) {
        writePlan(TABLE_CLASSIFY, CLASSIFY_KEY_COLUMNS,
                update ? DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPDATE
                        : DataSourceDialectSpi.BatchWritePlan.WriteOperation.INSERT,
                row);
    }

    public void insertHistorySnapshot(String table, Map<String, Object> row) {
        Map<String, Object> payload = new LinkedHashMap<>(row);
        if (TABLE_CLASSIFY_TEMP.equals(table)) {
            payload.remove("CONTRACT_NUM");
        }
        writePlan(table, HISTORY_KEY_COLUMNS,
                DataSourceDialectSpi.BatchWritePlan.WriteOperation.INSERT, payload);
    }

    public boolean existsClassifyBySecId(String secId) {
        if (secId == null || secId.isBlank()) {
            return false;
        }
        Long count = ckJdbc.queryForObject(
                "SELECT COUNT(*) FROM " + TABLE_CLASSIFY + " WHERE _sign = 1 AND SEC_ID = ?",
                Long.class, secId.trim());
        return count != null && count > 0L;
    }

    public long countHistory(HistoryFilter filter) {
        List<Object> args = new ArrayList<>();
        String where = buildHistoryWhere(filter, args);
        Long total = ckJdbc.queryForObject(
                "SELECT COUNT(*) FROM " + TABLE_CLASSIFY_HIS + where, Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public List<Map<String, Object>> findHistoryPage(HistoryFilter filter, int offset, int limit) {
        List<Object> args = new ArrayList<>();
        String where = buildHistoryWhere(filter, args);
        StringBuilder sql = new StringBuilder("SELECT * FROM " + TABLE_CLASSIFY_HIS + where
                + " ORDER BY BATCH_DATE DESC, SEC_ID, FUND_SORCE, ACCT_TYPE, ASSET_MAN_DEPT "
                + "LIMIT ? OFFSET ?");
        args.add(limit);
        args.add(offset);
        return List.copyOf(ckJdbc.query(sql.toString(),
                (rs, rowNum) -> readRow(rs), args.toArray()));
    }

    private static String buildHistoryWhere(HistoryFilter filter, List<Object> args) {
        StringBuilder where = new StringBuilder(" WHERE _sign = 1");
        if (filter == null) {
            return where.toString();
        }
        appendIfPresent(where, args, "SEC_ID", filter.secId());
        appendIfPresent(where, args, "FUND_SORCE", filter.fundSource());
        appendIfPresent(where, args, "ACCT_TYPE", filter.acctType());
        appendIfPresent(where, args, "ASSET_MAN_DEPT", filter.assetManDept());
        appendIfPresent(where, args, "BATCH_DATE", filter.batchDate());
        return where.toString();
    }

    public void insertRiskLog(Map<String, Object> row) {
        writePlan(TABLE_RISK_LOG, RISK_LOG_KEY_COLUMNS,
                DataSourceDialectSpi.BatchWritePlan.WriteOperation.INSERT, row);
    }

    public long countRiskLogs(RiskLogFilter filter) {
        List<Object> args = new ArrayList<>();
        String where = buildRiskLogWhere(filter, args);
        Long total = ckJdbc.queryForObject(
                "SELECT COUNT(*) FROM " + TABLE_RISK_LOG + where, Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public List<Map<String, Object>> findRiskLogPage(RiskLogFilter filter, int offset, int limit) {
        List<Object> args = new ArrayList<>();
        String where = buildRiskLogWhere(filter, args);
        StringBuilder sql = new StringBuilder("SELECT * FROM " + TABLE_RISK_LOG + where
                + " ORDER BY COMMENT_TIME DESC, SEC_ID LIMIT ? OFFSET ?");
        args.add(limit);
        args.add(offset);
        return List.copyOf(ckJdbc.query(sql.toString(),
                (rs, rowNum) -> readRow(rs), args.toArray()));
    }

    private static String buildRiskLogWhere(RiskLogFilter filter, List<Object> args) {
        StringBuilder where = new StringBuilder(" WHERE _sign = 1");
        if (filter == null) {
            return where.toString();
        }
        appendIfPresent(where, args, "SEC_ID", filter.secId());
        appendIfPresent(where, args, "WARN_LEVEL", filter.warnLevel());
        if (filter.startDate() != null) {
            where.append(" AND COMMENT_TIME >= ?");
            args.add(Timestamp.valueOf(filter.startDate().atStartOfDay()));
        }
        if (filter.endDate() != null) {
            where.append(" AND COMMENT_TIME < ?");
            args.add(Timestamp.valueOf(filter.endDate().plusDays(1).atStartOfDay()));
        }
        return where.toString();
    }

    private static void appendIfPresent(StringBuilder sql, List<Object> args,
                                        String column, String value) {
        if (value != null && !value.isBlank()) {
            sql.append(" AND ").append(column).append(" = ?");
            args.add(value.trim());
        }
    }

    private void writePlan(String table, List<String> keyColumns,
                           DataSourceDialectSpi.BatchWritePlan.WriteOperation operation,
                           Map<String, Object> row) {
        Map<String, Object> values = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : row.entrySet()) {
            String key = entry.getKey() == null ? null : entry.getKey().toUpperCase(Locale.ROOT);
            if (key != null && !key.isBlank() && !"_SIGN".equals(key)) {
                values.put(key, entry.getValue());
            }
        }
        List<String> columns = new ArrayList<>(values.keySet());
        DataSourceDialectSpi.BatchWritePlan plan = new DataSourceDialectSpi.BatchWritePlan(
                table, keyColumns, columns, List.of(values), operation, 1, true);
        DataSourceDialectSpi.BatchWriteResult result = collapseWriter.write(plan);
        if (result == null || !result.committed()) {
            throw new PlatformException(ErrorCode.ETL_WRITE_FAILED,
                    "五级分类写入失败(" + table + "): "
                            + (result == null ? "无返回" : result.errorMessage()));
        }
    }

    private static Map<String, Object> readRow(ResultSet rs) throws SQLException {
        ResultSetMetaData meta = rs.getMetaData();
        Map<String, Object> row = new LinkedHashMap<>();
        for (int i = 1; i <= meta.getColumnCount(); i++) {
            String label = meta.getColumnLabel(i);
            String key = label == null ? "COL_" + i : label.toUpperCase(Locale.ROOT);
            row.put(key, rs.getObject(i));
        }
        return row;
    }

    public record ClassifyFilter(
            String secId,
            String fundSource,
            String acctType,
            String assetManDept,
            String periodReviewRes,
            String typeStatus,
            String batchDate) {

        public static ClassifyFilter empty() {
            return new ClassifyFilter(null, null, null, null, null, null, null);
        }
    }

    public record HistoryFilter(
            String secId,
            String fundSource,
            String acctType,
            String assetManDept,
            String batchDate) {

        public static HistoryFilter empty() {
            return new HistoryFilter(null, null, null, null, null);
        }
    }

    public record RiskLogFilter(
            String secId,
            String warnLevel,
            LocalDate startDate,
            LocalDate endDate) {

        public static RiskLogFilter empty() {
            return new RiskLogFilter(null, null, null, null);
        }
    }
}
