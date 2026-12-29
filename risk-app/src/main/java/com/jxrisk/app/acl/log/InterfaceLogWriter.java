package com.jxrisk.app.acl.log;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;

/**
 * Writes sanitized interface log rows to {@code jxd_interfacelog}. {@code endtime} is always
 * non-null because the legacy partitioned table uses (seq_no, endtime) as its key.
 */
@Component
public class InterfaceLogWriter {

    private static final Logger log = LoggerFactory.getLogger(InterfaceLogWriter.class);

    private static final String INSERT_SQL =
            "INSERT INTO jxd_interfacelog "
                    + "(curstatus, endtime, errormsg, exeuser, sourceid, starttime, read_num, classify, req_msg) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private final DataSource dataSource;
    private final SensitiveLogSanitizer sanitizer;

    public InterfaceLogWriter(@Qualifier("aclDataSource") DataSource dataSource,
                              SensitiveLogSanitizer sanitizer) {
        this.dataSource = dataSource;
        this.sanitizer = sanitizer;
    }

    public void write(LogEntry entry) {
        if (entry == null) {
            return;
        }
        Instant start = entry.startTime() == null ? Instant.now() : entry.startTime();
        // endtime is mandatory for the annual RANGE partitioned legacy table.
        Instant end = entry.endTime() == null || entry.endTime().isBefore(start) ? Instant.now() : entry.endTime();
        if (end == null) {
            end = Instant.now();
        }
        String sanitizedReqMsg = sanitizer.sanitize(entry.requestPayload());
        String sanitizedError = sanitizer.sanitizeMessage(entry.errorMessage());
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(INSERT_SQL)) {
            ps.setInt(1, entry.success() ? 1 : 0);
            ps.setTimestamp(2, Timestamp.from(end));
            ps.setString(3, sanitizedError);
            ps.setString(4, entry.executeUser());
            ps.setString(5, entry.sourceId());
            ps.setTimestamp(6, Timestamp.from(start));
            ps.setLong(7, entry.readNum());
            ps.setString(8, entry.classify());
            ps.setString(9, sanitizedReqMsg);
            ps.executeUpdate();
        } catch (SQLException ex) {
            log.warn("写入 jxd_interfacelog 失败: {}", ex.getMessage());
        }
    }

    public record LogEntry(
            boolean success,
            Instant startTime,
            Instant endTime,
            String errorMessage,
            String executeUser,
            String sourceId,
            long readNum,
            String classify,
            Object requestPayload) {
    }
}
