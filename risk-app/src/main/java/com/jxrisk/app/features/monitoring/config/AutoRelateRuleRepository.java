package com.jxrisk.app.features.monitoring.config;

import com.jxrisk.app.platform.config.PlatformDataSource;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

/**
 * MySQL repository for auto-relation rule configuration:
 * {@code li_ptl_param_pool_config} and {@code li_rule_info} /
 * {@code li_rule_indicator} / {@code li_rule_pool_config}.
 */
@Repository
@ConditionalOnProperty(name = "features.monitoring.enabled", havingValue = "true", matchIfMissing = true)
public class AutoRelateRuleRepository {

    private static final String SELECT_RULE =
            "RULE_ID, RULE_NAME, CREATE_USER, CREATE_DEPT, CREATE_TIME, UPDATE_USER, UPDATE_TIME";
    private static final String SELECT_POOL_CONFIG =
            "CLASSIFY_DIMENSION, CLASSIFY_DIMENSION_VAL, LINK_SIGN, PARAM_NUM";

    private final JdbcTemplate jdbc;

    public AutoRelateRuleRepository(PlatformDataSource platformDataSource) {
        this.jdbc = platformDataSource.jdbcTemplate();
    }

    public RuleRow findRule(String ruleId) {
        if (ruleId == null || ruleId.isBlank()) {
            return null;
        }
        List<RuleRow> rows = jdbc.query(
                "SELECT " + SELECT_RULE + " FROM li_rule_info WHERE RULE_ID = ?",
                (rs, rowNum) -> new RuleRow(
                        rs.getString("RULE_ID"),
                        rs.getString("RULE_NAME"),
                        rs.getString("CREATE_USER"),
                        rs.getString("CREATE_DEPT"),
                        IndicatorRepository.dateTime(rs, "CREATE_TIME"),
                        rs.getString("UPDATE_USER"),
                        IndicatorRepository.dateTime(rs, "UPDATE_TIME")),
                ruleId.trim());
        return rows.isEmpty() ? null : rows.get(0);
    }

    public void insertRule(RuleRow row) {
        jdbc.update("INSERT INTO li_rule_info (" + SELECT_RULE + ") VALUES (?,?,?,?,?,?,?)",
                row.ruleId(), row.ruleName(), row.createUser(), row.createDept(),
                IndicatorRepository.timestamp(row.createTime()), row.updateUser(),
                IndicatorRepository.timestamp(row.updateTime()));
    }

    public List<String> findRuleIndicators(String ruleId) {
        if (ruleId == null || ruleId.isBlank()) {
            return List.of();
        }
        return List.copyOf(jdbc.query(
                "SELECT IND_ID FROM li_rule_indicator WHERE RULE_ID = ? ORDER BY IND_ID",
                (rs, rowNum) -> rs.getString("IND_ID"), ruleId.trim()));
    }

    public void insertRuleIndicator(String ruleId, String indId, String operator, LocalDateTime now) {
        jdbc.update("INSERT INTO li_rule_indicator (RULE_ID, IND_ID, CREATE_USER, CREATE_DEPT, "
                        + "CREATE_TIME, UPDATE_USER, UPDATE_TIME) VALUES (?,?,?,?,?,?,?)",
                ruleId, indId, operator, null, IndicatorRepository.timestamp(now),
                operator, IndicatorRepository.timestamp(now));
    }

    public List<PoolConfigRow> findRulePoolConfigs(String ruleId) {
        if (ruleId == null || ruleId.isBlank()) {
            return List.of();
        }
        return List.copyOf(jdbc.query(
                "SELECT " + SELECT_POOL_CONFIG + " FROM li_rule_pool_config WHERE RULE_ID = ? "
                        + "ORDER BY CLASSIFY_DIMENSION",
                (rs, rowNum) -> mapPoolConfig(rs), ruleId.trim()));
    }

    public void insertRulePoolConfig(String ruleId, PoolConfigRow row, String operator, LocalDateTime now) {
        jdbc.update("INSERT INTO li_rule_pool_config (RULE_ID, CLASSIFY_DIMENSION, "
                        + "CLASSIFY_DIMENSION_VAL, LINK_SIGN, PARAM_NUM, CREATE_USER, CREATE_DEPT, "
                        + "CREATE_TIME, UPDATE_USER, UPDATE_TIME) VALUES (?,?,?,?,?,?,?,?,?,?)",
                ruleId, row.classifyDimension(), row.classifyDimensionVal(), row.linkSign(),
                row.paramNum(), operator, null, IndicatorRepository.timestamp(now),
                operator, IndicatorRepository.timestamp(now));
    }

    public List<PoolConfigRow> findPtlPoolConfigs(String bagId) {
        if (bagId == null || bagId.isBlank()) {
            return List.of();
        }
        return List.copyOf(jdbc.query(
                "SELECT " + SELECT_POOL_CONFIG + " FROM li_ptl_param_pool_config WHERE PTL_BAG_ID = ? "
                        + "ORDER BY CLASSIFY_DIMENSION",
                (rs, rowNum) -> mapPoolConfig(rs), bagId.trim()));
    }

    private static PoolConfigRow mapPoolConfig(ResultSet rs) throws SQLException {
        return new PoolConfigRow(
                rs.getString("CLASSIFY_DIMENSION"),
                rs.getString("CLASSIFY_DIMENSION_VAL"),
                rs.getString("LINK_SIGN"),
                IndicatorRepository.integer(rs, "PARAM_NUM"));
    }

    public record RuleRow(
            String ruleId,
            String ruleName,
            String createUser,
            String createDept,
            LocalDateTime createTime,
            String updateUser,
            LocalDateTime updateTime) {
    }

    public record PoolConfigRow(
            String classifyDimension,
            String classifyDimensionVal,
            String linkSign,
            Integer paramNum) {
    }
}
