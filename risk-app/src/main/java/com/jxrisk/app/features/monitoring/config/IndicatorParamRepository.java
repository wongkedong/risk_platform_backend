package com.jxrisk.app.features.monitoring.config;

import com.jxrisk.app.platform.config.PlatformDataSource;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

/**
 * MySQL repository for indicator parameters:
 * {@code li_isup_indicator_para}, {@code li_isup_indicator_para_dtl} and
 * {@code li_isup_fix_recode}.
 *
 * <p>{@code li_isup_indicator_para_dtl} exists in both MySQL and ClickHouse (the ClickHouse
 * table is a one-column {@code TinyLog} table), therefore all SQL in this repository is
 * explicitly executed against {@link PlatformDataSource} (MySQL). The historical table
 * spelling {@code li_isup_fix_recode} is preserved verbatim.</p>
 */
@Repository
@ConditionalOnProperty(name = "features.monitoring.enabled", havingValue = "true", matchIfMissing = true)
public class IndicatorParamRepository {

    public static final String TABLE_PARA = "li_isup_indicator_para";
    public static final String TABLE_DTL = "li_isup_indicator_para_dtl";
    public static final String TABLE_FIX = "li_isup_fix_recode";
    public static final String DATA_SOURCE = "platformMysql";

    private static final String SELECT_PARA =
            "PARA_CODE, PARA_NAME, IS_FORBID, FORBID_ENUM, CREATE_USER, CREATE_DEPT, CREATE_TIME, "
                    + "UPDATE_USER, UPDATE_TIME, MODEL_CODE, MODEL_VALUE, IS_UP_REDIS, PARAM_DATA_TYPE";
    private static final String SELECT_DTL =
            "PARA_CODE, PARA_GRANULARITY, PARA_DISPLAY_TYPE, CONTENT, REDIS_FIELD, IS_FRESH_CAN_TRD, "
                    + "CREATE_USER, CREATE_DEPT, CREATE_TIME, UPDATE_USER, UPDATE_TIME";
    private static final String SELECT_FIX =
            "PARA_CODE, CONTENT, VALID_DATE, NOTIFY_DATE, CREATE_USER, CREATE_DEPT, CREATE_TIME, "
                    + "UPDATE_USER, UPDATE_TIME";

    private final JdbcTemplate jdbc;

    public IndicatorParamRepository(PlatformDataSource platformDataSource) {
        this.jdbc = platformDataSource.jdbcTemplate();
    }

    public List<ParamRow> findParams() {
        return List.copyOf(jdbc.query(
                "SELECT " + SELECT_PARA + " FROM " + TABLE_PARA + " ORDER BY PARA_CODE",
                (rs, rowNum) -> mapParam(rs)));
    }

    public ParamRow findParam(String paraCode) {
        if (paraCode == null || paraCode.isBlank()) {
            return null;
        }
        List<ParamRow> rows = jdbc.query(
                "SELECT " + SELECT_PARA + " FROM " + TABLE_PARA + " WHERE PARA_CODE = ?",
                (rs, rowNum) -> mapParam(rs), paraCode.trim());
        return rows.isEmpty() ? null : rows.get(0);
    }

    public void insertParam(ParamRow r) {
        String sql = "INSERT INTO " + TABLE_PARA + " (" + SELECT_PARA + ") VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)";
        jdbc.update(sql, r.paraCode(), r.paraName(), r.isForbid(), r.forbidEnum(),
                r.createUser(), r.createDept(), IndicatorRepository.timestamp(r.createTime()),
                r.updateUser(), IndicatorRepository.timestamp(r.updateTime()),
                r.modelCode(), r.modelValue(), r.isUpRedis(), r.paramDataType());
    }

    public void updateParam(ParamRow r) {
        String sql = "UPDATE " + TABLE_PARA + " SET PARA_NAME=?, IS_FORBID=?, FORBID_ENUM=?, "
                + "CREATE_USER=?, CREATE_DEPT=?, CREATE_TIME=?, UPDATE_USER=?, UPDATE_TIME=?, "
                + "MODEL_CODE=?, MODEL_VALUE=?, IS_UP_REDIS=?, PARAM_DATA_TYPE=? WHERE PARA_CODE=?";
        jdbc.update(sql, r.paraName(), r.isForbid(), r.forbidEnum(),
                r.createUser(), r.createDept(), IndicatorRepository.timestamp(r.createTime()),
                r.updateUser(), IndicatorRepository.timestamp(r.updateTime()),
                r.modelCode(), r.modelValue(), r.isUpRedis(), r.paramDataType(), r.paraCode());
    }

    public List<DetailRow> findDetails(String paraCode) {
        if (paraCode == null || paraCode.isBlank()) {
            return List.of();
        }
        return List.copyOf(jdbc.query(
                "SELECT " + SELECT_DTL + " FROM " + TABLE_DTL + " WHERE PARA_CODE = ? "
                        + "ORDER BY PARA_GRANULARITY",
                (rs, rowNum) -> mapDetail(rs), paraCode.trim()));
    }

    public List<DetailRow> findAllDetails() {
        return List.copyOf(jdbc.query(
                "SELECT " + SELECT_DTL + " FROM " + TABLE_DTL + " ORDER BY PARA_CODE, PARA_GRANULARITY",
                (rs, rowNum) -> mapDetail(rs)));
    }

    public DetailRow findDetail(String paraCode, String granularity) {
        if (paraCode == null || paraCode.isBlank() || granularity == null || granularity.isBlank()) {
            return null;
        }
        List<DetailRow> rows = jdbc.query(
                "SELECT " + SELECT_DTL + " FROM " + TABLE_DTL
                        + " WHERE PARA_CODE = ? AND PARA_GRANULARITY = ?",
                (rs, rowNum) -> mapDetail(rs), paraCode.trim(), granularity.trim());
        return rows.isEmpty() ? null : rows.get(0);
    }

    public void insertDetail(DetailRow r) {
        String sql = "INSERT INTO " + TABLE_DTL + " (" + SELECT_DTL + ") VALUES (?,?,?,?,?,?,?,?,?,?,?)";
        jdbc.update(sql, r.paraCode(), r.paraGranularity(), r.paraDisplayType(), r.content(),
                r.redisField(), r.isFreshCanTrd(), r.createUser(), r.createDept(),
                IndicatorRepository.timestamp(r.createTime()), r.updateUser(),
                IndicatorRepository.timestamp(r.updateTime()));
    }

    public void updateDetail(DetailRow r) {
        String sql = "UPDATE " + TABLE_DTL + " SET PARA_DISPLAY_TYPE=?, CONTENT=?, REDIS_FIELD=?, "
                + "IS_FRESH_CAN_TRD=?, CREATE_USER=?, CREATE_DEPT=?, CREATE_TIME=?, UPDATE_USER=?, "
                + "UPDATE_TIME=? WHERE PARA_CODE=? AND PARA_GRANULARITY=?";
        jdbc.update(sql, r.paraDisplayType(), r.content(), r.redisField(), r.isFreshCanTrd(),
                r.createUser(), r.createDept(), IndicatorRepository.timestamp(r.createTime()),
                r.updateUser(), IndicatorRepository.timestamp(r.updateTime()),
                r.paraCode(), r.paraGranularity());
    }

    public List<FixRecordRow> findFixRecords(String paraCode) {
        if (paraCode == null || paraCode.isBlank()) {
            return List.of();
        }
        return List.copyOf(jdbc.query(
                "SELECT " + SELECT_FIX + " FROM " + TABLE_FIX + " WHERE PARA_CODE = ? "
                        + "ORDER BY VALID_DATE DESC",
                (rs, rowNum) -> mapFix(rs), paraCode.trim()));
    }

    public FixRecordRow findFixRecord(String paraCode, LocalDateTime validDate) {
        if (paraCode == null || paraCode.isBlank() || validDate == null) {
            return null;
        }
        List<FixRecordRow> rows = jdbc.query(
                "SELECT " + SELECT_FIX + " FROM " + TABLE_FIX
                        + " WHERE PARA_CODE = ? AND VALID_DATE = ?",
                (rs, rowNum) -> mapFix(rs), paraCode.trim(), Timestamp.valueOf(validDate));
        return rows.isEmpty() ? null : rows.get(0);
    }

    public void insertFixRecord(FixRecordRow r) {
        String sql = "INSERT INTO " + TABLE_FIX + " (" + SELECT_FIX + ") VALUES (?,?,?,?,?,?,?,?,?)";
        jdbc.update(sql, r.paraCode(), r.content(), IndicatorRepository.timestamp(r.validDate()),
                IndicatorRepository.timestamp(r.notifyDate()), r.createUser(), r.createDept(),
                IndicatorRepository.timestamp(r.createTime()), r.updateUser(),
                IndicatorRepository.timestamp(r.updateTime()));
    }

    public void updateFixRecord(FixRecordRow r) {
        String sql = "UPDATE " + TABLE_FIX + " SET CONTENT=?, NOTIFY_DATE=?, CREATE_USER=?, "
                + "CREATE_DEPT=?, CREATE_TIME=?, UPDATE_USER=?, UPDATE_TIME=? "
                + "WHERE PARA_CODE=? AND VALID_DATE=?";
        jdbc.update(sql, r.content(), IndicatorRepository.timestamp(r.notifyDate()),
                r.createUser(), r.createDept(), IndicatorRepository.timestamp(r.createTime()),
                r.updateUser(), IndicatorRepository.timestamp(r.updateTime()),
                r.paraCode(), IndicatorRepository.timestamp(r.validDate()));
    }

    private static ParamRow mapParam(ResultSet rs) throws SQLException {
        return new ParamRow(
                rs.getString("PARA_CODE"),
                rs.getString("PARA_NAME"),
                rs.getString("IS_FORBID"),
                rs.getString("FORBID_ENUM"),
                rs.getString("CREATE_USER"),
                rs.getString("CREATE_DEPT"),
                IndicatorRepository.dateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"),
                IndicatorRepository.dateTime(rs, "UPDATE_TIME"),
                rs.getString("MODEL_CODE"),
                rs.getString("MODEL_VALUE"),
                rs.getString("IS_UP_REDIS"),
                rs.getString("PARAM_DATA_TYPE"));
    }

    private static DetailRow mapDetail(ResultSet rs) throws SQLException {
        return new DetailRow(
                rs.getString("PARA_CODE"),
                rs.getString("PARA_GRANULARITY"),
                rs.getString("PARA_DISPLAY_TYPE"),
                rs.getString("CONTENT"),
                rs.getString("REDIS_FIELD"),
                rs.getString("IS_FRESH_CAN_TRD"),
                rs.getString("CREATE_USER"),
                rs.getString("CREATE_DEPT"),
                IndicatorRepository.dateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"),
                IndicatorRepository.dateTime(rs, "UPDATE_TIME"));
    }

    private static FixRecordRow mapFix(ResultSet rs) throws SQLException {
        return new FixRecordRow(
                rs.getString("PARA_CODE"),
                rs.getString("CONTENT"),
                IndicatorRepository.dateTime(rs, "VALID_DATE"),
                IndicatorRepository.dateTime(rs, "NOTIFY_DATE"),
                rs.getString("CREATE_USER"),
                rs.getString("CREATE_DEPT"),
                IndicatorRepository.dateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"),
                IndicatorRepository.dateTime(rs, "UPDATE_TIME"));
    }

    public record ParamRow(
            String paraCode,
            String paraName,
            String isForbid,
            String forbidEnum,
            String createUser,
            String createDept,
            LocalDateTime createTime,
            String updateUser,
            LocalDateTime updateTime,
            String modelCode,
            String modelValue,
            String isUpRedis,
            String paramDataType) {
    }

    public record DetailRow(
            String paraCode,
            String paraGranularity,
            String paraDisplayType,
            String content,
            String redisField,
            String isFreshCanTrd,
            String createUser,
            String createDept,
            LocalDateTime createTime,
            String updateUser,
            LocalDateTime updateTime) {
    }

    public record FixRecordRow(
            String paraCode,
            String content,
            LocalDateTime validDate,
            LocalDateTime notifyDate,
            String createUser,
            String createDept,
            LocalDateTime createTime,
            String updateUser,
            LocalDateTime updateTime) {
    }
}
