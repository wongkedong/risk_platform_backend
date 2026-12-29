package com.jxrisk.app.features.masterdata.asset;

import com.jxdatamid.plugin.dialect.clickhouse.ClickHouseCollapseWriter;
import com.jxdatamid.spi.dialect.DataSourceDialectSpi;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * ClickHouse repository owning {@code dwd_ast_open_plan} (asset redemption plan).
 */
@Repository
public class AssetRedemptionRepository {

    public static final String TABLE = "dwd_ast_open_plan";
    public static final List<String> KEY_COLUMNS = List.of("SEQ_NO");
    public static final List<String> WRITE_COLUMNS = List.of(
            "SEQ_NO", "SEC_ID", "OPEN_TYPE", "RAISE_START_DATE", "RAISE_END_DATE", "VDATE",
            "TROP_FUND_NEXT_OPEN_DATE", "INPUT_TYPE",
            "CREATE_USER", "CREATE_TIME", "UPDATE_USER", "UPDATE_TIME");

    private static final String SELECT_COLUMNS = String.join(", ", WRITE_COLUMNS);

    private final JdbcTemplate ckJdbc;
    private final ClickHouseCollapseWriter collapseWriter;

    public AssetRedemptionRepository(@Qualifier("clickHouseJdbcTemplate") JdbcTemplate ckJdbc,
                                     @Qualifier("clickHouseCollapseWriter") ClickHouseCollapseWriter collapseWriter) {
        this.ckJdbc = ckJdbc;
        this.collapseWriter = collapseWriter;
    }

    public List<RedemptionRow> findBySecId(String secId) {
        if (secId == null || secId.isBlank()) {
            return List.of();
        }
        return List.copyOf(ckJdbc.query(
                "SELECT " + SELECT_COLUMNS + " FROM " + TABLE
                        + " WHERE _sign = 1 AND SEC_ID = ? ORDER BY RAISE_START_DATE, SEQ_NO",
                (rs, rowNum) -> mapRow(rs), secId.trim()));
    }

    public void upsert(RedemptionRow row, String operator) {
        LocalDateTime now = LocalDateTime.now();
        String seqNo = row.seqNo() == null || row.seqNo().isBlank()
                ? "OP" + UUID.randomUUID().toString().replace("-", "").substring(0, 30)
                : row.seqNo().trim();
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("SEQ_NO", seqNo);
        values.put("SEC_ID", row.secId());
        values.put("OPEN_TYPE", row.openType());
        values.put("RAISE_START_DATE", row.raiseStartDate() == null ? null : Date.valueOf(row.raiseStartDate()));
        values.put("RAISE_END_DATE", row.raiseEndDate() == null ? null : Date.valueOf(row.raiseEndDate()));
        values.put("VDATE", row.vdate() == null ? null : Date.valueOf(row.vdate()));
        values.put("TROP_FUND_NEXT_OPEN_DATE",
                row.tropFundNextOpenDate() == null ? null : Date.valueOf(row.tropFundNextOpenDate()));
        values.put("INPUT_TYPE", row.inputType() == null ? "" : row.inputType());
        values.put("CREATE_USER", row.createUser() == null || row.createUser().isBlank()
                ? defaultString(operator) : row.createUser());
        values.put("CREATE_TIME", row.createTime() == null ? Timestamp.valueOf(now)
                : Timestamp.valueOf(row.createTime()));
        values.put("UPDATE_USER", defaultString(operator));
        values.put("UPDATE_TIME", Timestamp.valueOf(now));
        DataSourceDialectSpi.BatchWritePlan plan = new DataSourceDialectSpi.BatchWritePlan(
                TABLE, KEY_COLUMNS, WRITE_COLUMNS, List.of(values),
                DataSourceDialectSpi.BatchWritePlan.WriteOperation.UPSERT, 1, true);
        DataSourceDialectSpi.BatchWriteResult result = collapseWriter.write(plan);
        if (result == null || !result.committed()) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR,
                    "赎回计划写入失败: " + (result == null ? "无返回" : result.errorMessage()));
        }
    }

    private static RedemptionRow mapRow(ResultSet rs) throws SQLException {
        return new RedemptionRow(
                rs.getString("SEQ_NO"),
                rs.getString("SEC_ID"),
                rs.getString("OPEN_TYPE"),
                localDate(rs, "RAISE_START_DATE"),
                localDate(rs, "RAISE_END_DATE"),
                localDate(rs, "VDATE"),
                localDate(rs, "TROP_FUND_NEXT_OPEN_DATE"),
                rs.getString("INPUT_TYPE"),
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

    public record RedemptionRow(String seqNo,
                                String secId,
                                String openType,
                                LocalDate raiseStartDate,
                                LocalDate raiseEndDate,
                                LocalDate vdate,
                                LocalDate tropFundNextOpenDate,
                                String inputType,
                                String createUser,
                                LocalDateTime createTime,
                                String updateUser,
                                LocalDateTime updateTime) {
    }
}
