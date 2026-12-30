package com.jxrisk.app.features.performance.report;

import com.jxrisk.app.platform.config.PlatformDataSource;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * MySQL repository for the report card family:
 * {@code ptl_card_info} (18 columns), {@code ptl_card_comment_info} (11 columns) and
 * {@code ptl_current_card_form_cols} (9 columns).
 */
@Repository
@ConditionalOnProperty(name = "features.performance.enabled", havingValue = "true", matchIfMissing = true)
public class ReportCardRepository {

    public static final String TABLE_CARD = "ptl_card_info";
    public static final String TABLE_COMMENT = "ptl_card_comment_info";
    public static final String TABLE_FORM_COLS = "ptl_current_card_form_cols";

    private static final String SELECT_CARD_COLUMNS =
            "CARD_ID, CARD_NAME, CARD_TYPE_1, CARD_TYPE_2, URL, THUMBNAIL_URL, WIDTH, HEIGHT, "
                    + "CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME, FILTER_DISPLAY_FIELD, "
                    + "FILTER_FIELD_TYPE, CARD_TIPS, CREATE_DEPT, CAN_SET_DISPLAY_FIELD, CARD_DISPLAY_TYPE";

    private static final String SELECT_COMMENT_COLUMNS =
            "SEQ_NO, REPORT_ID, CARD_ID, CARD_PROP, COMMENT, CREATE_USER, CREATE_TIME, UPDATE_USER, "
                    + "UPDATE_TIME, CREATE_DEPT, REMARK";

    private static final String SELECT_FORM_COLS_COLUMNS =
            "CURRENT_CARD_ID, FORM_COLS, FORM_COLS_NAME, CREATE_USER, CREATE_DEPT, CREATE_TIME, "
                    + "UPDATE_USER, UPDATE_TIME, TYPE";

    private final JdbcTemplate jdbc;

    public ReportCardRepository(PlatformDataSource platformDataSource) {
        this.jdbc = platformDataSource.jdbcTemplate();
    }

    // ------------------------------------------------------------------ cards

    public List<CardRow> findCards(String cardType1, String keyword) {
        StringBuilder sql = new StringBuilder("SELECT " + SELECT_CARD_COLUMNS + " FROM " + TABLE_CARD
                + " WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (notBlank(cardType1)) {
            sql.append(" AND CARD_TYPE_1 = ?");
            args.add(cardType1.trim());
        }
        if (notBlank(keyword)) {
            sql.append(" AND (CARD_NAME LIKE ? OR CARD_ID LIKE ?)");
            String like = "%" + keyword.trim() + "%";
            args.add(like);
            args.add(like);
        }
        sql.append(" ORDER BY CREATE_TIME, CARD_ID");
        return List.copyOf(jdbc.query(sql.toString(), (rs, rowNum) -> mapCard(rs), args.toArray()));
    }

    public CardRow findCardById(String cardId) {
        List<CardRow> rows = jdbc.query(
                "SELECT " + SELECT_CARD_COLUMNS + " FROM " + TABLE_CARD + " WHERE CARD_ID = ?",
                (rs, rowNum) -> mapCard(rs), cardId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public int insertCard(CardRow row) {
        return jdbc.update(
                "INSERT INTO " + TABLE_CARD + " (CARD_ID, CARD_NAME, CARD_TYPE_1, CARD_TYPE_2, URL, "
                        + "THUMBNAIL_URL, WIDTH, HEIGHT, CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME, "
                        + "FILTER_DISPLAY_FIELD, FILTER_FIELD_TYPE, CARD_TIPS, CREATE_DEPT, "
                        + "CAN_SET_DISPLAY_FIELD, CARD_DISPLAY_TYPE) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                row.cardId(),
                row.cardName(),
                row.cardType1(),
                row.cardType2(),
                row.url(),
                row.thumbnailUrl(),
                row.width(),
                row.height(),
                row.createUser(),
                timestamp(row.createTime()),
                row.updateUser(),
                timestamp(row.updateTime()),
                row.filterDisplayField(),
                row.filterFieldType(),
                row.cardTips(),
                row.createDept(),
                row.canSetDisplayField(),
                row.cardDisplayType());
    }

    public int updateCard(CardRow row) {
        return jdbc.update(
                "UPDATE " + TABLE_CARD + " SET CARD_NAME = ?, CARD_TYPE_1 = ?, CARD_TYPE_2 = ?, URL = ?, "
                        + "THUMBNAIL_URL = ?, WIDTH = ?, HEIGHT = ?, UPDATE_USER = ?, UPDATE_TIME = ?, "
                        + "FILTER_DISPLAY_FIELD = ?, FILTER_FIELD_TYPE = ?, CARD_TIPS = ?, CREATE_DEPT = ?, "
                        + "CAN_SET_DISPLAY_FIELD = ?, CARD_DISPLAY_TYPE = ? WHERE CARD_ID = ?",
                row.cardName(),
                row.cardType1(),
                row.cardType2(),
                row.url(),
                row.thumbnailUrl(),
                row.width(),
                row.height(),
                row.updateUser(),
                timestamp(row.updateTime()),
                row.filterDisplayField(),
                row.filterFieldType(),
                row.cardTips(),
                row.createDept(),
                row.canSetDisplayField(),
                row.cardDisplayType(),
                row.cardId());
    }

    public int deleteCard(String cardId) {
        return jdbc.update("DELETE FROM " + TABLE_CARD + " WHERE CARD_ID = ?", cardId);
    }

    // ------------------------------------------------------------------ comments

    public List<CommentRow> findComments(String cardId, String reportId) {
        StringBuilder sql = new StringBuilder("SELECT " + SELECT_COMMENT_COLUMNS + " FROM " + TABLE_COMMENT
                + " WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (notBlank(cardId)) {
            sql.append(" AND CARD_ID = ?");
            args.add(cardId.trim());
        }
        if (notBlank(reportId)) {
            sql.append(" AND REPORT_ID = ?");
            args.add(reportId.trim());
        }
        sql.append(" ORDER BY CREATE_TIME, SEQ_NO");
        return List.copyOf(jdbc.query(sql.toString(), (rs, rowNum) -> mapComment(rs), args.toArray()));
    }

    public CommentRow findCommentById(String seqNo) {
        List<CommentRow> rows = jdbc.query(
                "SELECT " + SELECT_COMMENT_COLUMNS + " FROM " + TABLE_COMMENT + " WHERE SEQ_NO = ?",
                (rs, rowNum) -> mapComment(rs), seqNo);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public int insertComment(CommentRow row) {
        return jdbc.update(
                "INSERT INTO " + TABLE_COMMENT + " (SEQ_NO, REPORT_ID, CARD_ID, CARD_PROP, COMMENT, "
                        + "CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME, CREATE_DEPT, REMARK) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                row.seqNo(),
                row.reportId(),
                row.cardId(),
                row.cardProp(),
                row.comment(),
                row.createUser(),
                timestamp(row.createTime()),
                row.updateUser(),
                timestamp(row.updateTime()),
                row.createDept(),
                row.remark());
    }

    public int deleteComment(String seqNo) {
        return jdbc.update("DELETE FROM " + TABLE_COMMENT + " WHERE SEQ_NO = ?", seqNo);
    }

    // ------------------------------------------------------------------ form cols

    public List<FormColsRow> findAllFormCols() {
        return List.copyOf(jdbc.query(
                "SELECT " + SELECT_FORM_COLS_COLUMNS + " FROM " + TABLE_FORM_COLS
                        + " ORDER BY CREATE_TIME, CURRENT_CARD_ID",
                (rs, rowNum) -> mapFormCols(rs)));
    }

    public FormColsRow findFormColsById(String currentCardId) {
        List<FormColsRow> rows = jdbc.query(
                "SELECT " + SELECT_FORM_COLS_COLUMNS + " FROM " + TABLE_FORM_COLS
                        + " WHERE CURRENT_CARD_ID = ?",
                (rs, rowNum) -> mapFormCols(rs), currentCardId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public int insertFormCols(FormColsRow row) {
        return jdbc.update(
                "INSERT INTO " + TABLE_FORM_COLS + " (CURRENT_CARD_ID, FORM_COLS, FORM_COLS_NAME, "
                        + "CREATE_USER, CREATE_DEPT, CREATE_TIME, UPDATE_USER, UPDATE_TIME, TYPE) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                row.currentCardId(),
                row.formCols(),
                row.formColsName(),
                row.createUser(),
                row.createDept(),
                timestamp(row.createTime()),
                row.updateUser(),
                timestamp(row.updateTime()),
                row.type());
    }

    public int updateFormCols(FormColsRow row) {
        return jdbc.update(
                "UPDATE " + TABLE_FORM_COLS + " SET FORM_COLS = ?, FORM_COLS_NAME = ?, CREATE_DEPT = ?, "
                        + "UPDATE_USER = ?, UPDATE_TIME = ?, TYPE = ? WHERE CURRENT_CARD_ID = ?",
                row.formCols(),
                row.formColsName(),
                row.createDept(),
                row.updateUser(),
                timestamp(row.updateTime()),
                row.type(),
                row.currentCardId());
    }

    public int deleteFormCols(String currentCardId) {
        return jdbc.update("DELETE FROM " + TABLE_FORM_COLS + " WHERE CURRENT_CARD_ID = ?", currentCardId);
    }

    // ------------------------------------------------------------------ mapping

    private static CardRow mapCard(ResultSet rs) throws SQLException {
        Long width = nullableLong(rs, "WIDTH");
        Long height = nullableLong(rs, "HEIGHT");
        Long filterDisplay = nullableLong(rs, "FILTER_DISPLAY_FIELD");
        return new CardRow(
                rs.getString("CARD_ID"),
                rs.getString("CARD_NAME"),
                rs.getString("CARD_TYPE_1"),
                rs.getString("CARD_TYPE_2"),
                rs.getString("URL"),
                rs.getString("THUMBNAIL_URL"),
                width,
                height,
                rs.getString("CREATE_USER"),
                dateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"),
                dateTime(rs, "UPDATE_TIME"),
                filterDisplay,
                rs.getString("FILTER_FIELD_TYPE"),
                rs.getString("CARD_TIPS"),
                rs.getString("CREATE_DEPT"),
                rs.getString("CAN_SET_DISPLAY_FIELD"),
                rs.getString("CARD_DISPLAY_TYPE"));
    }

    private static CommentRow mapComment(ResultSet rs) throws SQLException {
        return new CommentRow(
                rs.getString("SEQ_NO"),
                rs.getString("REPORT_ID"),
                rs.getString("CARD_ID"),
                rs.getString("CARD_PROP"),
                rs.getString("COMMENT"),
                rs.getString("CREATE_USER"),
                dateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"),
                dateTime(rs, "UPDATE_TIME"),
                rs.getString("CREATE_DEPT"),
                rs.getString("REMARK"));
    }

    private static FormColsRow mapFormCols(ResultSet rs) throws SQLException {
        return new FormColsRow(
                rs.getString("CURRENT_CARD_ID"),
                rs.getString("FORM_COLS"),
                rs.getString("FORM_COLS_NAME"),
                rs.getString("CREATE_USER"),
                rs.getString("CREATE_DEPT"),
                dateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"),
                dateTime(rs, "UPDATE_TIME"),
                rs.getString("TYPE"));
    }

    private static Long nullableLong(ResultSet rs, String column) throws SQLException {
        long value = rs.getLong(column);
        return rs.wasNull() ? null : value;
    }

    private static Timestamp timestamp(LocalDateTime value) {
        return value == null ? null : Timestamp.valueOf(value);
    }

    private static LocalDateTime dateTime(ResultSet rs, String column) throws SQLException {
        Timestamp ts = rs.getTimestamp(column);
        return ts == null ? null : ts.toLocalDateTime();
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    public record CardRow(
            String cardId,
            String cardName,
            String cardType1,
            String cardType2,
            String url,
            String thumbnailUrl,
            Long width,
            Long height,
            String createUser,
            LocalDateTime createTime,
            String updateUser,
            LocalDateTime updateTime,
            Long filterDisplayField,
            String filterFieldType,
            String cardTips,
            String createDept,
            String canSetDisplayField,
            String cardDisplayType) {
    }

    public record CommentRow(
            String seqNo,
            String reportId,
            String cardId,
            String cardProp,
            String comment,
            String createUser,
            LocalDateTime createTime,
            String updateUser,
            LocalDateTime updateTime,
            String createDept,
            String remark) {
    }

    public record FormColsRow(
            String currentCardId,
            String formCols,
            String formColsName,
            String createUser,
            String createDept,
            LocalDateTime createTime,
            String updateUser,
            LocalDateTime updateTime,
            String type) {
    }
}
