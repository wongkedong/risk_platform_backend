package com.jxrisk.app.platform.dq;

import com.jxrisk.app.platform.config.PlatformDataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * MySQL repository owning {@code sys_dq_rule} and {@code sys_dq_run_log}. All SQL is
 * precompiled; no user input is interpolated into statements.
 */
@Repository
public class DataQualityRuleRepository {

    private static final String SELECT_RULE_COLUMNS =
            "id, rule_code, rule_name, rule_type, target_table, target_column, "
                    + "threshold, params_json, severity, enabled";

    private static final String SELECT_RUN_COLUMNS =
            "id, run_id, rule_id, rule_code, rule_name, rule_type, biz_date, status, "
                    + "checked_count, failed_count, detail_json, duration_ms, trigger_type, "
                    + "run_by, started_at, finished_at";

    private static final List<String> BUILT_IN_RULE_CODES = List.of(
            "DQ_MISSING_VALUATION", "DQ_DUPLICATE_PK", "DQ_NULL_RATE_SPIKE", "DQ_PLATFORM_DATE_CONSISTENCY");

    private final JdbcTemplate jdbc;

    public DataQualityRuleRepository(PlatformDataSource platformDataSource) {
        this.jdbc = platformDataSource.jdbcTemplate();
    }

    /**
     * Ensures the four built-in rules exist even when Flyway seed data is not present
     * (for example lightweight test databases). Existing/custom rules are left untouched.
     */
    public void ensureBuiltInRules() {
        insertIfMissing(new DataQualityRule(null, "DQ_MISSING_VALUATION", "缺估值检测", "MISSING_VALUATION",
                "dwd_val_detail", "PORT_ID", null,
                "{\"portfolioTable\":\"dwd_ptl_info\",\"dateColumn\":\"VALID_DATE\",\"portfolioIdColumn\":\"PORT_ID\"}",
                "HIGH", true));
        insertIfMissing(new DataQualityRule(null, "DQ_DUPLICATE_PK", "主键重复检测", "DUPLICATE_PRIMARY_KEY",
                "dwd_val_detail", "SEC_ID,PORT_ID,VALID_DATE", null,
                "{\"keyColumns\":[\"SEC_ID\",\"PORT_ID\",\"VALID_DATE\"],\"dateColumn\":\"VALID_DATE\"}",
                "HIGH", true));
        insertIfMissing(new DataQualityRule(null, "DQ_NULL_RATE_SPIKE", "关键列空值率突增检测", "NULL_RATE_SPIKE",
                "dwd_val_detail", "SEC_ID,PORT_ID,FULL_MV", new BigDecimal("0.100000"),
                "{\"columns\":[\"SEC_ID\",\"PORT_ID\",\"FULL_MV\"],\"dateColumn\":\"VALID_DATE\","
                        + "\"minRate\":0.05,\"spikeDelta\":0.10}",
                "MEDIUM", true));
        insertIfMissing(new DataQualityRule(null, "DQ_PLATFORM_DATE_CONSISTENCY", "双平台日一致性检测",
                "PLATFORM_DATE_CONSISTENCY", "sys_date", "CUR_DATE", null,
                "{\"leftTable\":\"sys_date\",\"rightTable\":\"jxu_sys_date\"}",
                "HIGH", true));
    }

    private void insertIfMissing(DataQualityRule rule) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM sys_dq_rule WHERE rule_code = ?",
                Integer.class, rule.ruleCode());
        if (count != null && count > 0) {
            return;
        }
        jdbc.update("INSERT INTO sys_dq_rule "
                        + "(rule_code, rule_name, rule_type, target_table, target_column, threshold, "
                        + "params_json, severity, enabled, created_by, updated_by, deleted) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'system', 'system', 0)",
                rule.ruleCode(), rule.ruleName(), rule.ruleType(), rule.targetTable(),
                rule.targetColumn(), rule.threshold(), rule.paramsJson(), rule.severity(),
                rule.enabled() ? 1 : 0);
    }

    public List<DataQualityRule> listRules() {
        return List.copyOf(jdbc.query(
                "SELECT " + SELECT_RULE_COLUMNS + " FROM sys_dq_rule WHERE deleted = 0 ORDER BY id",
                (rs, rowNum) -> mapRule(rs)));
    }

    public List<DataQualityRule> listEnabledRules() {
        return List.copyOf(jdbc.query(
                "SELECT " + SELECT_RULE_COLUMNS
                        + " FROM sys_dq_rule WHERE deleted = 0 AND enabled = 1 ORDER BY id",
                (rs, rowNum) -> mapRule(rs)));
    }

    public void insertRunLog(DqRunLog log) {
        jdbc.update("INSERT INTO sys_dq_run_log "
                        + "(run_id, rule_id, rule_code, rule_name, rule_type, biz_date, status, "
                        + "checked_count, failed_count, detail_json, duration_ms, trigger_type, "
                        + "run_by, started_at, finished_at, created_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                log.runId(), log.ruleId(), log.ruleCode(), log.ruleName(), log.ruleType(),
                Date.valueOf(log.bizDate()), log.status(), log.checkedCount(), log.failedCount(),
                log.detailJson(), log.durationMs(), log.triggerType(), log.runBy(),
                Timestamp.valueOf(log.startedAt()), Timestamp.valueOf(log.finishedAt()),
                Timestamp.valueOf(LocalDateTime.now()));
    }

    public Optional<LatestRunRows> findLatestRun() {
        List<String> runIds = jdbc.query(
                "SELECT run_id FROM sys_dq_run_log ORDER BY id DESC LIMIT 1",
                (rs, rowNum) -> rs.getString("run_id"));
        if (runIds.isEmpty()) {
            return Optional.empty();
        }
        String runId = runIds.get(0);
        List<DqRunLog> rows = jdbc.query(
                "SELECT " + SELECT_RUN_COLUMNS + " FROM sys_dq_run_log WHERE run_id = ? ORDER BY id",
                (rs, rowNum) -> mapRunLog(rs), runId);
        return Optional.of(new LatestRunRows(runId, List.copyOf(rows)));
    }

    private static DataQualityRule mapRule(ResultSet rs) throws SQLException {
        return new DataQualityRule(
                rs.getLong("id"),
                rs.getString("rule_code"),
                rs.getString("rule_name"),
                rs.getString("rule_type"),
                rs.getString("target_table"),
                rs.getString("target_column"),
                rs.getBigDecimal("threshold"),
                rs.getString("params_json"),
                rs.getString("severity"),
                rs.getInt("enabled") != 0);
    }

    private static DqRunLog mapRunLog(ResultSet rs) throws SQLException {
        long ruleIdValue = rs.getLong("rule_id");
        Long ruleId = rs.wasNull() ? null : ruleIdValue;
        Date bizDate = rs.getDate("biz_date");
        Timestamp started = rs.getTimestamp("started_at");
        Timestamp finished = rs.getTimestamp("finished_at");
        return new DqRunLog(
                rs.getLong("id"),
                rs.getString("run_id"),
                ruleId,
                rs.getString("rule_code"),
                rs.getString("rule_name"),
                rs.getString("rule_type"),
                bizDate == null ? null : bizDate.toLocalDate(),
                rs.getString("status"),
                rs.getLong("checked_count"),
                rs.getLong("failed_count"),
                rs.getString("detail_json"),
                rs.getLong("duration_ms"),
                rs.getString("trigger_type"),
                rs.getString("run_by"),
                started == null ? null : started.toLocalDateTime(),
                finished == null ? null : finished.toLocalDateTime());
    }

    public record DataQualityRule(
            Long id,
            String ruleCode,
            String ruleName,
            String ruleType,
            String targetTable,
            String targetColumn,
            BigDecimal threshold,
            String paramsJson,
            String severity,
            boolean enabled) {
    }

    public record DqRunLog(
            Long id,
            String runId,
            Long ruleId,
            String ruleCode,
            String ruleName,
            String ruleType,
            LocalDate bizDate,
            String status,
            long checkedCount,
            long failedCount,
            String detailJson,
            long durationMs,
            String triggerType,
            String runBy,
            LocalDateTime startedAt,
            LocalDateTime finishedAt) {
    }

    public record LatestRunRows(String runId, List<DqRunLog> rows) {
    }
}
