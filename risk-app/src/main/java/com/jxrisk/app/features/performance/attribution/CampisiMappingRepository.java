package com.jxrisk.app.features.performance.attribution;

import com.jxrisk.app.platform.config.PlatformDataSource;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * MySQL repository explicitly bound to {@code tm_campisi_mapping} (primary key
 * {@code DECISION_RULES}), using the platform MySQL data source exclusively.
 */
@Repository
@ConditionalOnProperty(name = "features.performance.enabled", havingValue = "true", matchIfMissing = true)
public class CampisiMappingRepository {

    public static final String TABLE = "tm_campisi_mapping";

    private static final String SELECT_COLUMNS =
            "FC_TYPE, LEVEL1_MODULE_CODE, LEVEL2_SECTION_NAME, LEVEL2_MODULE_CODE, RATE_CLASS, "
                    + "DECISION_RULES, YIELD_NAME, YIELD_CODE, NO_RISK_YIELD_NAME, NO_RISK_YIELD_CODE, "
                    + "LEVEL1_SECTION_NAME";

    private final JdbcTemplate jdbc;

    public CampisiMappingRepository(PlatformDataSource platformDataSource) {
        this.jdbc = platformDataSource.jdbcTemplate();
    }

    public List<CampisiMappingRow> findAll(String keyword, String fcType) {
        StringBuilder sql = new StringBuilder("SELECT " + SELECT_COLUMNS + " FROM " + TABLE + " WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (fcType != null && !fcType.isBlank()) {
            sql.append(" AND FC_TYPE = ?");
            args.add(fcType.trim());
        }
        if (keyword != null && !keyword.isBlank()) {
            String like = "%" + keyword.trim() + "%";
            sql.append(" AND (DECISION_RULES LIKE ? OR FC_TYPE LIKE ? OR YIELD_NAME LIKE ?)");
            args.add(like);
            args.add(like);
            args.add(like);
        }
        sql.append(" ORDER BY DECISION_RULES");
        return List.copyOf(jdbc.query(sql.toString(), (rs, rowNum) -> mapRow(rs), args.toArray()));
    }

    public CampisiMappingRow findByDecisionRules(String decisionRules) {
        if (decisionRules == null || decisionRules.isBlank()) {
            return null;
        }
        List<CampisiMappingRow> rows = jdbc.query(
                "SELECT " + SELECT_COLUMNS + " FROM " + TABLE + " WHERE DECISION_RULES = ?",
                (rs, rowNum) -> mapRow(rs), decisionRules);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public int insert(CampisiMappingRow row) {
        return jdbc.update(
                "INSERT INTO " + TABLE + " (FC_TYPE, LEVEL1_MODULE_CODE, LEVEL2_SECTION_NAME, "
                        + "LEVEL2_MODULE_CODE, RATE_CLASS, DECISION_RULES, YIELD_NAME, YIELD_CODE, "
                        + "NO_RISK_YIELD_NAME, NO_RISK_YIELD_CODE, LEVEL1_SECTION_NAME) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                row.fcType(), row.level1ModuleCode(), row.level2SectionName(), row.level2ModuleCode(),
                row.rateClass(), row.decisionRules(), row.yieldName(), row.yieldCode(),
                row.noRiskYieldName(), row.noRiskYieldCode(), row.level1SectionName());
    }

    public int update(String originalDecisionRules, CampisiMappingRow row) {
        return jdbc.update(
                "UPDATE " + TABLE + " SET FC_TYPE = ?, LEVEL1_MODULE_CODE = ?, LEVEL2_SECTION_NAME = ?, "
                        + "LEVEL2_MODULE_CODE = ?, RATE_CLASS = ?, DECISION_RULES = ?, YIELD_NAME = ?, "
                        + "YIELD_CODE = ?, NO_RISK_YIELD_NAME = ?, NO_RISK_YIELD_CODE = ?, "
                        + "LEVEL1_SECTION_NAME = ? WHERE DECISION_RULES = ?",
                row.fcType(), row.level1ModuleCode(), row.level2SectionName(), row.level2ModuleCode(),
                row.rateClass(), row.decisionRules(), row.yieldName(), row.yieldCode(),
                row.noRiskYieldName(), row.noRiskYieldCode(), row.level1SectionName(), originalDecisionRules);
    }

    public int delete(String decisionRules) {
        return jdbc.update("DELETE FROM " + TABLE + " WHERE DECISION_RULES = ?", decisionRules);
    }

    private static CampisiMappingRow mapRow(ResultSet rs) throws SQLException {
        return new CampisiMappingRow(
                rs.getString("FC_TYPE"),
                rs.getString("LEVEL1_MODULE_CODE"),
                rs.getString("LEVEL2_SECTION_NAME"),
                rs.getString("LEVEL2_MODULE_CODE"),
                rs.getString("RATE_CLASS"),
                rs.getString("DECISION_RULES"),
                rs.getString("YIELD_NAME"),
                rs.getString("YIELD_CODE"),
                rs.getString("NO_RISK_YIELD_NAME"),
                rs.getString("NO_RISK_YIELD_CODE"),
                rs.getString("LEVEL1_SECTION_NAME"));
    }

    public record CampisiMappingRow(
            String fcType,
            String level1ModuleCode,
            String level2SectionName,
            String level2ModuleCode,
            String rateClass,
            String decisionRules,
            String yieldName,
            String yieldCode,
            String noRiskYieldName,
            String noRiskYieldCode,
            String level1SectionName) {
    }
}
