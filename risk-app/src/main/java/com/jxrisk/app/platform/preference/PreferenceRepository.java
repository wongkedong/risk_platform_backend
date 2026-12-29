package com.jxrisk.app.platform.preference;

import com.jxrisk.app.platform.config.PlatformDataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Repository for per-user preferences: {@code sys_table_sort} and
 * {@code li_user_search_condition}. Every query is scoped by the authenticated user ID.
 */
@Repository
public class PreferenceRepository {

    private final JdbcTemplate jdbc;

    public PreferenceRepository(PlatformDataSource platformDataSource) {
        this.jdbc = platformDataSource.jdbcTemplate();
    }

    public Optional<String> findTableSort(String userId, String tableId) {
        List<String> rows = jdbc.query(
                "SELECT columns FROM sys_table_sort WHERE user_id = ? AND table_id = ?",
                (rs, rowNum) -> rs.getString("columns"),
                userId, tableId);
        return rows.stream().filter(java.util.Objects::nonNull).findFirst();
    }

    public void saveTableSort(String userId, String tableId, String columns) {
        int updated = jdbc.update(
                "UPDATE sys_table_sort SET columns = ? WHERE user_id = ? AND table_id = ?",
                columns, userId, tableId);
        if (updated > 0) {
            return;
        }
        jdbc.update("INSERT INTO sys_table_sort (user_id, table_id, columns) VALUES (?, ?, ?)",
                userId, tableId, columns);
    }

    public Optional<String> findSearchCondition(String userId, String formId) {
        List<String> rows = jdbc.query(
                "SELECT `JSON` FROM li_user_search_condition WHERE FORM_ID = ? AND USER_NAME = ? "
                        + "ORDER BY ID DESC",
                (rs, rowNum) -> rs.getString("JSON"),
                formId, userId);
        return rows.stream().filter(java.util.Objects::nonNull).findFirst();
    }

    public void saveSearchCondition(String userId, String formId, String json) {
        LocalDateTime now = LocalDateTime.now();
        Timestamp timestamp = Timestamp.valueOf(now);
        String user = userId == null || userId.isBlank() ? "system" : userId;
        int updated = jdbc.update(
                "UPDATE li_user_search_condition SET `JSON` = ?, UPDATE_USER = ?, UPDATE_TIME = ? "
                        + "WHERE FORM_ID = ? AND USER_NAME = ?",
                json, user, timestamp, formId, user);
        if (updated > 0) {
            return;
        }
        jdbc.update("INSERT INTO li_user_search_condition (FORM_ID, USER_NAME, `JSON`, "
                        + "CREATE_USER, CREATE_DEPT, CREATE_TIME, UPDATE_USER, UPDATE_TIME) "
                        + "VALUES (?, ?, ?, ?, NULL, ?, ?, ?)",
                formId, user, json, user, timestamp, user, timestamp);
    }
}
