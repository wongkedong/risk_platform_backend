package com.jxrisk.app.platform.download;

import com.jxrisk.app.platform.config.PlatformDataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Download center repository aggregating the current user's {@code export_task}
 * (mapping the legacy column {@code REUSLT_FILE}) and {@code user_download_task} rows.
 */
@Repository
public class DownloadCenterRepository {

    private final JdbcTemplate jdbc;

    public DownloadCenterRepository(PlatformDataSource platformDataSource) {
        this.jdbc = platformDataSource.jdbcTemplate();
    }

    public List<DownloadRecord> findExportTasks(String userId) {
        String sql = "SELECT TASK_ID, FUNCTION_NAME, FUNCTION_CODE, FILE_TYPE, STATUS, REUSLT_FILE, "
                + "FILE_NAME, FILE_SIZE, TOTAL_ROWS, ERROR_CODE, ERROR_MESSAGE, CREATED_TIME, UPDATE_TIME "
                + "FROM export_task WHERE USER_ID = ? AND (DEL_FLAG = 0 OR DEL_FLAG IS NULL) "
                + "ORDER BY CREATED_TIME DESC";
        List<DownloadRecord> records = new ArrayList<>();
        jdbc.query(sql, rs -> {
            String resultFile = rs.getString("REUSLT_FILE");
            records.add(new DownloadRecord(
                    rs.getString("TASK_ID"),
                    "EXPORT",
                    "export_task",
                    rs.getString("FUNCTION_NAME"),
                    rs.getString("FUNCTION_CODE"),
                    rs.getString("FILE_TYPE"),
                    rs.getString("STATUS"),
                    rs.getString("FILE_NAME"),
                    resultFile,
                    resultFile,
                    rs.getString("FILE_SIZE"),
                    nullableLong(rs.getObject("TOTAL_ROWS")),
                    null,
                    null,
                    rs.getString("ERROR_CODE"),
                    rs.getString("ERROR_MESSAGE"),
                    formatTimestamp(rs.getTimestamp("CREATED_TIME")),
                    formatTimestamp(rs.getTimestamp("UPDATE_TIME"))));
        }, userId);
        return List.copyOf(records);
    }

    public List<DownloadRecord> findDownloadTasks(String userId) {
        String sql = "SELECT REQUEST_ID, FILE_NAME, FILE_DATA_SIZE, TOTAL_DATA_SIZE, CURRENT_PROGRESS, "
                + "STATUS, CREATE_TIME, UPDATE_TIME FROM user_download_task WHERE USER_ID = ? "
                + "ORDER BY CREATE_TIME DESC";
        List<DownloadRecord> records = new ArrayList<>();
        jdbc.query(sql, rs -> {
            BigDecimal progress = rs.getBigDecimal("CURRENT_PROGRESS");
            records.add(new DownloadRecord(
                    rs.getString("REQUEST_ID"),
                    "DOWNLOAD",
                    "user_download_task",
                    rs.getString("FILE_NAME"),
                    null,
                    null,
                    rs.getString("STATUS"),
                    rs.getString("FILE_NAME"),
                    null,
                    null,
                    null,
                    nullableLong(rs.getObject("FILE_DATA_SIZE")),
                    nullableLong(rs.getObject("TOTAL_DATA_SIZE")),
                    progress == null ? null : progress.toPlainString(),
                    null,
                    null,
                    formatTimestamp(rs.getTimestamp("CREATE_TIME")),
                    formatTimestamp(rs.getTimestamp("UPDATE_TIME"))));
        }, userId);
        return List.copyOf(records);
    }

    public Optional<String> findExportTaskOwner(String taskId) {
        List<String> owners = jdbc.query("SELECT USER_ID FROM export_task WHERE TASK_ID = ?",
                (rs, rowNum) -> rs.getString("USER_ID"), taskId);
        return owners.stream().filter(java.util.Objects::nonNull).findFirst();
    }

    public Optional<String> findDownloadTaskOwner(String taskId) {
        List<String> owners = jdbc.query("SELECT USER_ID FROM user_download_task WHERE REQUEST_ID = ?",
                (rs, rowNum) -> rs.getString("USER_ID"), taskId);
        return owners.stream().filter(java.util.Objects::nonNull).findFirst();
    }

    public int cancelExportTask(String userId, String taskId) {
        return jdbc.update("UPDATE export_task SET STATUS = 'CANCELLED', UPDATE_TIME = ? "
                        + "WHERE TASK_ID = ? AND USER_ID = ?",
                Timestamp.valueOf(LocalDateTime.now()), taskId, userId);
    }

    public int cancelDownloadTask(String userId, String taskId) {
        return jdbc.update("UPDATE user_download_task SET STATUS = 'cancelled', UPDATE_TIME = ? "
                        + "WHERE REQUEST_ID = ? AND USER_ID = ?",
                Timestamp.valueOf(LocalDateTime.now()), taskId, userId);
    }

    private static Long nullableLong(Object value) {
        if (value == null) {
            return null;
        }
        return value instanceof Number number ? number.longValue() : Long.valueOf(value.toString());
    }

    private static String formatTimestamp(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toLocalDateTime().toString();
    }

    public record DownloadRecord(
            String taskId,
            String taskType,
            String source,
            String name,
            String functionCode,
            String fileType,
            String status,
            String fileName,
            String resultFile,
            String reusltFile,
            String fileSize,
            Long totalRows,
            Long totalDataSize,
            String currentProgress,
            String errorCode,
            String errorMessage,
            String createdAt,
            String updatedAt) {
    }
}
