package com.jxrisk.app.features.threelist;

import com.jxdatamid.plugin.dialect.clickhouse.ClickHouseCollapseWriter;
import com.jxdatamid.spi.dialect.DataSourceDialectSpi;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Date;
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
 * ClickHouse repository for the three-list slice. All tables live in ClickHouse
 * ({@code chdb}); historical column spellings such as {@code CUSTER_NAME} and
 * {@code LAST_PERIOD_BANLANCE} are preserved verbatim.
 */
@Repository
@ConditionalOnProperty(name = "features.threelist.enabled", havingValue = "true", matchIfMissing = true)
public class ThreeListRepository {

    public static final String TABLE_SUMMARY = "tag_three_summary";
    public static final String TABLE_LIST = "tag_three_list";
    public static final String TABLE_BATCH = "tag_three_batch";
    public static final String TABLE_DEPARTMENT_LEAD = "tag_three_department_lead";
    public static final String TABLE_RISK_LOG = "tag_three_risk_log";

    public static final List<String> SUMMARY_KEY_COLUMNS = List.of("CUSTOMER_ID", "BATCH");
    public static final List<String> LIST_KEY_COLUMNS = List.of("CUSTOMER_ID", "SEC_ID", "BATCH");
    public static final List<String> BATCH_KEY_COLUMNS = List.of("IS_VALID");
    public static final List<String> DEPARTMENT_LEAD_KEY_COLUMNS = List.of("DEPT_ID");
    public static final List<String> RISK_LOG_KEY_COLUMNS = List.of("SEC_ID", "CUSTOMER_ID", "COMMENT_TIME");

    private final JdbcTemplate ckJdbc;
    private final ClickHouseCollapseWriter collapseWriter;

    public ThreeListRepository(@Qualifier("clickHouseJdbcTemplate") JdbcTemplate ckJdbc,
                               @Qualifier("clickHouseCollapseWriter") ClickHouseCollapseWriter collapseWriter) {
        this.ckJdbc = ckJdbc;
        this.collapseWriter = collapseWriter;
    }

    // ------------------------------------------------------------------ summary

    public Map<String, Object> findSummaryRow(String customerId, LocalDate batch) {
        if (isBlank(customerId) || batch == null) {
            return null;
        }
        StringBuilder sql = new StringBuilder("SELECT * FROM " + TABLE_SUMMARY
                + " WHERE _sign = 1 AND CUSTOMER_ID = ? AND BATCH = ?");
        return ckJdbc.query(sql.toString(),
                rs -> rs.next() ? readRow(rs) : null,
                customerId.trim(), Date.valueOf(batch));
    }

    public long countSummary(SummaryFilter filter) {
        List<Object> args = new ArrayList<>();
        String where = buildSummaryWhere(filter, args);
        Long total = ckJdbc.queryForObject(
                "SELECT COUNT(*) FROM " + TABLE_SUMMARY + where, Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public List<Map<String, Object>> findSummaryPage(SummaryFilter filter, int offset, int limit) {
        List<Object> args = new ArrayList<>();
        String where = buildSummaryWhere(filter, args);
        StringBuilder sql = new StringBuilder("SELECT * FROM " + TABLE_SUMMARY + where
                + " ORDER BY BATCH DESC, CUSTOMER_ID LIMIT ? OFFSET ?");
        args.add(limit);
        args.add(offset);
        return List.copyOf(ckJdbc.query(sql.toString(), (rs, rowNum) -> readRow(rs), args.toArray()));
    }

    private static String buildSummaryWhere(SummaryFilter filter, List<Object> args) {
        StringBuilder where = new StringBuilder(" WHERE _sign = 1");
        if (filter == null) {
            return where.toString();
        }
        appendIfPresent(where, args, "CUSTOMER_ID", filter.customerId());
        if (filter.batch() != null) {
            where.append(" AND BATCH = ?");
            args.add(Date.valueOf(filter.batch()));
        }
        appendIfPresent(where, args, "RISK_LEVEL", filter.riskLevel());
        if (notBlank(filter.custerName())) {
            where.append(" AND CUSTER_NAME LIKE ?");
            args.add("%" + filter.custerName().trim() + "%");
        }
        if (notBlank(filter.keyword())) {
            where.append(" AND (CUSTOMER_ID LIKE ? OR CUSTER_NAME LIKE ?)");
            String like = "%" + filter.keyword().trim() + "%";
            args.add(like);
            args.add(like);
        }
        appendIfPresent(where, args, "IS_SUBMIT", filter.isSubmit());
        return where.toString();
    }

    public void writeSummary(Map<String, Object> row, boolean update) {
        writePlan(TABLE_SUMMARY, SUMMARY_KEY_COLUMNS,
                update ? DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPDATE
                        : DataSourceDialectSpi.BatchWritePlan.WriteOperation.INSERT,
                row);
    }

    // ------------------------------------------------------------------ list items

    public Map<String, Object> findItemRow(String customerId, String secId, LocalDate batch) {
        if (isBlank(customerId) || isBlank(secId) || batch == null) {
            return null;
        }
        String sql = "SELECT * FROM " + TABLE_LIST
                + " WHERE _sign = 1 AND CUSTOMER_ID = ? AND SEC_ID = ? AND BATCH = ? LIMIT 1";
        return ckJdbc.query(sql, rs -> rs.next() ? readRow(rs) : null,
                customerId.trim(), secId.trim(), Date.valueOf(batch));
    }

    public long countItems(ItemFilter filter) {
        List<Object> args = new ArrayList<>();
        String where = buildItemWhere(filter, args);
        Long total = ckJdbc.queryForObject(
                "SELECT COUNT(*) FROM " + TABLE_LIST + where, Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public List<Map<String, Object>> findItemPage(ItemFilter filter, int offset, int limit) {
        List<Object> args = new ArrayList<>();
        String where = buildItemWhere(filter, args);
        StringBuilder sql = new StringBuilder("SELECT * FROM " + TABLE_LIST + where
                + " ORDER BY BATCH DESC, CUSTOMER_ID, SEC_ID LIMIT ? OFFSET ?");
        args.add(limit);
        args.add(offset);
        return List.copyOf(ckJdbc.query(sql.toString(), (rs, rowNum) -> readRow(rs), args.toArray()));
    }

    private static String buildItemWhere(ItemFilter filter, List<Object> args) {
        StringBuilder where = new StringBuilder(" WHERE _sign = 1");
        if (filter == null) {
            return where.toString();
        }
        appendIfPresent(where, args, "CUSTOMER_ID", filter.customerId());
        appendIfPresent(where, args, "SEC_ID", filter.secId());
        if (filter.batch() != null) {
            where.append(" AND BATCH = ?");
            args.add(Date.valueOf(filter.batch()));
        }
        appendIfPresent(where, args, "MARKET_ID", filter.marketId());
        appendIfPresent(where, args, "RISK_CLASS", filter.riskClass());
        if (notBlank(filter.custerName())) {
            where.append(" AND CUSTER_NAME LIKE ?");
            args.add("%" + filter.custerName().trim() + "%");
        }
        if (notBlank(filter.keyword())) {
            where.append(" AND (CUSTOMER_ID LIKE ? OR SEC_ID LIKE ? OR CUSTER_NAME LIKE ?)");
            String like = "%" + filter.keyword().trim() + "%";
            args.add(like);
            args.add(like);
            args.add(like);
        }
        appendIfPresent(where, args, "IS_SUBMIT", filter.isSubmit());
        return where.toString();
    }

    public void writeItem(Map<String, Object> row, boolean update) {
        writePlan(TABLE_LIST, LIST_KEY_COLUMNS,
                update ? DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPDATE
                        : DataSourceDialectSpi.BatchWritePlan.WriteOperation.INSERT,
                row);
    }

    public boolean existsListItemBySecId(String secId) {
        if (isBlank(secId)) {
            return false;
        }
        Long count = ckJdbc.queryForObject(
                "SELECT COUNT(*) FROM " + TABLE_LIST + " WHERE _sign = 1 AND SEC_ID = ?",
                Long.class, secId.trim());
        return count != null && count > 0L;
    }

    // ------------------------------------------------------------------ batches

    public Map<String, Object> findActiveBatch() {
        String sql = "SELECT * FROM " + TABLE_BATCH + " WHERE _sign = 1 AND IS_VALID = '1' "
                + "ORDER BY BATCH DESC LIMIT 1";
        return ckJdbc.query(sql, rs -> rs.next() ? readRow(rs) : null);
    }

    public Map<String, Object> findBatch(LocalDate batch) {
        if (batch == null) {
            return null;
        }
        String sql = "SELECT * FROM " + TABLE_BATCH + " WHERE _sign = 1 AND BATCH = ? "
                + "ORDER BY IS_VALID DESC LIMIT 1";
        return ckJdbc.query(sql, rs -> rs.next() ? readRow(rs) : null, Date.valueOf(batch));
    }

    public long countBatches(BatchFilter filter) {
        List<Object> args = new ArrayList<>();
        String where = buildBatchWhere(filter, args);
        Long total = ckJdbc.queryForObject(
                "SELECT COUNT(*) FROM " + TABLE_BATCH + where, Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public List<Map<String, Object>> findBatchPage(BatchFilter filter, int offset, int limit) {
        List<Object> args = new ArrayList<>();
        String where = buildBatchWhere(filter, args);
        StringBuilder sql = new StringBuilder("SELECT * FROM " + TABLE_BATCH + where
                + " ORDER BY BATCH DESC, IS_VALID DESC LIMIT ? OFFSET ?");
        args.add(limit);
        args.add(offset);
        return List.copyOf(ckJdbc.query(sql.toString(), (rs, rowNum) -> readRow(rs), args.toArray()));
    }

    private static String buildBatchWhere(BatchFilter filter, List<Object> args) {
        StringBuilder where = new StringBuilder(" WHERE _sign = 1");
        if (filter == null) {
            return where.toString();
        }
        appendIfPresent(where, args, "IS_VALID", filter.isValid());
        if (filter.batch() != null) {
            where.append(" AND BATCH = ?");
            args.add(Date.valueOf(filter.batch()));
        }
        return where.toString();
    }

    public void insertBatch(Map<String, Object> row) {
        writePlan(TABLE_BATCH, BATCH_KEY_COLUMNS,
                DataSourceDialectSpi.BatchWritePlan.WriteOperation.INSERT, row);
    }

    /**
     * Collapsing write for {@code tag_three_batch}. {@code IS_VALID} is the ordering key,
     * so activating a new batch replaces the row with {@code IS_VALID = '1'} through an
     * UPDATE plan that folds the previous active record and inserts the new one.
     */
    public void upsertBatch(Map<String, Object> row) {
        writePlan(TABLE_BATCH, BATCH_KEY_COLUMNS,
                DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPDATE, row);
    }

    // ------------------------------------------------------------------ department leads

    public Map<String, Object> findDepartmentLead(String deptId) {
        if (isBlank(deptId)) {
            return null;
        }
        String sql = "SELECT * FROM " + TABLE_DEPARTMENT_LEAD
                + " WHERE _sign = 1 AND DEPT_ID = ? ORDER BY CREATE_TIME DESC LIMIT 1";
        return ckJdbc.query(sql, rs -> rs.next() ? readRow(rs) : null, deptId.trim());
    }

    public long countDepartmentLeads(DepartmentLeadFilter filter) {
        List<Object> args = new ArrayList<>();
        String where = buildDepartmentLeadWhere(filter, args);
        Long total = ckJdbc.queryForObject(
                "SELECT COUNT(*) FROM " + TABLE_DEPARTMENT_LEAD + where, Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public List<Map<String, Object>> findDepartmentLeadPage(DepartmentLeadFilter filter,
                                                            int offset, int limit) {
        List<Object> args = new ArrayList<>();
        String where = buildDepartmentLeadWhere(filter, args);
        StringBuilder sql = new StringBuilder("SELECT * FROM " + TABLE_DEPARTMENT_LEAD + where
                + " ORDER BY DEPT_ID LIMIT ? OFFSET ?");
        args.add(limit);
        args.add(offset);
        return List.copyOf(ckJdbc.query(sql.toString(), (rs, rowNum) -> readRow(rs), args.toArray()));
    }

    private static String buildDepartmentLeadWhere(DepartmentLeadFilter filter, List<Object> args) {
        StringBuilder where = new StringBuilder(" WHERE _sign = 1");
        if (filter == null) {
            return where.toString();
        }
        appendIfPresent(where, args, "DEPT_ID", filter.deptId());
        if (notBlank(filter.keyword())) {
            where.append(" AND (DEPT_ID LIKE ? OR RESP_PERSON LIKE ? OR MANAGEMENT_PERSON LIKE ? "
                    + "OR LEAD_PERSON LIKE ?)");
            String like = "%" + filter.keyword().trim() + "%";
            args.add(like);
            args.add(like);
            args.add(like);
            args.add(like);
        }
        return where.toString();
    }

    public void writeDepartmentLead(Map<String, Object> row, boolean update) {
        writePlan(TABLE_DEPARTMENT_LEAD, DEPARTMENT_LEAD_KEY_COLUMNS,
                update ? DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPDATE
                        : DataSourceDialectSpi.BatchWritePlan.WriteOperation.INSERT,
                row);
    }

    // ------------------------------------------------------------------ risk logs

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
                + " ORDER BY COMMENT_TIME DESC, SEC_ID, CUSTOMER_ID LIMIT ? OFFSET ?");
        args.add(limit);
        args.add(offset);
        return List.copyOf(ckJdbc.query(sql.toString(), (rs, rowNum) -> readRow(rs), args.toArray()));
    }

    private static String buildRiskLogWhere(RiskLogFilter filter, List<Object> args) {
        StringBuilder where = new StringBuilder(" WHERE _sign = 1");
        if (filter == null) {
            return where.toString();
        }
        appendIfPresent(where, args, "SEC_ID", filter.secId());
        appendIfPresent(where, args, "CUSTOMER_ID", filter.customerId());
        appendIfPresent(where, args, "RISK_TYPE", filter.riskType());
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

    // ------------------------------------------------------------------ shared

    private static void appendIfPresent(StringBuilder sql, List<Object> args,
                                        String column, String value) {
        if (notBlank(value)) {
            sql.append(" AND ").append(column).append(" = ?");
            args.add(value.trim());
        }
    }

    private void writePlan(String table, List<String> keyColumns,
                           DataSourceDialectSpi.BatchWritePlan.WriteOperation operation,
                           Map<String, Object> row) {
        Map<String, Object> values = new LinkedHashMap<>();
        if (row != null) {
            for (Map.Entry<String, Object> entry : row.entrySet()) {
                String key = entry.getKey() == null ? null : entry.getKey().toUpperCase(Locale.ROOT);
                if (key != null && !key.isBlank() && !"_SIGN".equals(key)) {
                    values.put(key, entry.getValue());
                }
            }
        }
        List<String> columns = new ArrayList<>(values.keySet());
        DataSourceDialectSpi.BatchWritePlan plan = new DataSourceDialectSpi.BatchWritePlan(
                table, keyColumns, columns, List.of(values), operation, 1, true);
        DataSourceDialectSpi.BatchWriteResult result = collapseWriter.write(plan);
        if (result == null || !result.committed()) {
            throw new PlatformException(ErrorCode.ETL_WRITE_FAILED,
                    "三单写入失败(" + table + "): "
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

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    public record SummaryFilter(
            String customerId,
            LocalDate batch,
            String riskLevel,
            String custerName,
            String keyword,
            String isSubmit) {

        public static SummaryFilter empty() {
            return new SummaryFilter(null, null, null, null, null, null);
        }
    }

    public record ItemFilter(
            String customerId,
            String secId,
            LocalDate batch,
            String marketId,
            String riskClass,
            String custerName,
            String keyword,
            String isSubmit) {

        public static ItemFilter empty() {
            return new ItemFilter(null, null, null, null, null, null, null, null);
        }
    }

    public record BatchFilter(LocalDate batch, String isValid) {

        public static BatchFilter empty() {
            return new BatchFilter(null, null);
        }
    }

    public record DepartmentLeadFilter(String deptId, String keyword) {

        public static DepartmentLeadFilter empty() {
            return new DepartmentLeadFilter(null, null);
        }
    }

    public record RiskLogFilter(
            String secId,
            String customerId,
            String riskType,
            String warnLevel,
            LocalDate startDate,
            LocalDate endDate) {

        public static RiskLogFilter empty() {
            return new RiskLogFilter(null, null, null, null, null, null);
        }
    }
}
