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
 * ClickHouse repository for {@code dwd_mkt_curve} and {@code dwd_mkt_curve_quote}.
 * Quote columns {@code K_POINT} (Decimal(30,14)) and {@code N_POINT} (Decimal(32,14)) are
 * bound as {@link BigDecimal}; the quote table is monthly partitioned by
 * {@code toYYYYMM(VALID_DATE)}.
 */
@Repository
public class CurveRepository {

    private static final List<String> CURVE_COLUMNS = List.of(
            "CURVE_ID", "CURVE_NAME", "CURVE_VARIETY", "EFFECTFLAG", "REMARK", "INPUT_TYPE",
            "CREATE_USER", "CREATE_TIME", "UPDATE_USER", "UPDATE_TIME");
    private static final List<String> QUOTE_COLUMNS = List.of(
            "CURVE_ID", "K_POINT", "VALID_DATE", "INVALID_DATE", "YIELD", "N_POINT", "EFFECTFLAG",
            "REMARK", "INPUT_TYPE", "DATASOURCE_TYPE", "INT_CURVE_TYPE",
            "CREATE_USER", "CREATE_TIME", "UPDATE_USER", "UPDATE_TIME");

    private final JdbcTemplate ckJdbc;
    private final ClickHouseCollapseWriter collapseWriter;

    public CurveRepository(@Qualifier("clickHouseJdbcTemplate") JdbcTemplate ckJdbc,
                           @Qualifier("clickHouseCollapseWriter") ClickHouseCollapseWriter collapseWriter) {
        this.ckJdbc = ckJdbc;
        this.collapseWriter = collapseWriter;
    }

    public List<CurveRow> listCurves(String keyword) {
        StringBuilder sql = new StringBuilder("SELECT " + String.join(", ", CURVE_COLUMNS)
                + " FROM dwd_mkt_curve WHERE _sign = 1");
        List<Object> args = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            String pattern = "%" + keyword.trim() + "%";
            sql.append(" AND (CURVE_ID LIKE ? OR CURVE_NAME LIKE ?)");
            args.add(pattern);
            args.add(pattern);
        }
        sql.append(" ORDER BY CURVE_ID");
        return List.copyOf(ckJdbc.query(sql.toString(), (rs, rowNum) -> mapCurve(rs), args.toArray()));
    }

    public CurveRow findCurve(String curveId) {
        if (curveId == null || curveId.isBlank()) {
            return null;
        }
        List<CurveRow> rows = ckJdbc.query(
                "SELECT " + String.join(", ", CURVE_COLUMNS) + " FROM dwd_mkt_curve "
                        + "WHERE _sign = 1 AND CURVE_ID = ? ORDER BY UPDATE_TIME DESC LIMIT 1",
                (rs, rowNum) -> mapCurve(rs), curveId.trim());
        return rows.isEmpty() ? null : rows.get(0);
    }

    public void upsertCurve(CurveRow row, String operator) {
        if (row == null || row.curveId() == null || row.curveId().isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "曲线代码不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("CURVE_ID", row.curveId().trim());
        values.put("CURVE_NAME", row.curveName());
        values.put("CURVE_VARIETY", row.curveVariety() == null ? "" : row.curveVariety());
        values.put("EFFECTFLAG", row.effectFlag());
        values.put("REMARK", row.remark());
        values.put("INPUT_TYPE", row.inputType());
        values.put("CREATE_USER", row.createUser() == null ? defaultString(operator) : row.createUser());
        values.put("CREATE_TIME", row.createTime() == null ? Timestamp.valueOf(now)
                : Timestamp.valueOf(row.createTime()));
        values.put("UPDATE_USER", defaultString(operator));
        values.put("UPDATE_TIME", Timestamp.valueOf(now));
        writePlan("dwd_mkt_curve", List.of("CURVE_ID"), CURVE_COLUMNS, values);
    }

    public List<CurveQuoteRow> listQuotes(String curveId, LocalDate startDate, LocalDate endDate) {
        StringBuilder sql = new StringBuilder("SELECT " + String.join(", ", QUOTE_COLUMNS)
                + " FROM dwd_mkt_curve_quote WHERE _sign = 1 AND CURVE_ID = ?");
        List<Object> args = new ArrayList<>();
        args.add(curveId);
        if (startDate != null) {
            sql.append(" AND VALID_DATE >= ?");
            args.add(Date.valueOf(startDate));
        }
        if (endDate != null) {
            sql.append(" AND VALID_DATE <= ?");
            args.add(Date.valueOf(endDate));
        }
        sql.append(" ORDER BY VALID_DATE, K_POINT, N_POINT, DATASOURCE_TYPE, INT_CURVE_TYPE");
        return List.copyOf(ckJdbc.query(sql.toString(), (rs, rowNum) -> mapQuote(rs), args.toArray()));
    }

    public void upsertQuote(CurveQuoteRow row, String operator) {
        if (row == null || row.curveId() == null || row.curveId().isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "曲线代码不能为空");
        }
        LocalDate validDate = row.validDate() == null ? LocalDate.now() : row.validDate();
        LocalDateTime now = LocalDateTime.now();
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("CURVE_ID", row.curveId().trim());
        values.put("K_POINT", row.kPoint() == null ? BigDecimal.ZERO : row.kPoint());
        values.put("VALID_DATE", Date.valueOf(validDate));
        values.put("INVALID_DATE", row.invalidDate() == null ? null : Date.valueOf(row.invalidDate()));
        values.put("YIELD", row.yield());
        values.put("N_POINT", row.nPoint() == null ? BigDecimal.ZERO : row.nPoint());
        values.put("EFFECTFLAG", row.effectFlag());
        values.put("REMARK", row.remark());
        values.put("INPUT_TYPE", row.inputType());
        values.put("DATASOURCE_TYPE", defaultString(row.datasourceType()));
        values.put("INT_CURVE_TYPE", defaultString(row.intCurveType()));
        values.put("CREATE_USER", row.createUser() == null ? defaultString(operator) : row.createUser());
        values.put("CREATE_TIME", row.createTime() == null ? Timestamp.valueOf(now)
                : Timestamp.valueOf(row.createTime()));
        values.put("UPDATE_USER", defaultString(operator));
        values.put("UPDATE_TIME", Timestamp.valueOf(now));
        writePlan("dwd_mkt_curve_quote",
                List.of("VALID_DATE", "CURVE_ID", "K_POINT", "N_POINT", "DATASOURCE_TYPE", "INT_CURVE_TYPE"),
                QUOTE_COLUMNS, values);
    }

    private void writePlan(String table, List<String> keys, List<String> columns, Map<String, Object> values) {
        DataSourceDialectSpi.BatchWritePlan plan = new DataSourceDialectSpi.BatchWritePlan(
                table, keys, columns, List.of(values),
                DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPSERT, 1, true);
        DataSourceDialectSpi.BatchWriteResult result = collapseWriter.write(plan);
        if (result == null || !result.committed()) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR,
                    "曲线写入失败(" + table + "): " + (result == null ? "无返回" : result.errorMessage()));
        }
    }

    private static CurveRow mapCurve(ResultSet rs) throws SQLException {
        return new CurveRow(
                rs.getString("CURVE_ID"),
                rs.getString("CURVE_NAME"),
                rs.getString("CURVE_VARIETY"),
                rs.getString("EFFECTFLAG"),
                rs.getString("REMARK"),
                rs.getString("INPUT_TYPE"),
                rs.getString("CREATE_USER"),
                localDateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"),
                localDateTime(rs, "UPDATE_TIME"));
    }

    private static CurveQuoteRow mapQuote(ResultSet rs) throws SQLException {
        return new CurveQuoteRow(
                rs.getString("CURVE_ID"),
                rs.getBigDecimal("K_POINT"),
                localDate(rs, "VALID_DATE"),
                localDate(rs, "INVALID_DATE"),
                rs.getBigDecimal("YIELD"),
                rs.getBigDecimal("N_POINT"),
                rs.getString("EFFECTFLAG"),
                rs.getString("REMARK"),
                rs.getString("INPUT_TYPE"),
                rs.getString("DATASOURCE_TYPE"),
                rs.getString("INT_CURVE_TYPE"),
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

    public record CurveRow(String curveId,
                           String curveName,
                           String curveVariety,
                           String effectFlag,
                           String remark,
                           String inputType,
                           String createUser,
                           LocalDateTime createTime,
                           String updateUser,
                           LocalDateTime updateTime) {
    }

    public record CurveQuoteRow(String curveId,
                                BigDecimal kPoint,
                                LocalDate validDate,
                                LocalDate invalidDate,
                                BigDecimal yield,
                                BigDecimal nPoint,
                                String effectFlag,
                                String remark,
                                String inputType,
                                String datasourceType,
                                String intCurveType,
                                String createUser,
                                LocalDateTime createTime,
                                String updateUser,
                                LocalDateTime updateTime) {
    }
}
