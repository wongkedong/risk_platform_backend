package com.jxrisk.app.features.masterdata.portfolio;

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
 * ClickHouse repository owning {@code dwd_ptl_info} (portfolio master data).
 * All writes go through {@link ClickHouseCollapseWriter} with explicit array binding for
 * {@code AGENCY}, {@code SALEAREA} and {@code ASSIST_MANAGERS} and safe defaults for the
 * 19 non-nullable columns without default values.
 */
@Repository
public class PortfolioRepository {

    public static final String TABLE = "dwd_ptl_info";
    public static final List<String> KEY_COLUMNS = List.of("PORT_ID", "START_DATE");

    public static final List<String> WRITE_COLUMNS = List.of(
            "PORT_ID", "PORT_NAME", "PORT_RE", "CCY", "INVEST_TYPE", "PORT_TYPE", "MANAGERS",
            "RISK_LEVEL", "VDATE", "MDATE", "START_DATE", "END_DATE",
            "AGENCY", "SALEAREA", "ASSIST_MANAGERS", "INIT_NET_ASSET",
            "CON_BENCHMARK", "CON_BENCHMARK_UP", "CON_BENCHMARK_DOWN", "CONBENCHMARK_DOWN",
            "PORT_SERIES", "PARENT_PORT_ID", "CALEDAR_TYPE", "SPV_IN_RATEGY",
            "BRAND_TYPE", "PRODUCT_TYPE", "PRODUCT_DETAIL_TYPE", "PRODUCT_FORM",
            "EVALUATE_PROVIDING_FREQUENCY", "CASH_MANAGEMENT", "WAREHOUSE_CONSTRUCTION",
            "SINGLE_INVESTMENT", "CREATE_USER", "CREATE_TIME", "UPDATE_USER", "UPDATE_TIME");

    private static final String SELECT_COLUMNS = String.join(", ", WRITE_COLUMNS);

    private final JdbcTemplate ckJdbc;
    private final ClickHouseCollapseWriter collapseWriter;

    public PortfolioRepository(@Qualifier("clickHouseJdbcTemplate") JdbcTemplate ckJdbc,
                               @Qualifier("clickHouseCollapseWriter") ClickHouseCollapseWriter collapseWriter) {
        this.ckJdbc = ckJdbc;
        this.collapseWriter = collapseWriter;
    }

    public long count(String keyword, LocalDate bizDate) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM " + TABLE + " WHERE _sign = 1");
        List<Object> args = new ArrayList<>();
        appendFilters(sql, args, keyword, bizDate);
        Long total = ckJdbc.queryForObject(sql.toString(), Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public List<PortfolioRow> findPage(String keyword, LocalDate bizDate, int offset, int limit) {
        StringBuilder sql = new StringBuilder("SELECT " + SELECT_COLUMNS + " FROM " + TABLE
                + " WHERE _sign = 1");
        List<Object> args = new ArrayList<>();
        appendFilters(sql, args, keyword, bizDate);
        sql.append(" ORDER BY PORT_ID, START_DATE DESC LIMIT ? OFFSET ?");
        args.add(limit);
        args.add(offset);
        return List.copyOf(ckJdbc.query(sql.toString(), (rs, rowNum) -> mapRow(rs), args.toArray()));
    }

    public PortfolioRow findById(String portId, LocalDate bizDate) {
        if (portId == null || portId.isBlank()) {
            return null;
        }
        StringBuilder sql = new StringBuilder("SELECT " + SELECT_COLUMNS + " FROM " + TABLE
                + " WHERE _sign = 1 AND PORT_ID = ?");
        List<Object> args = new ArrayList<>();
        args.add(portId.trim());
        if (bizDate != null) {
            sql.append(" AND START_DATE <= ? AND (END_DATE IS NULL OR END_DATE >= ?)");
            args.add(Date.valueOf(bizDate));
            args.add(Date.valueOf(bizDate));
        }
        sql.append(" ORDER BY START_DATE DESC LIMIT 1");
        List<PortfolioRow> rows = ckJdbc.query(sql.toString(), (rs, rowNum) -> mapRow(rs), args.toArray());
        return rows.isEmpty() ? null : rows.get(0);
    }

    public List<PortfolioRow> findByIds(Collection<String> portIds, LocalDate bizDate) {
        if (portIds == null || portIds.isEmpty()) {
            return List.of();
        }
        Set<String> cleaned = new LinkedHashSet<>();
        for (String id : portIds) {
            if (id != null && !id.isBlank()) {
                cleaned.add(id.trim());
            }
        }
        if (cleaned.isEmpty()) {
            return List.of();
        }
        String placeholders = String.join(",", Collections.nCopies(cleaned.size(), "?"));
        StringBuilder sql = new StringBuilder("SELECT " + SELECT_COLUMNS + " FROM " + TABLE
                + " WHERE _sign = 1 AND PORT_ID IN (" + placeholders + ")");
        List<Object> args = new ArrayList<>(cleaned);
        if (bizDate != null) {
            sql.append(" AND START_DATE <= ? AND (END_DATE IS NULL OR END_DATE >= ?)");
            args.add(Date.valueOf(bizDate));
            args.add(Date.valueOf(bizDate));
        }
        sql.append(" ORDER BY PORT_ID, START_DATE DESC");
        List<PortfolioRow> rows = ckJdbc.query(sql.toString(), (rs, rowNum) -> mapRow(rs), args.toArray());
        Map<String, PortfolioRow> latest = new LinkedHashMap<>();
        for (PortfolioRow row : rows) {
            latest.putIfAbsent(row.portId(), row);
        }
        return List.copyOf(latest.values());
    }

    public List<PortfolioOption> findOptions() {
        return List.copyOf(ckJdbc.query(
                "SELECT PORT_ID, PORT_NAME FROM " + TABLE
                        + " WHERE _sign = 1 ORDER BY PORT_ID, START_DATE DESC",
                (rs, rowNum) -> new PortfolioOption(rs.getString("PORT_ID"), rs.getString("PORT_NAME"))));
    }

    public void insert(PortfolioRow row, String operator) {
        Map<String, Object> values = toPlanRow(row, operator, true);
        write(DataSourceDialectSpi.BatchWritePlan.WriteOperation.INSERT, values);
    }

    public void update(PortfolioRow row, String operator) {
        Map<String, Object> values = toPlanRow(row, operator, false);
        write(DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPDATE, values);
    }

    public void delete(String portId, LocalDate startDate) {
        Map<String, Object> keyRow = new LinkedHashMap<>();
        keyRow.put("PORT_ID", portId);
        keyRow.put("START_DATE", startDate == null ? Date.valueOf(LocalDate.now()) : Date.valueOf(startDate));
        DataSourceDialectSpi.BatchWritePlan plan = new DataSourceDialectSpi.BatchWritePlan(
                TABLE, KEY_COLUMNS, KEY_COLUMNS, List.of(keyRow),
                DataSourceDialectSpi.BatchWritePlan.WriteOperation.DELETE, 1, true);
        DataSourceDialectSpi.BatchWriteResult result = collapseWriter.write(plan);
        if (result == null || !result.committed()) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR,
                    "组合删除失败: " + (result == null ? "无返回" : result.errorMessage()));
        }
    }

    private void write(DataSourceDialectSpi.BatchWritePlan.WriteOperation operation,
                       Map<String, Object> values) {
        DataSourceDialectSpi.BatchWritePlan plan = new DataSourceDialectSpi.BatchWritePlan(
                TABLE, KEY_COLUMNS, WRITE_COLUMNS, List.of(values), operation, 1, true);
        DataSourceDialectSpi.BatchWriteResult result = collapseWriter.write(plan);
        if (result == null || !result.committed()) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR,
                    "组合写入失败: " + (result == null ? "无返回" : result.errorMessage()));
        }
    }

    /**
     * Builds a ClickHouse row map with every non-nullable column populated and array columns
     * bound as {@code String[]} (never flattened strings).
     */
    Map<String, Object> toPlanRow(PortfolioRow row, String operator, boolean creating) {
        LocalDateTime now = LocalDateTime.now();
        LocalDate startDate = row.startDate() == null ? LocalDate.now() : row.startDate();
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("PORT_ID", row.portId());
        values.put("PORT_NAME", row.portName());
        values.put("PORT_RE", row.portRe());
        values.put("CCY", row.ccy());
        values.put("INVEST_TYPE", row.investType());
        values.put("PORT_TYPE", row.portType());
        values.put("MANAGERS", row.managers());
        values.put("RISK_LEVEL", row.riskLevel());
        values.put("VDATE", row.vdate() == null ? null : Date.valueOf(row.vdate()));
        values.put("MDATE", row.mdate() == null ? null : Date.valueOf(row.mdate()));
        values.put("START_DATE", Date.valueOf(startDate));
        values.put("END_DATE", row.endDate() == null ? null : Date.valueOf(row.endDate()));
        values.put("AGENCY", toArray(row.agency()));
        values.put("SALEAREA", toArray(row.saleArea()));
        values.put("ASSIST_MANAGERS", toArray(row.assistManagers()));
        values.put("INIT_NET_ASSET", row.initNetAsset() == null ? BigDecimal.ZERO : row.initNetAsset());
        values.put("CON_BENCHMARK", row.conBenchmark());
        values.put("CON_BENCHMARK_UP", row.conBenchmarkUp());
        values.put("CON_BENCHMARK_DOWN", row.conBenchmarkDown());
        values.put("CONBENCHMARK_DOWN",
                row.conBenchmarkDownLegacy() == null ? BigDecimal.ZERO : row.conBenchmarkDownLegacy());
        values.put("PORT_SERIES", row.portSeries());
        values.put("PARENT_PORT_ID", row.parentPortId());
        values.put("CALEDAR_TYPE", row.caledarType());
        values.put("SPV_IN_RATEGY", row.spvInRategy());
        values.put("BRAND_TYPE", defaultString(row.brandType()));
        values.put("PRODUCT_TYPE", defaultString(row.productType()));
        values.put("PRODUCT_DETAIL_TYPE", defaultString(row.productDetailType()));
        values.put("PRODUCT_FORM", defaultString(row.productForm()));
        values.put("EVALUATE_PROVIDING_FREQUENCY", defaultString(row.evaluateProvidingFrequency()));
        values.put("CASH_MANAGEMENT", defaultString(row.cashManagement()));
        values.put("WAREHOUSE_CONSTRUCTION", defaultString(row.warehouseConstruction()));
        values.put("SINGLE_INVESTMENT", defaultString(row.singleInvestment()));
        values.put("CREATE_USER", creating ? defaultString(operator) : defaultString(row.createUser()));
        values.put("CREATE_TIME", row.createTime() == null ? Timestamp.valueOf(now)
                : Timestamp.valueOf(row.createTime()));
        values.put("UPDATE_USER", defaultString(operator));
        values.put("UPDATE_TIME", Timestamp.valueOf(now));
        return values;
    }

    private static void appendFilters(StringBuilder sql, List<Object> args, String keyword, LocalDate bizDate) {
        if (keyword != null && !keyword.isBlank()) {
            String pattern = "%" + keyword.trim() + "%";
            sql.append(" AND (PORT_ID LIKE ? OR PORT_NAME LIKE ?)");
            args.add(pattern);
            args.add(pattern);
        }
        if (bizDate != null) {
            sql.append(" AND START_DATE <= ? AND (END_DATE IS NULL OR END_DATE >= ?)");
            args.add(Date.valueOf(bizDate));
            args.add(Date.valueOf(bizDate));
        }
    }

    private static PortfolioRow mapRow(ResultSet rs) throws SQLException {
        return new PortfolioRow(
                rs.getString("PORT_ID"),
                rs.getString("PORT_NAME"),
                rs.getString("PORT_RE"),
                rs.getString("CCY"),
                rs.getString("INVEST_TYPE"),
                rs.getString("PORT_TYPE"),
                rs.getString("MANAGERS"),
                rs.getString("RISK_LEVEL"),
                localDate(rs, "VDATE"),
                localDate(rs, "MDATE"),
                localDate(rs, "START_DATE"),
                localDate(rs, "END_DATE"),
                stringList(rs.getObject("AGENCY")),
                stringList(rs.getObject("SALEAREA")),
                stringList(rs.getObject("ASSIST_MANAGERS")),
                decimal(rs, "INIT_NET_ASSET"),
                rs.getString("CON_BENCHMARK"),
                rs.getString("CON_BENCHMARK_UP"),
                rs.getString("CON_BENCHMARK_DOWN"),
                decimal(rs, "CONBENCHMARK_DOWN"),
                rs.getString("PORT_SERIES"),
                rs.getString("PARENT_PORT_ID"),
                rs.getString("CALEDAR_TYPE"),
                rs.getString("SPV_IN_RATEGY"),
                rs.getString("BRAND_TYPE"),
                rs.getString("PRODUCT_TYPE"),
                rs.getString("PRODUCT_DETAIL_TYPE"),
                rs.getString("PRODUCT_FORM"),
                rs.getString("EVALUATE_PROVIDING_FREQUENCY"),
                rs.getString("CASH_MANAGEMENT"),
                rs.getString("WAREHOUSE_CONSTRUCTION"),
                rs.getString("SINGLE_INVESTMENT"),
                rs.getString("CREATE_USER"),
                localDateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"),
                localDateTime(rs, "UPDATE_TIME"));
    }

    static LocalDate localDate(ResultSet rs, String column) throws SQLException {
        Date date = rs.getDate(column);
        return date == null ? null : date.toLocalDate();
    }

    static LocalDateTime localDateTime(ResultSet rs, String column) throws SQLException {
        Timestamp ts = rs.getTimestamp(column);
        return ts == null ? null : ts.toLocalDateTime();
    }

    static BigDecimal decimal(ResultSet rs, String column) throws SQLException {
        return rs.getBigDecimal(column);
    }

    static List<String> stringList(Object value) throws SQLException {
        if (value == null) {
            return List.of();
        }
        if (value instanceof java.sql.Array array) {
            Object arrayValue = array.getArray();
            if (arrayValue instanceof Object[] items) {
                return stringList(items);
            }
            if (arrayValue instanceof Collection<?> collection) {
                return stringList(collection);
            }
            return stringList(String.valueOf(arrayValue));
        }
        if (value instanceof Object[] items) {
            List<String> list = new ArrayList<>(items.length);
            for (Object item : items) {
                if (item != null) {
                    list.add(String.valueOf(item));
                }
            }
            return List.copyOf(list);
        }
        if (value instanceof Collection<?> collection) {
            List<String> list = new ArrayList<>(collection.size());
            for (Object item : collection) {
                if (item != null) {
                    list.add(String.valueOf(item));
                }
            }
            return List.copyOf(list);
        }
        String text = String.valueOf(value);
        if (text.isBlank()) {
            return List.of();
        }
        if (text.startsWith("[") && text.endsWith("]")) {
            text = text.substring(1, text.length() - 1);
        }
        List<String> result = new ArrayList<>();
        for (String part : text.split(",")) {
            String trimmed = part.trim().replace("'", "").replace("\"", "");
            if (!trimmed.isEmpty()) {
                result.add(trimmed);
            }
        }
        return List.copyOf(result);
    }

    private static String[] toArray(List<String> values) {
        if (values == null || values.isEmpty()) {
            return new String[0];
        }
        return values.stream().filter(v -> v != null).toArray(String[]::new);
    }

    private static String defaultString(String value) {
        return value == null ? "" : value;
    }

    public record PortfolioRow(String portId,
                               String portName,
                               String portRe,
                               String ccy,
                               String investType,
                               String portType,
                               String managers,
                               String riskLevel,
                               LocalDate vdate,
                               LocalDate mdate,
                               LocalDate startDate,
                               LocalDate endDate,
                               List<String> agency,
                               List<String> saleArea,
                               List<String> assistManagers,
                               BigDecimal initNetAsset,
                               String conBenchmark,
                               String conBenchmarkUp,
                               String conBenchmarkDown,
                               BigDecimal conBenchmarkDownLegacy,
                               String portSeries,
                               String parentPortId,
                               String caledarType,
                               String spvInRategy,
                               String brandType,
                               String productType,
                               String productDetailType,
                               String productForm,
                               String evaluateProvidingFrequency,
                               String cashManagement,
                               String warehouseConstruction,
                               String singleInvestment,
                               String createUser,
                               LocalDateTime createTime,
                               String updateUser,
                               LocalDateTime updateTime) {
    }

    public record PortfolioOption(String portId, String portName) {
    }
}
