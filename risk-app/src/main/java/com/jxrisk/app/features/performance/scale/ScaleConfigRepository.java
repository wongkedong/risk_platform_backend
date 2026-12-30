package com.jxrisk.app.features.performance.scale;

import com.jxrisk.app.platform.config.PlatformDataSource;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * MySQL repository for {@code user_scale_config}. All 11 columns are mapped explicitly
 * and the 6 non-null columns without defaults are always populated by the service.
 */
@Repository
@ConditionalOnProperty(name = "features.performance.enabled", havingValue = "true", matchIfMissing = true)
public class ScaleConfigRepository {

    public static final String TABLE = "user_scale_config";

    private static final String SELECT_COLUMNS =
            "ID, USER_ID, CONFIG_NAME, INTERVAL_TYPE, THRESHOLDS, BUCKETING_RESULT, "
                    + "CREATE_USER, CREATE_DEPT, CREATE_TIME, UPDATE_USER, UPDATE_TIME";

    private final JdbcTemplate jdbc;

    public ScaleConfigRepository(PlatformDataSource platformDataSource) {
        this.jdbc = platformDataSource.jdbcTemplate();
    }

    public List<ScaleConfigRow> findAll(String userId) {
        StringBuilder sql = new StringBuilder("SELECT " + SELECT_COLUMNS + " FROM " + TABLE);
        List<Object> args = new ArrayList<>();
        if (userId != null && !userId.isBlank()) {
            sql.append(" WHERE USER_ID = ?");
            args.add(userId.trim());
        }
        sql.append(" ORDER BY USER_ID, ID");
        return List.copyOf(jdbc.query(sql.toString(),
                (rs, rowNum) -> mapRow(rs), args.toArray()));
    }

    public ScaleConfigRow findById(long id) {
        List<ScaleConfigRow> rows = jdbc.query(
                "SELECT " + SELECT_COLUMNS + " FROM " + TABLE + " WHERE ID = ?",
                (rs, rowNum) -> mapRow(rs), id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public long insert(ScaleConfigRow row) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO " + TABLE + " (USER_ID, CONFIG_NAME, INTERVAL_TYPE, THRESHOLDS, "
                            + "BUCKETING_RESULT, CREATE_USER, CREATE_DEPT, CREATE_TIME, UPDATE_USER, UPDATE_TIME) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, row.userId());
            ps.setString(2, row.configName());
            ps.setString(3, row.intervalType());
            ps.setString(4, row.thresholds());
            ps.setString(5, row.bucketingResult());
            ps.setString(6, row.createUser());
            ps.setString(7, row.createDept());
            ps.setTimestamp(8, Timestamp.valueOf(row.createTime()));
            ps.setString(9, row.updateUser());
            ps.setTimestamp(10, Timestamp.valueOf(row.updateTime()));
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("Failed to obtain generated id for user_scale_config");
        }
        return key.longValue();
    }

    public int update(ScaleConfigRow row) {
        return jdbc.update(
                "UPDATE " + TABLE + " SET USER_ID = ?, CONFIG_NAME = ?, INTERVAL_TYPE = ?, THRESHOLDS = ?, "
                        + "BUCKETING_RESULT = ?, UPDATE_USER = ?, UPDATE_TIME = ? WHERE ID = ?",
                row.userId(), row.configName(), row.intervalType(), row.thresholds(),
                row.bucketingResult(), row.updateUser(), Timestamp.valueOf(row.updateTime()), row.id());
    }

    public int delete(long id) {
        return jdbc.update("DELETE FROM " + TABLE + " WHERE ID = ?", id);
    }

    private static ScaleConfigRow mapRow(ResultSet rs) throws SQLException {
        return new ScaleConfigRow(
                rs.getLong("ID"),
                rs.getString("USER_ID"),
                rs.getString("CONFIG_NAME"),
                rs.getString("INTERVAL_TYPE"),
                rs.getString("THRESHOLDS"),
                rs.getString("BUCKETING_RESULT"),
                rs.getString("CREATE_USER"),
                rs.getString("CREATE_DEPT"),
                dateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"),
                dateTime(rs, "UPDATE_TIME"));
    }

    private static LocalDateTime dateTime(ResultSet rs, String column) throws SQLException {
        Timestamp ts = rs.getTimestamp(column);
        return ts == null ? null : ts.toLocalDateTime();
    }

    public record ScaleConfigRow(
            Long id,
            String userId,
            String configName,
            String intervalType,
            String thresholds,
            String bucketingResult,
            String createUser,
            String createDept,
            LocalDateTime createTime,
            String updateUser,
            LocalDateTime updateTime) {

        public ScaleConfigRow withId(long newId) {
            return new ScaleConfigRow(newId, userId, configName, intervalType, thresholds, bucketingResult,
                    createUser, createDept, createTime, updateUser, updateTime);
        }
    }
}
