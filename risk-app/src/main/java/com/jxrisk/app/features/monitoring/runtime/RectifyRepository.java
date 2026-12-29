package com.jxrisk.app.features.monitoring.runtime;

import com.jxrisk.app.platform.config.PlatformDataSource;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * MySQL repository for rectification management tables:
 * {@code li_isup_rectify}, {@code li_isup_rectify_det} and {@code remind_event_list}.
 */
@Repository
@ConditionalOnProperty(name = "features.monitoring.enabled", havingValue = "true", matchIfMissing = true)
public class RectifyRepository {

    public static final String TABLE_RECTIFY = "li_isup_rectify";
    public static final String TABLE_DETAIL = "li_isup_rectify_det";
    public static final String TABLE_REMIND = "remind_event_list";

    private static final String SELECT_RECTIFY =
            "SEQ_NO, RECTIFY_ID, RECTIFY_NAME, CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME, INPUT_TYPE";
    private static final String SELECT_DETAIL =
            "SEQ_NO, SN, RECTIFY_ID, issue_type, issue_source, ISSUE_TEXT, RECTIFY_PLAN, "
                    + "RECTIFY_START_DATE, RECTIFY_END_DATE, RECTIFY_PLAN_IMPL, IS_RECTIFY, "
                    + "RECTIFY_CONTACT, PROOF_MATERIAL, evaluate_sec, IS_RECOGNIZED, SUPERVISION_OPTION, "
                    + "CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME, INPUT_TYPE";
    private static final String SELECT_REMIND =
            "PRIMARY_KEY_ID, ID, REMIND_EVENT, REMIND_USER, REMIND_DEPT, EVENT_STATUS, "
                    + "CREATE_USER, CREATE_DEPT, CREATE_TIME, UPDATE_USER, UPDATE_TIME, INPUT_TYPE";

    private final JdbcTemplate jdbc;

    public RectifyRepository(PlatformDataSource platformDataSource) {
        this.jdbc = platformDataSource.jdbcTemplate();
    }

    public long countRectify(String keyword) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM " + TABLE_RECTIFY + " WHERE 1=1");
        List<Object> args = new ArrayList<>();
        appendKeyword(sql, args, keyword);
        Long total = jdbc.queryForObject(sql.toString(), Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public List<RectifyRow> findRectifyPage(String keyword, int offset, int limit) {
        StringBuilder sql = new StringBuilder("SELECT " + SELECT_RECTIFY + " FROM " + TABLE_RECTIFY + " WHERE 1=1");
        List<Object> args = new ArrayList<>();
        appendKeyword(sql, args, keyword);
        sql.append(" ORDER BY CREATE_TIME DESC, SEQ_NO DESC LIMIT ? OFFSET ?");
        args.add(limit);
        args.add(offset);
        return List.copyOf(jdbc.query(sql.toString(), (rs, rowNum) -> mapRectify(rs), args.toArray()));
    }

    private static void appendKeyword(StringBuilder sql, List<Object> args, String keyword) {
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (SEQ_NO LIKE ? OR RECTIFY_ID LIKE ? OR RECTIFY_NAME LIKE ?)");
            String like = "%" + keyword.trim() + "%";
            args.add(like);
            args.add(like);
            args.add(like);
        }
    }

    public RectifyRow findRectify(String seqNo) {
        if (seqNo == null || seqNo.isBlank()) {
            return null;
        }
        List<RectifyRow> rows = jdbc.query(
                "SELECT " + SELECT_RECTIFY + " FROM " + TABLE_RECTIFY + " WHERE SEQ_NO = ?",
                (rs, rowNum) -> mapRectify(rs), seqNo.trim());
        return rows.isEmpty() ? null : rows.get(0);
    }

    public void insertRectify(RectifyRow r) {
        String sql = "INSERT INTO " + TABLE_RECTIFY + " (" + SELECT_RECTIFY
                + ") VALUES (?,?,?,?,?,?,?,?)";
        jdbc.update(sql, r.seqNo(), r.rectifyId(), r.rectifyName(), r.createUser(),
                timestamp(r.createTime()), r.updateUser(), timestamp(r.updateTime()), r.inputType());
    }

    public void updateRectify(RectifyRow r) {
        String sql = "UPDATE " + TABLE_RECTIFY + " SET RECTIFY_ID=?, RECTIFY_NAME=?, CREATE_USER=?, "
                + "CREATE_TIME=?, UPDATE_USER=?, UPDATE_TIME=?, INPUT_TYPE=? WHERE SEQ_NO=?";
        jdbc.update(sql, r.rectifyId(), r.rectifyName(), r.createUser(),
                timestamp(r.createTime()), r.updateUser(), timestamp(r.updateTime()),
                r.inputType(), r.seqNo());
    }

    public List<RectifyDetailRow> findDetails(String rectifyId) {
        if (rectifyId == null || rectifyId.isBlank()) {
            return List.of();
        }
        return List.copyOf(jdbc.query(
                "SELECT " + SELECT_DETAIL + " FROM " + TABLE_DETAIL
                        + " WHERE RECTIFY_ID = ? ORDER BY SN, SEQ_NO",
                (rs, rowNum) -> mapDetail(rs), rectifyId.trim()));
    }

    public RectifyDetailRow findDetail(String seqNo) {
        if (seqNo == null || seqNo.isBlank()) {
            return null;
        }
        List<RectifyDetailRow> rows = jdbc.query(
                "SELECT " + SELECT_DETAIL + " FROM " + TABLE_DETAIL + " WHERE SEQ_NO = ?",
                (rs, rowNum) -> mapDetail(rs), seqNo.trim());
        return rows.isEmpty() ? null : rows.get(0);
    }

    public void insertDetail(RectifyDetailRow r) {
        String sql = "INSERT INTO " + TABLE_DETAIL + " (" + SELECT_DETAIL + ") VALUES ("
                + "?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
        jdbc.update(sql, r.seqNo(), r.sn(), r.rectifyId(), r.issueType(), r.issueSource(),
                r.issueText(), r.rectifyPlan(), date(r.rectifyStartDate()), date(r.rectifyEndDate()),
                r.rectifyPlanImpl(), r.isRectify(), r.rectifyContact(), r.proofMaterial(),
                r.evaluateSec(), r.isRecognized(), r.supervisionOption(), r.createUser(),
                timestamp(r.createTime()), r.updateUser(), timestamp(r.updateTime()), r.inputType());
    }

    public List<RemindRow> findReminds(String eventStatus, String remindUser,
                                       String remindDept, String keyword) {
        StringBuilder sql = new StringBuilder("SELECT " + SELECT_REMIND + " FROM " + TABLE_REMIND
                + " WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (eventStatus != null && !eventStatus.isBlank()) {
            sql.append(" AND EVENT_STATUS = ?");
            args.add(eventStatus.trim());
        }
        if (remindUser != null && !remindUser.isBlank()) {
            sql.append(" AND REMIND_USER = ?");
            args.add(remindUser.trim());
        }
        if (remindDept != null && !remindDept.isBlank()) {
            sql.append(" AND REMIND_DEPT = ?");
            args.add(remindDept.trim());
        }
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (ID LIKE ? OR REMIND_EVENT LIKE ?)");
            String like = "%" + keyword.trim() + "%";
            args.add(like);
            args.add(like);
        }
        sql.append(" ORDER BY CREATE_TIME DESC, PRIMARY_KEY_ID DESC");
        return List.copyOf(jdbc.query(sql.toString(), (rs, rowNum) -> mapRemind(rs), args.toArray()));
    }

    public void insertRemind(RemindRow r) {
        String sql = "INSERT INTO " + TABLE_REMIND + " (ID, REMIND_EVENT, REMIND_USER, REMIND_DEPT, "
                + "EVENT_STATUS, CREATE_USER, CREATE_DEPT, CREATE_TIME, UPDATE_USER, UPDATE_TIME, INPUT_TYPE) "
                + "VALUES (?,?,?,?,?,?,?,?,?,?,?)";
        jdbc.update(sql, r.id(), r.remindEvent(), r.remindUser(), r.remindDept(), r.eventStatus(),
                r.createUser(), r.createDept(), timestamp(r.createTime()), r.updateUser(),
                timestamp(r.updateTime()), r.inputType());
    }

    private static RectifyRow mapRectify(ResultSet rs) throws SQLException {
        return new RectifyRow(
                rs.getString("SEQ_NO"),
                rs.getString("RECTIFY_ID"),
                rs.getString("RECTIFY_NAME"),
                rs.getString("CREATE_USER"),
                dateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"),
                dateTime(rs, "UPDATE_TIME"),
                rs.getString("INPUT_TYPE"));
    }

    private static RectifyDetailRow mapDetail(ResultSet rs) throws SQLException {
        return new RectifyDetailRow(
                rs.getString("SEQ_NO"),
                rs.getString("SN"),
                rs.getString("RECTIFY_ID"),
                rs.getString("issue_type"),
                rs.getString("issue_source"),
                rs.getString("ISSUE_TEXT"),
                rs.getString("RECTIFY_PLAN"),
                localDate(rs, "RECTIFY_START_DATE"),
                localDate(rs, "RECTIFY_END_DATE"),
                rs.getString("RECTIFY_PLAN_IMPL"),
                rs.getString("IS_RECTIFY"),
                rs.getString("RECTIFY_CONTACT"),
                rs.getString("PROOF_MATERIAL"),
                rs.getString("evaluate_sec"),
                rs.getString("IS_RECOGNIZED"),
                rs.getString("SUPERVISION_OPTION"),
                rs.getString("CREATE_USER"),
                dateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"),
                dateTime(rs, "UPDATE_TIME"),
                rs.getString("INPUT_TYPE"));
    }

    private static RemindRow mapRemind(ResultSet rs) throws SQLException {
        Object pk = rs.getObject("PRIMARY_KEY_ID");
        return new RemindRow(
                pk == null ? null : ((Number) pk).longValue(),
                rs.getString("ID"),
                rs.getString("REMIND_EVENT"),
                rs.getString("REMIND_USER"),
                rs.getString("REMIND_DEPT"),
                rs.getString("EVENT_STATUS"),
                rs.getString("CREATE_USER"),
                rs.getString("CREATE_DEPT"),
                dateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"),
                dateTime(rs, "UPDATE_TIME"),
                rs.getString("INPUT_TYPE"));
    }

    private static LocalDateTime dateTime(ResultSet rs, String column) throws SQLException {
        Timestamp ts = rs.getTimestamp(column);
        return ts == null ? null : ts.toLocalDateTime();
    }

    private static LocalDate localDate(ResultSet rs, String column) throws SQLException {
        Date date = rs.getDate(column);
        return date == null ? null : date.toLocalDate();
    }

    private static Timestamp timestamp(LocalDateTime value) {
        return value == null ? null : Timestamp.valueOf(value);
    }

    private static Date date(LocalDate value) {
        return value == null ? null : Date.valueOf(value);
    }

    public record RectifyRow(
            String seqNo,
            String rectifyId,
            String rectifyName,
            String createUser,
            LocalDateTime createTime,
            String updateUser,
            LocalDateTime updateTime,
            String inputType) {
    }

    public record RectifyDetailRow(
            String seqNo,
            String sn,
            String rectifyId,
            String issueType,
            String issueSource,
            String issueText,
            String rectifyPlan,
            LocalDate rectifyStartDate,
            LocalDate rectifyEndDate,
            String rectifyPlanImpl,
            String isRectify,
            String rectifyContact,
            String proofMaterial,
            String evaluateSec,
            String isRecognized,
            String supervisionOption,
            String createUser,
            LocalDateTime createTime,
            String updateUser,
            LocalDateTime updateTime,
            String inputType) {
    }

    public record RemindRow(
            Long primaryKeyId,
            String id,
            String remindEvent,
            String remindUser,
            String remindDept,
            String eventStatus,
            String createUser,
            String createDept,
            LocalDateTime createTime,
            String updateUser,
            LocalDateTime updateTime,
            String inputType) {
    }
}
