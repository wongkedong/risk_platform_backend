package com.jxrisk.app.platform.bizdate;

import com.jxrisk.app.platform.config.PlatformDataSource;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Repository for the twin platform business-date tables {@code sys_date} and {@code jxu_sys_date}.
 */
@Repository
public class BizDateRepository {

    public static final String SYSTEM_CODE_ALL = "ALL";

    private final JdbcTemplate jdbc;

    public BizDateRepository(PlatformDataSource platformDataSource) {
        this.jdbc = platformDataSource.jdbcTemplate();
    }

    public Optional<LocalDate> findSysDate() {
        List<LocalDate> dates = jdbc.query(
                "SELECT CUR_DATE FROM sys_date WHERE SYSTEM_CODE = ? ORDER BY CUR_DATE DESC",
                (rs, rowNum) -> toLocalDate(rs.getTimestamp("CUR_DATE")),
                SYSTEM_CODE_ALL);
        return dates.stream().filter(java.util.Objects::nonNull).findFirst();
    }

    public Optional<LocalDate> findJxuSysDate() {
        List<LocalDate> all = jdbc.query(
                "SELECT APP_DATE FROM jxu_sys_date WHERE APP_CODE = ?",
                (rs, rowNum) -> toLocalDate(rs.getTimestamp("APP_DATE")),
                SYSTEM_CODE_ALL);
        Optional<LocalDate> fromAll = all.stream().filter(java.util.Objects::nonNull).findFirst();
        if (fromAll.isPresent()) {
            return fromAll;
        }
        List<LocalDate> any = jdbc.query(
                "SELECT APP_DATE FROM jxu_sys_date ORDER BY APP_CODE",
                (rs, rowNum) -> toLocalDate(rs.getTimestamp("APP_DATE")));
        return any.stream().filter(java.util.Objects::nonNull).findFirst();
    }

    public void updateSysDate(LocalDate targetDate, String operator) {
        Timestamp timestamp = Timestamp.valueOf(targetDate.atStartOfDay());
        int updated = jdbc.update(
                "UPDATE sys_date SET CUR_DATE = ? WHERE SYSTEM_CODE = ?",
                timestamp, SYSTEM_CODE_ALL);
        if (updated > 0) {
            return;
        }
        String user = operator == null || operator.isBlank() ? "system" : operator;
        try {
            jdbc.update("INSERT INTO sys_date (CUR_DATE, SYSTEM_CODE, CREATE_USER, CREATE_DEPT, "
                            + "CREATE_TIME, UPDATE_USER, UPDATE_TIME) VALUES (?, ?, ?, NULL, ?, ?, ?)",
                    timestamp, SYSTEM_CODE_ALL, user, timestamp, user, timestamp);
        } catch (DataAccessException ex) {
            jdbc.update("INSERT INTO sys_date (CUR_DATE, SYSTEM_CODE) VALUES (?, ?)",
                    timestamp, SYSTEM_CODE_ALL);
        }
    }

    public void updateJxuSysDate(LocalDate targetDate) {
        Timestamp timestamp = Timestamp.valueOf(targetDate.atStartOfDay());
        int updated = jdbc.update("UPDATE jxu_sys_date SET APP_DATE = ?", timestamp);
        if (updated > 0) {
            return;
        }
        jdbc.update("INSERT INTO jxu_sys_date (APP_CODE, APP_DATE) VALUES (?, ?)",
                SYSTEM_CODE_ALL, timestamp);
    }

    private static LocalDate toLocalDate(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toLocalDateTime().toLocalDate();
    }
}
