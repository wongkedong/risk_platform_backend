package com.jxrisk.app.features.monitoring.config;

import com.jxrisk.app.platform.config.PlatformDataSource;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * MySQL repository owning the single source of truth (SSOT) for
 * {@code li_specific_asset_type} (18 columns, PK {@code SPECIFIC_ID}).
 * ClickHouse synchronization happens only after commit through
 * {@link SpecificAssetCkSyncListener}.
 */
@Repository
@ConditionalOnProperty(name = "features.monitoring.enabled", havingValue = "true", matchIfMissing = true)
public class SpecificAssetRepository {

    public static final String TABLE = "li_specific_asset_type";
    public static final String DATA_SOURCE = "platformMysql";

    public static final String SELECT_COLUMNS =
            "SPECIFIC_ID, BRANCH, TYPE_1, TYPE_2, TYPE_3, TYPE_4, FINPROD_ID, IS_BADASSET, "
                    + "IS_UNLISTEDEQUITY, IS_REGULATION, CREATE_USER, CREATE_DEPT, CREATE_TIME, "
                    + "UPDATE_USER, UPDATE_TIME, IS_CREDIT_ASSET, IS_FLOW_LIMITED, IS_EARLY_WITHDRAWALS";

    public static final List<String> WRITE_COLUMNS = List.of(
            "SPECIFIC_ID", "BRANCH", "TYPE_1", "TYPE_2", "TYPE_3", "TYPE_4", "FINPROD_ID",
            "IS_BADASSET", "IS_UNLISTEDEQUITY", "IS_REGULATION", "CREATE_USER", "CREATE_DEPT",
            "CREATE_TIME", "UPDATE_USER", "UPDATE_TIME", "IS_CREDIT_ASSET", "IS_FLOW_LIMITED",
            "IS_EARLY_WITHDRAWALS");

    private final JdbcTemplate jdbc;

    public SpecificAssetRepository(PlatformDataSource platformDataSource) {
        this.jdbc = platformDataSource.jdbcTemplate();
    }

    public List<SpecificAssetRow> findList(String keyword, String finprodId) {
        StringBuilder sql = new StringBuilder("SELECT " + SELECT_COLUMNS + " FROM " + TABLE + " WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (SPECIFIC_ID LIKE ? OR FINPROD_ID LIKE ? OR TYPE_1 LIKE ?)");
            String like = "%" + keyword.trim() + "%";
            args.add(like);
            args.add(like);
            args.add(like);
        }
        if (finprodId != null && !finprodId.isBlank()) {
            sql.append(" AND FINPROD_ID = ?");
            args.add(finprodId.trim());
        }
        sql.append(" ORDER BY SPECIFIC_ID");
        return List.copyOf(jdbc.query(sql.toString(), (rs, rowNum) -> mapRow(rs), args.toArray()));
    }

    public SpecificAssetRow findById(String specificId) {
        if (specificId == null || specificId.isBlank()) {
            return null;
        }
        List<SpecificAssetRow> rows = jdbc.query(
                "SELECT " + SELECT_COLUMNS + " FROM " + TABLE + " WHERE SPECIFIC_ID = ?",
                (rs, rowNum) -> mapRow(rs), specificId.trim());
        return rows.isEmpty() ? null : rows.get(0);
    }

    public void insert(SpecificAssetRow r) {
        String sql = "INSERT INTO " + TABLE + " (" + SELECT_COLUMNS
                + ") VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
        jdbc.update(sql, r.specificId(), r.branch(), r.type1(), r.type2(), r.type3(), r.type4(),
                r.finprodId(), r.isBadasset(), r.isUnlistedequity(), r.isRegulation(),
                r.createUser(), r.createDept(), IndicatorRepository.timestamp(r.createTime()),
                r.updateUser(), IndicatorRepository.timestamp(r.updateTime()),
                r.isCreditAsset(), r.isFlowLimited(), r.isEarlyWithdrawals());
    }

    public void update(SpecificAssetRow r) {
        String sql = "UPDATE " + TABLE + " SET BRANCH=?, TYPE_1=?, TYPE_2=?, TYPE_3=?, TYPE_4=?, "
                + "FINPROD_ID=?, IS_BADASSET=?, IS_UNLISTEDEQUITY=?, IS_REGULATION=?, CREATE_USER=?, "
                + "CREATE_DEPT=?, CREATE_TIME=?, UPDATE_USER=?, UPDATE_TIME=?, IS_CREDIT_ASSET=?, "
                + "IS_FLOW_LIMITED=?, IS_EARLY_WITHDRAWALS=? WHERE SPECIFIC_ID=?";
        jdbc.update(sql, r.branch(), r.type1(), r.type2(), r.type3(), r.type4(), r.finprodId(),
                r.isBadasset(), r.isUnlistedequity(), r.isRegulation(), r.createUser(),
                r.createDept(), IndicatorRepository.timestamp(r.createTime()), r.updateUser(),
                IndicatorRepository.timestamp(r.updateTime()), r.isCreditAsset(),
                r.isFlowLimited(), r.isEarlyWithdrawals(), r.specificId());
    }

    private static SpecificAssetRow mapRow(ResultSet rs) throws SQLException {
        return new SpecificAssetRow(
                rs.getString("SPECIFIC_ID"),
                IndicatorRepository.integer(rs, "BRANCH"),
                rs.getString("TYPE_1"),
                rs.getString("TYPE_2"),
                rs.getString("TYPE_3"),
                rs.getString("TYPE_4"),
                rs.getString("FINPROD_ID"),
                rs.getString("IS_BADASSET"),
                rs.getString("IS_UNLISTEDEQUITY"),
                rs.getString("IS_REGULATION"),
                rs.getString("CREATE_USER"),
                rs.getString("CREATE_DEPT"),
                IndicatorRepository.dateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"),
                IndicatorRepository.dateTime(rs, "UPDATE_TIME"),
                rs.getString("IS_CREDIT_ASSET"),
                rs.getString("IS_FLOW_LIMITED"),
                rs.getString("IS_EARLY_WITHDRAWALS"));
    }

    public record SpecificAssetRow(
            String specificId,
            Integer branch,
            String type1,
            String type2,
            String type3,
            String type4,
            String finprodId,
            String isBadasset,
            String isUnlistedequity,
            String isRegulation,
            String createUser,
            String createDept,
            LocalDateTime createTime,
            String updateUser,
            LocalDateTime updateTime,
            String isCreditAsset,
            String isFlowLimited,
            String isEarlyWithdrawals) {
    }
}
