package com.jxrisk.app.features.masterdata.asset;

import com.jxdatamid.plugin.dialect.clickhouse.ClickHouseCollapseWriter;
import com.jxdatamid.spi.dialect.DataSourceDialectSpi;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * ClickHouse repository owning {@code dwd_ast_info} (asset master data).
 * Historical column spellings ({@code OUPON_SPECIES}, {@code STOCT_INVEST_NATURE},
 * {@code CHENG_TOU_ELVEL}, {@code CHENG_TOU_FALG}) are preserved verbatim.
 */
@Repository
public class AssetRepository {

    public static final String TABLE = "dwd_ast_info";
    public static final LocalDate DEFAULT_REPO_DATE = LocalDate.of(1970, 1, 1);
    public static final List<String> KEY_COLUMNS = List.of("START_DATE", "SEC_ID");

    public static final List<String> WRITE_COLUMNS = List.of(
            "SEC_ID", "SEC_NAME", "SEC_ABBR", "SEC_TYPE", "SEC_TYPE2", "SEC_TYPE3",
            "CCY", "CUSTOMER_NAME", "TRADE_MARKET", "RISK_RATING",
            "START_DATE", "END_DATE", "VDATE", "MDATE", "MARKET_ID", "EXTERNAL_ID",
            "DATASOURCE_TYPE", "OPEN_TYPE", "BOARD",
            "OUPON_SPECIES", "STOCT_INVEST_NATURE", "CHENG_TOU_ELVEL", "CHENG_TOU_FALG",
            "COL_RATE", "REPO_INITIAL_DATE", "REPO_DUE_DATE", "IS_MODIFY",
            "CREATE_USER", "CREATE_TIME", "UPDATE_USER", "UPDATE_TIME");

    private static final String SELECT_COLUMNS = String.join(", ", WRITE_COLUMNS);

    private final JdbcTemplate ckJdbc;
    private final ClickHouseCollapseWriter collapseWriter;

    public AssetRepository(@Qualifier("clickHouseJdbcTemplate") JdbcTemplate ckJdbc,
                           @Qualifier("clickHouseCollapseWriter") ClickHouseCollapseWriter collapseWriter) {
        this.ckJdbc = ckJdbc;
        this.collapseWriter = collapseWriter;
    }

    public long count(String keyword) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM " + TABLE + " WHERE _sign = 1");
        List<Object> args = new ArrayList<>();
        appendKeyword(sql, args, keyword);
        Long total = ckJdbc.queryForObject(sql.toString(), Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public List<AssetRow> findPage(String keyword, int offset, int limit) {
        StringBuilder sql = new StringBuilder("SELECT " + SELECT_COLUMNS + " FROM " + TABLE
                + " WHERE _sign = 1");
        List<Object> args = new ArrayList<>();
        appendKeyword(sql, args, keyword);
        sql.append(" ORDER BY SEC_ID, START_DATE DESC LIMIT ? OFFSET ?");
        args.add(limit);
        args.add(offset);
        return List.copyOf(ckJdbc.query(sql.toString(), (rs, rowNum) -> mapRow(rs), args.toArray()));
    }

    public AssetRow findById(String secId, LocalDate bizDate) {
        if (secId == null || secId.isBlank()) {
            return null;
        }
        StringBuilder sql = new StringBuilder("SELECT " + SELECT_COLUMNS + " FROM " + TABLE
                + " WHERE _sign = 1 AND SEC_ID = ?");
        List<Object> args = new ArrayList<>();
        args.add(secId.trim());
        if (bizDate != null) {
            sql.append(" AND START_DATE <= ? AND (END_DATE IS NULL OR END_DATE >= ?)");
            args.add(Date.valueOf(bizDate));
            args.add(Date.valueOf(bizDate));
        }
        sql.append(" ORDER BY START_DATE DESC LIMIT 1");
        List<AssetRow> rows = ckJdbc.query(sql.toString(), (rs, rowNum) -> mapRow(rs), args.toArray());
        return rows.isEmpty() ? null : rows.get(0);
    }

    public List<AssetRow> findByIds(Collection<String> secIds, LocalDate bizDate) {
        if (secIds == null || secIds.isEmpty()) {
            return List.of();
        }
        Set<String> cleaned = new LinkedHashSet<>();
        for (String id : secIds) {
            if (id != null && !id.isBlank()) {
                cleaned.add(id.trim());
            }
        }
        if (cleaned.isEmpty()) {
            return List.of();
        }
        String placeholders = String.join(",", Collections.nCopies(cleaned.size(), "?"));
        StringBuilder sql = new StringBuilder("SELECT " + SELECT_COLUMNS + " FROM " + TABLE
                + " WHERE _sign = 1 AND SEC_ID IN (" + placeholders + ")");
        List<Object> args = new ArrayList<>(cleaned);
        if (bizDate != null) {
            sql.append(" AND START_DATE <= ? AND (END_DATE IS NULL OR END_DATE >= ?)");
            args.add(Date.valueOf(bizDate));
            args.add(Date.valueOf(bizDate));
        }
        sql.append(" ORDER BY SEC_ID, START_DATE DESC");
        List<AssetRow> rows = ckJdbc.query(sql.toString(), (rs, rowNum) -> mapRow(rs), args.toArray());
        Map<String, AssetRow> latest = new LinkedHashMap<>();
        for (AssetRow row : rows) {
            latest.putIfAbsent(row.secId(), row);
        }
        return List.copyOf(latest.values());
    }

    public void insert(AssetRow row, String operator) {
        write(DataSourceDialectSpi.BatchWritePlan.WriteOperation.INSERT, toPlanRow(row, operator, true));
    }

    public void update(AssetRow row, String operator) {
        write(DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPDATE, toPlanRow(row, operator, false));
    }

    public void delete(String secId, LocalDate startDate) {
        Map<String, Object> keyRow = new LinkedHashMap<>();
        keyRow.put("SEC_ID", secId);
        keyRow.put("START_DATE", Date.valueOf(startDate == null ? LocalDate.now() : startDate));
        DataSourceDialectSpi.BatchWritePlan plan = new DataSourceDialectSpi.BatchWritePlan(
                TABLE, KEY_COLUMNS, KEY_COLUMNS, List.of(keyRow),
                DataSourceDialectSpi.BatchWritePlan.WriteOperation.DELETE, 1, true);
        DataSourceDialectSpi.BatchWriteResult result = collapseWriter.write(plan);
        if (result == null || !result.committed()) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR,
                    "标的删除失败: " + (result == null ? "无返回" : result.errorMessage()));
        }
    }

    private void write(DataSourceDialectSpi.BatchWritePlan.WriteOperation operation,
                       Map<String, Object> values) {
        write(WRITE_COLUMNS, operation, values);
    }

    private void write(List<String> columns,
                       DataSourceDialectSpi.BatchWritePlan.WriteOperation operation,
                       Map<String, Object> values) {
        DataSourceDialectSpi.BatchWritePlan plan = new DataSourceDialectSpi.BatchWritePlan(
                TABLE, KEY_COLUMNS, columns, List.of(values), operation, 1, true);
        DataSourceDialectSpi.BatchWriteResult result = collapseWriter.write(plan);
        if (result == null || !result.committed()) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR,
                    "标的写入失败: " + (result == null ? "无返回" : result.errorMessage()));
        }
    }

    /**
     * Writes five-level classification attributes back to an existing asset row while
     * preserving all standard columns. Only called through the master-data command contract.
     */
    public void updateFiveLevelAttributes(String secId, LocalDate bizDate,
                                          String fiveLevelCode, String assetRiskLvlCode,
                                          String operator) {
        AssetRow existing = findById(secId, bizDate);
        if (existing == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "标的不存在: " + secId);
        }
        Map<String, Object> values = toPlanRow(existing, operator, false);
        values.put("G06_TYPE5", fiveLevelCode);
        values.put("ASET_RISK_LVL_CODE", assetRiskLvlCode);
        List<String> columns = new ArrayList<>(WRITE_COLUMNS);
        columns.add("G06_TYPE5");
        columns.add("ASET_RISK_LVL_CODE");
        write(columns, DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPDATE, values);
    }

    Map<String, Object> toPlanRow(AssetRow row, String operator, boolean creating) {
        LocalDateTime now = LocalDateTime.now();
        LocalDate startDate = row.startDate() == null ? LocalDate.now() : row.startDate();
        LocalDate endDate = row.endDate() == null ? startDate : row.endDate();
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("SEC_ID", row.secId());
        values.put("SEC_NAME", row.secName());
        values.put("SEC_ABBR", row.secAbbr());
        values.put("SEC_TYPE", row.secType());
        values.put("SEC_TYPE2", row.secType2());
        values.put("SEC_TYPE3", row.secType3());
        values.put("CCY", row.ccy());
        values.put("CUSTOMER_NAME", row.customerName());
        values.put("TRADE_MARKET", row.tradeMarket());
        values.put("RISK_RATING", row.riskRating());
        values.put("START_DATE", Date.valueOf(startDate));
        values.put("END_DATE", Date.valueOf(endDate));
        values.put("VDATE", row.vdate() == null ? null : Date.valueOf(row.vdate()));
        values.put("MDATE", row.mdate() == null ? null : Date.valueOf(row.mdate()));
        values.put("MARKET_ID", row.marketId());
        values.put("EXTERNAL_ID", row.externalId());
        values.put("DATASOURCE_TYPE", row.datasourceType());
        values.put("OPEN_TYPE", row.openType());
        values.put("BOARD", row.board());
        values.put("OUPON_SPECIES", row.ouponSpecies());
        values.put("STOCT_INVEST_NATURE", row.stoctInvestNature());
        values.put("CHENG_TOU_ELVEL", row.chengTouElvel());
        values.put("CHENG_TOU_FALG", row.chengTouFalg());
        values.put("COL_RATE", row.colRate() == null ? BigDecimal.ZERO : row.colRate());
        values.put("REPO_INITIAL_DATE", Date.valueOf(
                row.repoInitialDate() == null ? DEFAULT_REPO_DATE : row.repoInitialDate()));
        values.put("REPO_DUE_DATE", Date.valueOf(
                row.repoDueDate() == null ? DEFAULT_REPO_DATE : row.repoDueDate()));
        values.put("IS_MODIFY", row.isModify());
        values.put("CREATE_USER", creating ? defaultString(operator) : defaultString(row.createUser()));
        values.put("CREATE_TIME", row.createTime() == null ? Timestamp.valueOf(now)
                : Timestamp.valueOf(row.createTime()));
        values.put("UPDATE_USER", defaultString(operator));
        values.put("UPDATE_TIME", Timestamp.valueOf(now));
        return values;
    }

    private static void appendKeyword(StringBuilder sql, List<Object> args, String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return;
        }
        String pattern = "%" + keyword.trim() + "%";
        sql.append(" AND (SEC_ID LIKE ? OR SEC_NAME LIKE ? OR SEC_ABBR LIKE ?)");
        args.add(pattern);
        args.add(pattern);
        args.add(pattern);
    }

    private static AssetRow mapRow(ResultSet rs) throws SQLException {
        return new AssetRow(
                rs.getString("SEC_ID"),
                rs.getString("SEC_NAME"),
                rs.getString("SEC_ABBR"),
                rs.getString("SEC_TYPE"),
                rs.getString("SEC_TYPE2"),
                rs.getString("SEC_TYPE3"),
                rs.getString("CCY"),
                rs.getString("CUSTOMER_NAME"),
                rs.getString("TRADE_MARKET"),
                rs.getString("RISK_RATING"),
                localDate(rs, "START_DATE"),
                localDate(rs, "END_DATE"),
                localDate(rs, "VDATE"),
                localDate(rs, "MDATE"),
                rs.getString("MARKET_ID"),
                rs.getString("EXTERNAL_ID"),
                rs.getString("DATASOURCE_TYPE"),
                rs.getString("OPEN_TYPE"),
                rs.getString("BOARD"),
                rs.getString("OUPON_SPECIES"),
                rs.getString("STOCT_INVEST_NATURE"),
                rs.getString("CHENG_TOU_ELVEL"),
                rs.getString("CHENG_TOU_FALG"),
                rs.getBigDecimal("COL_RATE"),
                localDate(rs, "REPO_INITIAL_DATE"),
                localDate(rs, "REPO_DUE_DATE"),
                rs.getString("IS_MODIFY"),
                rs.getString("CREATE_USER"),
                localDateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"),
                localDateTime(rs, "UPDATE_TIME"));
    }

    private static LocalDate localDate(ResultSet rs, String column) throws SQLException {
        Date date = rs.getDate(column);
        return date == null ? null : date.toLocalDate();
    }

    private static LocalDateTime localDateTime(ResultSet rs, String column) throws SQLException {
        Timestamp ts = rs.getTimestamp(column);
        return ts == null ? null : ts.toLocalDateTime();
    }

    private static String defaultString(String value) {
        return value == null ? "" : value;
    }

    public record AssetRow(String secId,
                           String secName,
                           String secAbbr,
                           String secType,
                           String secType2,
                           String secType3,
                           String ccy,
                           String customerName,
                           String tradeMarket,
                           String riskRating,
                           LocalDate startDate,
                           LocalDate endDate,
                           LocalDate vdate,
                           LocalDate mdate,
                           String marketId,
                           String externalId,
                           String datasourceType,
                           String openType,
                           String board,
                           String ouponSpecies,
                           String stoctInvestNature,
                           String chengTouElvel,
                           String chengTouFalg,
                           BigDecimal colRate,
                           LocalDate repoInitialDate,
                           LocalDate repoDueDate,
                           String isModify,
                           String createUser,
                           LocalDateTime createTime,
                           String updateUser,
                           LocalDateTime updateTime) {
    }
}
