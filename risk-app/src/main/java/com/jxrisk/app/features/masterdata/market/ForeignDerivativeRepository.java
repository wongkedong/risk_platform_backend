package com.jxrisk.app.features.masterdata.market;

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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * ClickHouse repository for {@code tag_foreign_derivative}. The primary key column
 * {@code ID} is {@code Int32} (never String) and is bound as {@link Integer}.
 */
@Repository
public class ForeignDerivativeRepository {

    public static final String TABLE = "tag_foreign_derivative";

    private static final List<String> COLUMNS = List.of(
            "ID", "ACCT_TYPE", "TRAN_NUM", "ACCT_NAME", "PRODUCT_TYPE", "COUNTER_NAME",
            "TICKET_NO", "PRO_DIS", "TRAN_DATE", "DELIVE_DATE", "BUY_CUR", "BUY_AMOUNT",
            "SALE_CUR", "SALE_AMOUNT", "CONTRACT_RAT", "OTHER_TRAN_NUM", "OTHER_CONTRACT_RAT",
            "SWAP_POINT", "OVERDUE_DAY", "LAST_SORT_RES", "PERIOD_SCORE_COMMENT",
            "PERIOD_SCORE_USER", "PERIOD_SCORE_RES", "PERIOD_SCORE_RES_USER",
            "PERIOD_REVIEW_RES", "CREATE_USER", "CREATE_TIME", "UPDATE_USER", "UPDATE_TIME");
    private static final String SELECT_COLUMNS = String.join(", ", COLUMNS);

    private final JdbcTemplate ckJdbc;
    private final ClickHouseCollapseWriter collapseWriter;

    public ForeignDerivativeRepository(@Qualifier("clickHouseJdbcTemplate") JdbcTemplate ckJdbc,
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

    public List<ForeignDerivativeRow> findPage(String keyword, int offset, int limit) {
        StringBuilder sql = new StringBuilder("SELECT " + SELECT_COLUMNS + " FROM " + TABLE
                + " WHERE _sign = 1");
        List<Object> args = new ArrayList<>();
        appendKeyword(sql, args, keyword);
        sql.append(" ORDER BY ID LIMIT ? OFFSET ?");
        args.add(limit);
        args.add(offset);
        return List.copyOf(ckJdbc.query(sql.toString(), (rs, rowNum) -> mapRow(rs), args.toArray()));
    }

    public ForeignDerivativeRow findById(Integer id) {
        if (id == null) {
            return null;
        }
        List<ForeignDerivativeRow> rows = ckJdbc.query(
                "SELECT " + SELECT_COLUMNS + " FROM " + TABLE
                        + " WHERE _sign = 1 AND ID = ? ORDER BY UPDATE_TIME DESC LIMIT 1",
                (rs, rowNum) -> mapRow(rs), id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public int nextId() {
        Integer max = ckJdbc.queryForObject(
                "SELECT COALESCE(MAX(ID), 0) FROM " + TABLE, Integer.class);
        return (max == null ? 0 : max) + 1;
    }

    public ForeignDerivativeRow upsert(ForeignDerivativeRow row, String operator) {
        if (row == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "外汇衍生品记录不能为空");
        }
        Integer id = row.id() == null ? nextId() : row.id();
        LocalDateTime now = LocalDateTime.now();
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("ID", id);
        values.put("ACCT_TYPE", row.acctType());
        values.put("TRAN_NUM", row.tranNum());
        values.put("ACCT_NAME", row.acctName());
        values.put("PRODUCT_TYPE", row.productType());
        values.put("COUNTER_NAME", row.counterName());
        values.put("TICKET_NO", row.ticketNo());
        values.put("PRO_DIS", row.proDis());
        values.put("TRAN_DATE", dateOrNull(row.tranDate()));
        values.put("DELIVE_DATE", dateOrNull(row.deliveDate()));
        values.put("BUY_CUR", row.buyCur());
        values.put("BUY_AMOUNT", row.buyAmount());
        values.put("SALE_CUR", row.saleCur());
        values.put("SALE_AMOUNT", row.saleAmount());
        values.put("CONTRACT_RAT", row.contractRat());
        values.put("OTHER_TRAN_NUM", row.otherTranNum());
        values.put("OTHER_CONTRACT_RAT", row.otherContractRat());
        values.put("SWAP_POINT", row.swapPoint());
        values.put("OVERDUE_DAY", row.overdueDay());
        values.put("LAST_SORT_RES", row.lastSortRes());
        values.put("PERIOD_SCORE_COMMENT", row.periodScoreComment());
        values.put("PERIOD_SCORE_USER", row.periodScoreUser());
        values.put("PERIOD_SCORE_RES", row.periodScoreRes());
        values.put("PERIOD_SCORE_RES_USER", row.periodScoreResUser());
        values.put("PERIOD_REVIEW_RES", row.periodReviewRes());
        values.put("CREATE_USER", row.createUser() == null ? defaultString(operator) : row.createUser());
        values.put("CREATE_TIME", row.createTime() == null ? Timestamp.valueOf(now)
                : Timestamp.valueOf(row.createTime()));
        values.put("UPDATE_USER", defaultString(operator));
        values.put("UPDATE_TIME", Timestamp.valueOf(now));
        DataSourceDialectSpi.BatchWritePlan plan = new DataSourceDialectSpi.BatchWritePlan(
                TABLE, List.of("ID"), COLUMNS, List.of(values),
                DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPSERT, 1, true);
        DataSourceDialectSpi.BatchWriteResult result = collapseWriter.write(plan);
        if (result == null || !result.committed()) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR,
                    "外汇衍生品写入失败: " + (result == null ? "无返回" : result.errorMessage()));
        }
        return new ForeignDerivativeRow(
                id, row.acctType(), row.tranNum(), row.acctName(), row.productType(), row.counterName(),
                row.ticketNo(), row.proDis(), row.tranDate(), row.deliveDate(), row.buyCur(),
                row.buyAmount(), row.saleCur(), row.saleAmount(), row.contractRat(), row.otherTranNum(),
                row.otherContractRat(), row.swapPoint(), row.overdueDay(), row.lastSortRes(),
                row.periodScoreComment(), row.periodScoreUser(), row.periodScoreRes(),
                row.periodScoreResUser(), row.periodReviewRes(), values.get("CREATE_USER").toString(),
                row.createTime() == null ? now : row.createTime(), operator, now);
    }

    private static void appendKeyword(StringBuilder sql, List<Object> args, String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return;
        }
        String pattern = "%" + keyword.trim() + "%";
        sql.append(" AND (ACCT_NAME LIKE ? OR COUNTER_NAME LIKE ? OR TICKET_NO LIKE ? OR TRAN_NUM LIKE ?)");
        args.add(pattern);
        args.add(pattern);
        args.add(pattern);
        args.add(pattern);
    }

    private static ForeignDerivativeRow mapRow(ResultSet rs) throws SQLException {
        return new ForeignDerivativeRow(
                rs.getInt("ID"),
                rs.getString("ACCT_TYPE"),
                rs.getString("TRAN_NUM"),
                rs.getString("ACCT_NAME"),
                rs.getString("PRODUCT_TYPE"),
                rs.getString("COUNTER_NAME"),
                rs.getString("TICKET_NO"),
                rs.getString("PRO_DIS"),
                localDate(rs, "TRAN_DATE"),
                localDate(rs, "DELIVE_DATE"),
                rs.getString("BUY_CUR"),
                rs.getBigDecimal("BUY_AMOUNT"),
                rs.getString("SALE_CUR"),
                rs.getBigDecimal("SALE_AMOUNT"),
                rs.getBigDecimal("CONTRACT_RAT"),
                rs.getString("OTHER_TRAN_NUM"),
                rs.getBigDecimal("OTHER_CONTRACT_RAT"),
                rs.getBigDecimal("SWAP_POINT"),
                rs.getBigDecimal("OVERDUE_DAY"),
                rs.getString("LAST_SORT_RES"),
                rs.getString("PERIOD_SCORE_COMMENT"),
                rs.getString("PERIOD_SCORE_USER"),
                rs.getString("PERIOD_SCORE_RES"),
                rs.getString("PERIOD_SCORE_RES_USER"),
                rs.getString("PERIOD_REVIEW_RES"),
                rs.getString("CREATE_USER"),
                localDateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"),
                localDateTime(rs, "UPDATE_TIME"));
    }

    private static Date dateOrNull(LocalDate date) {
        return date == null ? null : Date.valueOf(date);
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

    public record ForeignDerivativeRow(Integer id,
                                       String acctType,
                                       String tranNum,
                                       String acctName,
                                       String productType,
                                       String counterName,
                                       String ticketNo,
                                       String proDis,
                                       LocalDate tranDate,
                                       LocalDate deliveDate,
                                       String buyCur,
                                       BigDecimal buyAmount,
                                       String saleCur,
                                       BigDecimal saleAmount,
                                       BigDecimal contractRat,
                                       String otherTranNum,
                                       BigDecimal otherContractRat,
                                       BigDecimal swapPoint,
                                       BigDecimal overdueDay,
                                       String lastSortRes,
                                       String periodScoreComment,
                                       String periodScoreUser,
                                       String periodScoreRes,
                                       String periodScoreResUser,
                                       String periodReviewRes,
                                       String createUser,
                                       LocalDateTime createTime,
                                       String updateUser,
                                       LocalDateTime updateTime) {
    }
}
