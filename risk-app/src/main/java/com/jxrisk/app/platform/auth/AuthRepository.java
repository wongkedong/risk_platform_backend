package com.jxrisk.app.platform.auth;

import com.jxrisk.app.platform.config.PlatformDataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * JDBC repository for platform authentication tables:
 * {@code sys_users}, {@code sys_captcha_code}, {@code tm_user_lock} and
 * {@code sys_users_pwd_his}.
 */
@Repository
public class AuthRepository {

    private final JdbcTemplate jdbc;

    public AuthRepository(PlatformDataSource platformDataSource) {
        this.jdbc = platformDataSource.jdbcTemplate();
    }

    public Optional<UserRow> findUser(String userId) {
        if (userId == null || userId.isBlank()) {
            return Optional.empty();
        }
        List<UserRow> rows = jdbc.query(
                "SELECT USERID, ORGID, USERNAME, PASSWORD, STATUS, ADMINFLAG, ERRORTIMES, EFFECTFLAG "
                        + "FROM sys_users WHERE USERID = ?",
                (rs, rowNum) -> mapUser(rs), userId);
        return rows.stream().findFirst();
    }

    public void resetLoginErrors(String userId, Instant now) {
        jdbc.update("UPDATE sys_users SET ERRORTIMES = 0, LASTERRORTIME = NULL, LSTMNTDATE = ? "
                + "WHERE USERID = ?", Timestamp.from(now), userId);
    }

    /**
     * Increments {@code sys_users.ERRORTIMES} and returns the new count, or {@code -1}
     * when the user row does not exist.
     */
    public int incrementErrorTimes(String userId, Instant now) {
        int updated = jdbc.update(
                "UPDATE sys_users SET ERRORTIMES = COALESCE(ERRORTIMES, 0) + 1, LASTERRORTIME = ?, "
                        + "LSTMNTDATE = ? WHERE USERID = ?",
                Timestamp.from(now), Timestamp.from(now), userId);
        if (updated == 0) {
            return -1;
        }
        Integer count = jdbc.queryForObject(
                "SELECT ERRORTIMES FROM sys_users WHERE USERID = ?", Integer.class, userId);
        return count == null ? 1 : count;
    }

    public Optional<LockRow> findActiveLock(String userId) {
        List<LockRow> rows = jdbc.query(
                "SELECT ID, USER_ID, ERROR_COUNT, USER_STATUS, LOCK_START_TIME, LOCK_DURATION, "
                        + "LOCK_END_TIME FROM tm_user_lock WHERE USER_ID = ? AND USER_STATUS = 1 "
                        + "ORDER BY LOCK_END_TIME DESC",
                (rs, rowNum) -> mapLock(rs), userId);
        return rows.stream().findFirst();
    }

    public Optional<LockRow> findLatestLock(String userId) {
        List<LockRow> rows = jdbc.query(
                "SELECT ID, USER_ID, ERROR_COUNT, USER_STATUS, LOCK_START_TIME, LOCK_DURATION, "
                        + "LOCK_END_TIME FROM tm_user_lock WHERE USER_ID = ? ORDER BY TM_CREATETIME DESC",
                (rs, rowNum) -> mapLock(rs), userId);
        return rows.stream().findFirst();
    }

    public void insertLock(String id, String userId, int errorCount, String lockType, String reason,
                           Instant lockStart, int lockDurationMinutes, Instant lockEnd, String ip) {
        Timestamp now = Timestamp.from(Instant.now());
        jdbc.update("INSERT INTO tm_user_lock (ID, USER_ID, ERROR_COUNT, LOCK_TYPE, LOCK_REASON, "
                        + "LOCK_START_TIME, LOCK_DURATION, LOCK_END_TIME, IP_ADDRESS, USER_STATUS, "
                        + "TM_CREATETIME, TM_UPDATETIME) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 1, ?, ?)",
                id, userId, errorCount, lockType, reason, Timestamp.from(lockStart),
                lockDurationMinutes, Timestamp.from(lockEnd), ip, now, now);
    }

    public void updateLockActive(String id, int errorCount, Instant lockStart, int lockDurationMinutes,
                                 Instant lockEnd, String ip) {
        jdbc.update("UPDATE tm_user_lock SET ERROR_COUNT = ?, LOCK_START_TIME = ?, LOCK_DURATION = ?, "
                        + "LOCK_END_TIME = ?, IP_ADDRESS = ?, USER_STATUS = 1, TM_UPDATETIME = ? WHERE ID = ?",
                errorCount, Timestamp.from(lockStart), lockDurationMinutes, Timestamp.from(lockEnd),
                ip, Timestamp.from(Instant.now()), id);
    }

    public void unlockUser(String userId, String reason) {
        Timestamp now = Timestamp.from(Instant.now());
        jdbc.update("UPDATE tm_user_lock SET USER_STATUS = 0, UNLOCK_TIME = ?, UNLOCK_REASON = ?, "
                + "TM_UPDATETIME = ? WHERE USER_ID = ? AND USER_STATUS = 1", now, reason, now, userId);
    }

    public void insertCaptcha(String id, String value, Instant expirationTime) {
        jdbc.update("INSERT INTO sys_captcha_code (id, captcha_value, expiration_time) VALUES (?, ?, ?)",
                id, value, Timestamp.from(expirationTime));
    }

    public Optional<CaptchaRow> findCaptcha(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        List<CaptchaRow> rows = jdbc.query(
                "SELECT id, captcha_value, expiration_time FROM sys_captcha_code WHERE id = ?",
                (rs, rowNum) -> new CaptchaRow(
                        rs.getString("id"),
                        rs.getString("captcha_value"),
                        toInstant(rs.getTimestamp("expiration_time"))),
                id);
        return rows.stream().findFirst();
    }

    public void deleteCaptcha(String id) {
        jdbc.update("DELETE FROM sys_captcha_code WHERE id = ?", id);
    }

    public List<PasswordHistoryRow> findPasswordHistory(String userId) {
        return jdbc.query(
                "SELECT USERID, PWD, TIMES FROM sys_users_pwd_his WHERE USERID = ?",
                (rs, rowNum) -> new PasswordHistoryRow(
                        rs.getString("USERID"), rs.getString("PWD"), rs.getString("TIMES")),
                userId);
    }

    public void insertPasswordHistory(String userId, String passwordHash, String times) {
        jdbc.update("INSERT INTO sys_users_pwd_his (USERID, PWD, TIMES) VALUES (?, ?, ?)",
                userId, passwordHash, times);
    }

    public void updatePassword(String userId, String passwordHash, Instant now) {
        Timestamp timestamp = Timestamp.from(now);
        jdbc.update("UPDATE sys_users SET PASSWORD = ?, pwchangedate = ?, changePwdDate = ?, "
                + "LSTMNTDATE = ? WHERE USERID = ?", passwordHash, timestamp, timestamp, timestamp, userId);
    }

    private static UserRow mapUser(ResultSet rs) throws SQLException {
        return new UserRow(
                rs.getString("USERID"),
                rs.getString("ORGID"),
                rs.getString("USERNAME"),
                rs.getString("PASSWORD"),
                nullableInt(rs, "STATUS"),
                rs.getString("ADMINFLAG"),
                nullableInt(rs, "ERRORTIMES"),
                rs.getString("EFFECTFLAG"));
    }

    private static LockRow mapLock(ResultSet rs) throws SQLException {
        return new LockRow(
                rs.getString("ID"),
                rs.getString("USER_ID"),
                nullableInt(rs, "ERROR_COUNT"),
                nullableInt(rs, "USER_STATUS"),
                toInstant(rs.getTimestamp("LOCK_START_TIME")),
                nullableInt(rs, "LOCK_DURATION"),
                toInstant(rs.getTimestamp("LOCK_END_TIME")));
    }

    private static Integer nullableInt(ResultSet rs, String column) throws SQLException {
        Object value = rs.getObject(column);
        if (value == null) {
            return null;
        }
        return value instanceof Number number ? number.intValue() : Integer.valueOf(value.toString());
    }

    private static Instant toInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }

    public record UserRow(String userId, String orgId, String username, String password,
                          Integer status, String adminFlag, Integer errorTimes, String effectFlag) {
    }

    public record LockRow(String id, String userId, Integer errorCount, Integer userStatus,
                          Instant lockStartTime, Integer lockDuration, Instant lockEndTime) {
    }

    public record CaptchaRow(String id, String value, Instant expirationTime) {
    }

    public record PasswordHistoryRow(String userId, String password, String times) {
    }
}
