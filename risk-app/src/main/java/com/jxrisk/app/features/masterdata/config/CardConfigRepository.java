package com.jxrisk.app.features.masterdata.config;

import com.jxrisk.app.platform.config.PlatformDataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * MySQL repository for {@code tm_card_grp} (primary key column {@code GRD_ID}, not GRP_ID)
 * and {@code tm_card}.
 */
@Repository
public class CardConfigRepository {

    private static final String GROUP_COLUMNS =
            "grd_id, grp_name, fjjd_id, fjjd_name, effc_flg, create_user, update_user, "
                    + "create_time, update_time, grd_type";

    private static final String CARD_COLUMNS =
            "card_id, parent_id, card_eng_name, card_cn_name, class_name, card_desc, card_param, "
                    + "card_type, card_data, card_height, card_width, card_count, card_api, card_from, "
                    + "column1, column2, column3, column4, column5, create_user, update_user";

    private final JdbcTemplate jdbc;

    public CardConfigRepository(PlatformDataSource platformDataSource) {
        this.jdbc = platformDataSource.jdbcTemplate();
    }

    public List<CardGroupRow> listCardGroups(String grdType) {
        StringBuilder sql = new StringBuilder("SELECT " + GROUP_COLUMNS + " FROM tm_card_grp");
        List<Object> args = new ArrayList<>();
        if (grdType != null && !grdType.isBlank()) {
            sql.append(" WHERE grd_type = ?");
            args.add(grdType.trim());
        }
        sql.append(" ORDER BY fjjd_id, create_time, grd_id");
        return List.copyOf(jdbc.query(sql.toString(), (rs, rowNum) -> mapGroup(rs), args.toArray()));
    }

    public CardGroupRow findCardGroup(String grdId) {
        if (grdId == null || grdId.isBlank()) {
            return null;
        }
        List<CardGroupRow> rows = jdbc.query(
                "SELECT " + GROUP_COLUMNS + " FROM tm_card_grp WHERE grd_id = ?",
                (rs, rowNum) -> mapGroup(rs), grdId.trim());
        return rows.isEmpty() ? null : rows.get(0);
    }

    public void insertCardGroup(CardGroupRow row, String operator) {
        jdbc.update("INSERT INTO tm_card_grp "
                        + "(grd_id, grp_name, fjjd_id, fjjd_name, effc_flg, create_user, update_user, grd_type) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                row.grdId(), row.grpName(), row.fjjdId(), row.fjjdName(), row.effcFlg(),
                operator, operator, row.grdType());
    }

    public int updateCardGroup(CardGroupRow row, String operator) {
        return jdbc.update("UPDATE tm_card_grp SET grp_name = ?, fjjd_id = ?, fjjd_name = ?, "
                        + "effc_flg = ?, grd_type = ?, update_user = ?, update_time = CURRENT_TIMESTAMP "
                        + "WHERE grd_id = ?",
                row.grpName(), row.fjjdId(), row.fjjdName(), row.effcFlg(), row.grdType(),
                operator, row.grdId());
    }

    public int deleteCardGroup(String grdId) {
        return jdbc.update("DELETE FROM tm_card_grp WHERE grd_id = ?", grdId);
    }

    public List<CardRow> listCards(String parentId) {
        StringBuilder sql = new StringBuilder("SELECT " + CARD_COLUMNS + " FROM tm_card");
        List<Object> args = new ArrayList<>();
        if (parentId != null && !parentId.isBlank()) {
            sql.append(" WHERE parent_id = ?");
            args.add(parentId.trim());
        }
        sql.append(" ORDER BY card_id");
        return List.copyOf(jdbc.query(sql.toString(), (rs, rowNum) -> mapCard(rs), args.toArray()));
    }

    public void insertCard(CardRow row, String operator) {
        jdbc.update("INSERT INTO tm_card (" + CARD_COLUMNS + ", update_time) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)",
                row.cardId(), row.parentId(), row.cardEngName(), row.cardCnName(), row.className(),
                row.cardDesc(), row.cardParam(), row.cardType(), row.cardData(), row.cardHeight(),
                row.cardWidth(), row.cardCount(), row.cardApi(), row.cardFrom(),
                row.column1(), row.column2(), row.column3(), row.column4(), row.column5(),
                operator, operator);
    }

    private static CardGroupRow mapGroup(ResultSet rs) throws SQLException {
        return new CardGroupRow(
                rs.getString("grd_id"),
                rs.getString("grp_name"),
                rs.getString("fjjd_id"),
                rs.getString("fjjd_name"),
                rs.getString("effc_flg"),
                rs.getString("grd_type"),
                rs.getString("create_user"),
                rs.getString("update_user"),
                toLocalDateTime(rs.getTimestamp("create_time")),
                toLocalDateTime(rs.getTimestamp("update_time")));
    }

    private static CardRow mapCard(ResultSet rs) throws SQLException {
        return new CardRow(
                rs.getString("card_id"),
                rs.getString("parent_id"),
                rs.getString("card_eng_name"),
                rs.getString("card_cn_name"),
                rs.getString("class_name"),
                rs.getString("card_desc"),
                rs.getString("card_param"),
                rs.getString("card_type"),
                rs.getString("card_data"),
                rs.getObject("card_height") == null ? null : rs.getInt("card_height"),
                rs.getObject("card_width") == null ? null : rs.getInt("card_width"),
                rs.getObject("card_count") == null ? null : rs.getInt("card_count"),
                rs.getString("card_api"),
                rs.getString("card_from"),
                rs.getString("column1"),
                rs.getString("column2"),
                rs.getString("column3"),
                rs.getString("column4"),
                rs.getString("column5"),
                rs.getString("create_user"),
                rs.getString("update_user"));
    }

    private static LocalDateTime toLocalDateTime(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toLocalDateTime();
    }

    public record CardGroupRow(String grdId,
                               String grpName,
                               String fjjdId,
                               String fjjdName,
                               String effcFlg,
                               String grdType,
                               String createUser,
                               String updateUser,
                               LocalDateTime createTime,
                               LocalDateTime updateTime) {
    }

    public record CardRow(String cardId,
                          String parentId,
                          String cardEngName,
                          String cardCnName,
                          String className,
                          String cardDesc,
                          String cardParam,
                          String cardType,
                          String cardData,
                          Integer cardHeight,
                          Integer cardWidth,
                          Integer cardCount,
                          String cardApi,
                          String cardFrom,
                          String column1,
                          String column2,
                          String column3,
                          String column4,
                          String column5,
                          String createUser,
                          String updateUser) {
    }
}
