package com.jxrisk.app.features.monitoring.config;

import com.jxrisk.app.platform.config.PlatformDataSource;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * MySQL repository for the individuation configuration tables:
 * {@code li_individ_condition}, {@code li_individ_condition_custom},
 * {@code li_individ_condition_line}, {@code li_individ_special_stage},
 * {@code li_individ_asset_del} and {@code li_individ_unite}.
 */
@Repository
@ConditionalOnProperty(name = "features.monitoring.enabled", havingValue = "true", matchIfMissing = true)
public class IndividuationRepository {

    public static final String TABLE_CONDITION = "li_individ_condition";
    public static final String TABLE_CONDITION_CUSTOM = "li_individ_condition_custom";
    public static final String TABLE_CONDITION_LINE = "li_individ_condition_line";
    public static final String TABLE_SPECIAL_STAGE = "li_individ_special_stage";
    public static final String TABLE_ASSET_DEL = "li_individ_asset_del";
    public static final String TABLE_UNITE = "li_individ_unite";

    private static final String SELECT_CONDITION =
            "CONDITION_ID, PRT_BAG_ID, IND_ID, CONDITION_ITEM, CONTROL_TYPE, VALUE_STR, VALUE_END, "
                    + "CREATE_USER, CREATE_DEPT, CREATE_TIME, UPDATE_USER, UPDATE_TIME";
    private static final String SELECT_CUSTOM =
            "CONDITION_ITEM, CONDITION_NAME, CONDITION_UNIT, CONDITION_TYPE, CONTENT, "
                    + "CREATE_USER, CREATE_DEPT, CREATE_TIME, UPDATE_USER, UPDATE_TIME";
    private static final String SELECT_LINE =
            "CONDITION_ID, PRT_BAG_ID, IND_ID, CONDITION_ITEM, CONTROL_TYPE, VALUE_STR, VALUE_END, "
                    + "WARN_COND, APPROVE_COND, FOUL_COND, IS_BAG_CALC, "
                    + "CREATE_USER, CREATE_DEPT, CREATE_TIME, UPDATE_USER, UPDATE_TIME";
    private static final String SELECT_STAGE =
            "UNITE_ID, PRT_BAG_ID, IND_ID, START_DATE, END_DATE, UNITE_TYPE, FINPROD_ID, "
                    + "WARN_COND, APPROVE_COND, FOUL_COND, "
                    + "CREATE_USER, CREATE_DEPT, CREATE_TIME, UPDATE_USER, UPDATE_TIME";
    private static final String SELECT_ASSET_DEL =
            "DEL_ID, PRT_BAG_ID, IND_ID, START_DATE, END_DATE, FINPROD_ID, "
                    + "CREATE_USER, CREATE_DEPT, CREATE_TIME, UPDATE_USER, UPDATE_TIME";
    private static final String SELECT_UNITE =
            "UNITE_ID, PRT_BAG_ID, IND_ID, REMARK, "
                    + "CREATE_USER, CREATE_DEPT, CREATE_TIME, UPDATE_USER, UPDATE_TIME";

    private final JdbcTemplate jdbc;

    public IndividuationRepository(PlatformDataSource platformDataSource) {
        this.jdbc = platformDataSource.jdbcTemplate();
    }

    public List<ConditionRow> findConditions(String prtBagId, String indId) {
        StringBuilder sql = new StringBuilder("SELECT " + SELECT_CONDITION + " FROM " + TABLE_CONDITION
                + " WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (prtBagId != null && !prtBagId.isBlank()) {
            sql.append(" AND PRT_BAG_ID = ?");
            args.add(prtBagId.trim());
        }
        if (indId != null && !indId.isBlank()) {
            sql.append(" AND IND_ID = ?");
            args.add(indId.trim());
        }
        sql.append(" ORDER BY CONDITION_ID");
        return List.copyOf(jdbc.query(sql.toString(), (rs, rowNum) -> mapCondition(rs), args.toArray()));
    }

    public ConditionRow findCondition(String conditionId) {
        if (conditionId == null || conditionId.isBlank()) {
            return null;
        }
        List<ConditionRow> rows = jdbc.query(
                "SELECT " + SELECT_CONDITION + " FROM " + TABLE_CONDITION + " WHERE CONDITION_ID = ?",
                (rs, rowNum) -> mapCondition(rs), conditionId.trim());
        return rows.isEmpty() ? null : rows.get(0);
    }

    public void insertCondition(ConditionRow r) {
        String sql = "INSERT INTO " + TABLE_CONDITION + " (" + SELECT_CONDITION
                + ") VALUES (?,?,?,?,?,?,?,?,?,?,?,?)";
        jdbc.update(sql, r.conditionId(), r.prtBagId(), r.indId(), r.conditionItem(),
                r.controlType(), r.valueStr(), r.valueEnd(), r.createUser(), r.createDept(),
                IndicatorRepository.timestamp(r.createTime()), r.updateUser(),
                IndicatorRepository.timestamp(r.updateTime()));
    }

    public void updateCondition(ConditionRow r) {
        String sql = "UPDATE " + TABLE_CONDITION + " SET PRT_BAG_ID=?, IND_ID=?, CONDITION_ITEM=?, "
                + "CONTROL_TYPE=?, VALUE_STR=?, VALUE_END=?, CREATE_USER=?, CREATE_DEPT=?, CREATE_TIME=?, "
                + "UPDATE_USER=?, UPDATE_TIME=? WHERE CONDITION_ID=?";
        jdbc.update(sql, r.prtBagId(), r.indId(), r.conditionItem(), r.controlType(),
                r.valueStr(), r.valueEnd(), r.createUser(), r.createDept(),
                IndicatorRepository.timestamp(r.createTime()), r.updateUser(),
                IndicatorRepository.timestamp(r.updateTime()), r.conditionId());
    }

    public CustomRow findCustom(String conditionItem) {
        if (conditionItem == null || conditionItem.isBlank()) {
            return null;
        }
        List<CustomRow> rows = jdbc.query(
                "SELECT " + SELECT_CUSTOM + " FROM " + TABLE_CONDITION_CUSTOM + " WHERE CONDITION_ITEM = ?",
                (rs, rowNum) -> mapCustom(rs), conditionItem.trim());
        return rows.isEmpty() ? null : rows.get(0);
    }

    public void insertCustom(CustomRow r) {
        String sql = "INSERT INTO " + TABLE_CONDITION_CUSTOM + " (" + SELECT_CUSTOM
                + ") VALUES (?,?,?,?,?,?,?,?,?,?)";
        jdbc.update(sql, r.conditionItem(), r.conditionName(), r.conditionUnit(),
                r.conditionType(), r.content(), r.createUser(), r.createDept(),
                IndicatorRepository.timestamp(r.createTime()), r.updateUser(),
                IndicatorRepository.timestamp(r.updateTime()));
    }

    public void updateCustom(CustomRow r) {
        String sql = "UPDATE " + TABLE_CONDITION_CUSTOM + " SET CONDITION_NAME=?, CONDITION_UNIT=?, "
                + "CONDITION_TYPE=?, CONTENT=?, CREATE_USER=?, CREATE_DEPT=?, CREATE_TIME=?, "
                + "UPDATE_USER=?, UPDATE_TIME=? WHERE CONDITION_ITEM=?";
        jdbc.update(sql, r.conditionName(), r.conditionUnit(), r.conditionType(), r.content(),
                r.createUser(), r.createDept(), IndicatorRepository.timestamp(r.createTime()),
                r.updateUser(), IndicatorRepository.timestamp(r.updateTime()), r.conditionItem());
    }

    public List<LineRow> findLines(String bagId, String indId) {
        StringBuilder sql = new StringBuilder("SELECT " + SELECT_LINE + " FROM " + TABLE_CONDITION_LINE
                + " WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (bagId != null && !bagId.isBlank()) {
            sql.append(" AND PRT_BAG_ID = ?");
            args.add(bagId.trim());
        }
        if (indId != null && !indId.isBlank()) {
            sql.append(" AND IND_ID = ?");
            args.add(indId.trim());
        }
        sql.append(" ORDER BY CONDITION_ID");
        return List.copyOf(jdbc.query(sql.toString(), (rs, rowNum) -> mapLine(rs), args.toArray()));
    }

    public void insertLine(LineRow r) {
        String sql = "INSERT INTO " + TABLE_CONDITION_LINE + " (" + SELECT_LINE
                + ") VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
        jdbc.update(sql, r.conditionId(), r.prtBagId(), r.indId(), r.conditionItem(),
                r.controlType(), r.valueStr(), r.valueEnd(), r.warnCond(), r.approveCond(),
                r.foulCond(), r.isBagCalc(), r.createUser(), r.createDept(),
                IndicatorRepository.timestamp(r.createTime()), r.updateUser(),
                IndicatorRepository.timestamp(r.updateTime()));
    }

    public List<SpecialStageRow> findSpecialStages(String prtBagId, String indId) {
        StringBuilder sql = new StringBuilder("SELECT " + SELECT_STAGE + " FROM " + TABLE_SPECIAL_STAGE
                + " WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (prtBagId != null && !prtBagId.isBlank()) {
            sql.append(" AND PRT_BAG_ID = ?");
            args.add(prtBagId.trim());
        }
        if (indId != null && !indId.isBlank()) {
            sql.append(" AND IND_ID = ?");
            args.add(indId.trim());
        }
        sql.append(" ORDER BY UNITE_ID");
        return List.copyOf(jdbc.query(sql.toString(), (rs, rowNum) -> mapStage(rs), args.toArray()));
    }

    public void insertSpecialStage(SpecialStageRow r) {
        String sql = "INSERT INTO " + TABLE_SPECIAL_STAGE + " (" + SELECT_STAGE
                + ") VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
        jdbc.update(sql, r.uniteId(), r.prtBagId(), r.indId(),
                IndicatorRepository.timestamp(r.startDate()), IndicatorRepository.timestamp(r.endDate()),
                r.uniteType(), r.finprodId(), r.warnCond(), r.approveCond(), r.foulCond(),
                r.createUser(), r.createDept(), IndicatorRepository.timestamp(r.createTime()),
                r.updateUser(), IndicatorRepository.timestamp(r.updateTime()));
    }

    public List<AssetDelRow> findExcludedAssets(String prtBagId, String indId) {
        StringBuilder sql = new StringBuilder("SELECT " + SELECT_ASSET_DEL + " FROM " + TABLE_ASSET_DEL
                + " WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (prtBagId != null && !prtBagId.isBlank()) {
            sql.append(" AND PRT_BAG_ID = ?");
            args.add(prtBagId.trim());
        }
        if (indId != null && !indId.isBlank()) {
            sql.append(" AND IND_ID = ?");
            args.add(indId.trim());
        }
        sql.append(" ORDER BY DEL_ID");
        return List.copyOf(jdbc.query(sql.toString(), (rs, rowNum) -> mapAssetDel(rs), args.toArray()));
    }

    public void insertExcludedAsset(AssetDelRow r) {
        String sql = "INSERT INTO " + TABLE_ASSET_DEL + " (" + SELECT_ASSET_DEL
                + ") VALUES (?,?,?,?,?,?,?,?,?,?,?)";
        jdbc.update(sql, r.delId(), r.prtBagId(), r.indId(),
                IndicatorRepository.timestamp(r.startDate()), IndicatorRepository.timestamp(r.endDate()),
                r.finprodId(), r.createUser(), r.createDept(),
                IndicatorRepository.timestamp(r.createTime()), r.updateUser(),
                IndicatorRepository.timestamp(r.updateTime()));
    }

    public List<UniteRow> findUnites(String prtBagId, String indId) {
        StringBuilder sql = new StringBuilder("SELECT " + SELECT_UNITE + " FROM " + TABLE_UNITE + " WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (prtBagId != null && !prtBagId.isBlank()) {
            sql.append(" AND PRT_BAG_ID = ?");
            args.add(prtBagId.trim());
        }
        if (indId != null && !indId.isBlank()) {
            sql.append(" AND IND_ID = ?");
            args.add(indId.trim());
        }
        sql.append(" ORDER BY UNITE_ID");
        return List.copyOf(jdbc.query(sql.toString(), (rs, rowNum) -> mapUnite(rs), args.toArray()));
    }

    public void insertUnite(UniteRow r) {
        String sql = "INSERT INTO " + TABLE_UNITE + " (" + SELECT_UNITE + ") VALUES (?,?,?,?,?,?,?,?,?)";
        jdbc.update(sql, r.uniteId(), r.prtBagId(), r.indId(), r.remark(),
                r.createUser(), r.createDept(), IndicatorRepository.timestamp(r.createTime()),
                r.updateUser(), IndicatorRepository.timestamp(r.updateTime()));
    }

    public boolean existsPortfolioIndicatorReference(String portfolioId) {
        if (portfolioId == null || portfolioId.isBlank()) {
            return false;
        }
        Long count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM li_portfolio_indicator WHERE PORTFOLIO_ID = ?",
                Long.class, portfolioId.trim());
        return count != null && count > 0L;
    }

    public boolean existsAssetDelReference(String prtBagId, String finprodId, boolean byPortfolio) {
        if (byPortfolio) {
            if (prtBagId == null || prtBagId.isBlank()) {
                return false;
            }
            Long count = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM " + TABLE_ASSET_DEL + " WHERE PRT_BAG_ID = ?",
                    Long.class, prtBagId.trim());
            return count != null && count > 0L;
        }
        if (finprodId == null || finprodId.isBlank()) {
            return false;
        }
        Long count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM " + TABLE_ASSET_DEL + " WHERE FINPROD_ID = ?",
                Long.class, finprodId.trim());
        return count != null && count > 0L;
    }

    private static ConditionRow mapCondition(ResultSet rs) throws SQLException {
        return new ConditionRow(
                rs.getString("CONDITION_ID"), rs.getString("PRT_BAG_ID"), rs.getString("IND_ID"),
                rs.getString("CONDITION_ITEM"), rs.getString("CONTROL_TYPE"),
                rs.getBigDecimal("VALUE_STR"), rs.getBigDecimal("VALUE_END"),
                rs.getString("CREATE_USER"), rs.getString("CREATE_DEPT"),
                IndicatorRepository.dateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"), IndicatorRepository.dateTime(rs, "UPDATE_TIME"));
    }

    private static CustomRow mapCustom(ResultSet rs) throws SQLException {
        return new CustomRow(
                rs.getString("CONDITION_ITEM"), rs.getString("CONDITION_NAME"),
                rs.getString("CONDITION_UNIT"), rs.getString("CONDITION_TYPE"),
                rs.getString("CONTENT"), rs.getString("CREATE_USER"), rs.getString("CREATE_DEPT"),
                IndicatorRepository.dateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"), IndicatorRepository.dateTime(rs, "UPDATE_TIME"));
    }

    private static LineRow mapLine(ResultSet rs) throws SQLException {
        return new LineRow(
                rs.getString("CONDITION_ID"), rs.getString("PRT_BAG_ID"), rs.getString("IND_ID"),
                rs.getString("CONDITION_ITEM"), rs.getString("CONTROL_TYPE"),
                rs.getBigDecimal("VALUE_STR"), rs.getBigDecimal("VALUE_END"),
                rs.getString("WARN_COND"), rs.getString("APPROVE_COND"), rs.getString("FOUL_COND"),
                rs.getString("IS_BAG_CALC"), rs.getString("CREATE_USER"), rs.getString("CREATE_DEPT"),
                IndicatorRepository.dateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"), IndicatorRepository.dateTime(rs, "UPDATE_TIME"));
    }

    private static SpecialStageRow mapStage(ResultSet rs) throws SQLException {
        return new SpecialStageRow(
                rs.getString("UNITE_ID"), rs.getString("PRT_BAG_ID"), rs.getString("IND_ID"),
                IndicatorRepository.dateTime(rs, "START_DATE"),
                IndicatorRepository.dateTime(rs, "END_DATE"),
                rs.getString("UNITE_TYPE"), rs.getString("FINPROD_ID"),
                rs.getString("WARN_COND"), rs.getString("APPROVE_COND"), rs.getString("FOUL_COND"),
                rs.getString("CREATE_USER"), rs.getString("CREATE_DEPT"),
                IndicatorRepository.dateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"), IndicatorRepository.dateTime(rs, "UPDATE_TIME"));
    }

    private static AssetDelRow mapAssetDel(ResultSet rs) throws SQLException {
        return new AssetDelRow(
                rs.getString("DEL_ID"), rs.getString("PRT_BAG_ID"), rs.getString("IND_ID"),
                IndicatorRepository.dateTime(rs, "START_DATE"),
                IndicatorRepository.dateTime(rs, "END_DATE"),
                rs.getString("FINPROD_ID"), rs.getString("CREATE_USER"), rs.getString("CREATE_DEPT"),
                IndicatorRepository.dateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"), IndicatorRepository.dateTime(rs, "UPDATE_TIME"));
    }

    private static UniteRow mapUnite(ResultSet rs) throws SQLException {
        return new UniteRow(
                rs.getString("UNITE_ID"), rs.getString("PRT_BAG_ID"), rs.getString("IND_ID"),
                rs.getString("REMARK"), rs.getString("CREATE_USER"), rs.getString("CREATE_DEPT"),
                IndicatorRepository.dateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"), IndicatorRepository.dateTime(rs, "UPDATE_TIME"));
    }

    public record ConditionRow(
            String conditionId,
            String prtBagId,
            String indId,
            String conditionItem,
            String controlType,
            BigDecimal valueStr,
            BigDecimal valueEnd,
            String createUser,
            String createDept,
            LocalDateTime createTime,
            String updateUser,
            LocalDateTime updateTime) {
    }

    public record CustomRow(
            String conditionItem,
            String conditionName,
            String conditionUnit,
            String conditionType,
            String content,
            String createUser,
            String createDept,
            LocalDateTime createTime,
            String updateUser,
            LocalDateTime updateTime) {
    }

    public record LineRow(
            String conditionId,
            String prtBagId,
            String indId,
            String conditionItem,
            String controlType,
            BigDecimal valueStr,
            BigDecimal valueEnd,
            String warnCond,
            String approveCond,
            String foulCond,
            String isBagCalc,
            String createUser,
            String createDept,
            LocalDateTime createTime,
            String updateUser,
            LocalDateTime updateTime) {
    }

    public record SpecialStageRow(
            String uniteId,
            String prtBagId,
            String indId,
            LocalDateTime startDate,
            LocalDateTime endDate,
            String uniteType,
            String finprodId,
            String warnCond,
            String approveCond,
            String foulCond,
            String createUser,
            String createDept,
            LocalDateTime createTime,
            String updateUser,
            LocalDateTime updateTime) {
    }

    public record AssetDelRow(
            String delId,
            String prtBagId,
            String indId,
            LocalDateTime startDate,
            LocalDateTime endDate,
            String finprodId,
            String createUser,
            String createDept,
            LocalDateTime createTime,
            String updateUser,
            LocalDateTime updateTime) {
    }

    public record UniteRow(
            String uniteId,
            String prtBagId,
            String indId,
            String remark,
            String createUser,
            String createDept,
            LocalDateTime createTime,
            String updateUser,
            LocalDateTime updateTime) {
    }
}
