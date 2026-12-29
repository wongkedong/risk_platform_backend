package com.jxrisk.app.features.masterdata.classinfo;

import com.jxrisk.app.platform.config.PlatformDataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * MySQL repository owning the asset dimension rule tables:
 * {@code cjc_class_astrule}, {@code cjc_class_astrule_logic} and {@code cjc_class_astrule_sql}.
 *
 * <p>The logic mapping column keeps the historical single-p spelling
 * {@code rule_maped_logic}.</p>
 */
@Repository
public class ClassRuleRepository {

    private final JdbcTemplate jdbc;

    public ClassRuleRepository(PlatformDataSource platformDataSource) {
        this.jdbc = platformDataSource.jdbcTemplate();
    }

    public List<ClassAstRuleRow> findRulesByClassCode(String classCode) {
        return List.copyOf(jdbc.query(
                "SELECT RULE_CODE, CLASS_CODE, RULE_TYPE, FIELD_CODE, MTD_CODE, MTD_PARAMS, "
                        + "RULE_ORDER, RULE_TITLE, GROUP_ID FROM cjc_class_astrule "
                        + "WHERE CLASS_CODE = ? ORDER BY RULE_ORDER, RULE_CODE",
                (rs, rowNum) -> new ClassAstRuleRow(
                        rs.getString("RULE_CODE"),
                        rs.getString("CLASS_CODE"),
                        rs.getString("RULE_TYPE"),
                        rs.getString("FIELD_CODE"),
                        rs.getString("MTD_CODE"),
                        rs.getString("MTD_PARAMS"),
                        rs.getObject("RULE_ORDER") == null ? 0 : rs.getInt("RULE_ORDER"),
                        rs.getString("RULE_TITLE"),
                        rs.getString("GROUP_ID")),
                classCode));
    }

    public ClassRuleLogicRow findLogicByClassCode(String classCode) {
        List<ClassRuleLogicRow> rows = jdbc.query(
                "SELECT CLASS_CODE, RULE_LOGIC, rule_maped_logic FROM cjc_class_astrule_logic "
                        + "WHERE CLASS_CODE = ?",
                (rs, rowNum) -> new ClassRuleLogicRow(
                        rs.getString("CLASS_CODE"),
                        rs.getString("RULE_LOGIC"),
                        rs.getString("rule_maped_logic")),
                classCode);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public ClassRuleSqlRow findSqlByClassCode(String classCode) {
        List<ClassRuleSqlRow> rows = jdbc.query(
                "SELECT TOP_CLASS_CODE, BTN_CLASS_CODE, TYPE_NAMES, SQL_TEXT FROM cjc_class_astrule_sql "
                        + "WHERE BTN_CLASS_CODE = ? OR TOP_CLASS_CODE = ? "
                        + "ORDER BY TOP_CLASS_CODE, BTN_CLASS_CODE",
                (rs, rowNum) -> new ClassRuleSqlRow(
                        rs.getString("TOP_CLASS_CODE"),
                        rs.getString("BTN_CLASS_CODE"),
                        rs.getString("TYPE_NAMES"),
                        rs.getString("SQL_TEXT")),
                classCode, classCode);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public void deleteRulesByClassCode(String classCode) {
        jdbc.update("DELETE FROM cjc_class_astrule WHERE CLASS_CODE = ?", classCode);
    }

    public void insertRule(ClassAstRuleRow row, String operator) {
        jdbc.update("INSERT INTO cjc_class_astrule "
                        + "(RULE_CODE, CLASS_CODE, RULE_TYPE, FIELD_CODE, MTD_CODE, MTD_PARAMS, "
                        + "RULE_ORDER, RULE_TITLE, GROUP_ID, CREATE_USER, CREATE_TIME, "
                        + "UPDATE_USER, UPDATE_TIME) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP, ?, CURRENT_TIMESTAMP)",
                row.ruleCode(), row.classCode(), row.ruleType(), row.fieldCode(), row.mtdCode(),
                row.mtdParams(), row.ruleOrder(), row.ruleTitle(), row.groupId(),
                operator, operator);
    }

    public void upsertLogic(String classCode, String ruleLogic, String ruleMapedLogic, String operator) {
        int updated = jdbc.update("UPDATE cjc_class_astrule_logic SET RULE_LOGIC = ?, "
                        + "rule_maped_logic = ?, UPDATE_USER = ?, UPDATE_TIME = CURRENT_TIMESTAMP "
                        + "WHERE CLASS_CODE = ?",
                ruleLogic, ruleMapedLogic, operator, classCode);
        if (updated == 0) {
            jdbc.update("INSERT INTO cjc_class_astrule_logic "
                            + "(CLASS_CODE, RULE_LOGIC, rule_maped_logic, CREATE_USER, CREATE_TIME, "
                            + "UPDATE_USER, UPDATE_TIME) "
                            + "VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP, ?, CURRENT_TIMESTAMP)",
                    classCode, ruleLogic, ruleMapedLogic, operator, operator);
        }
    }

    public void upsertSql(String topClassCode, String btnClassCode, String typeNames,
                          String sqlText) {
        int updated = jdbc.update("UPDATE cjc_class_astrule_sql SET TYPE_NAMES = ?, SQL_TEXT = ? "
                        + "WHERE TOP_CLASS_CODE = ? AND BTN_CLASS_CODE = ?",
                typeNames, sqlText, topClassCode, btnClassCode);
        if (updated == 0) {
            jdbc.update("INSERT INTO cjc_class_astrule_sql "
                            + "(TOP_CLASS_CODE, BTN_CLASS_CODE, TYPE_NAMES, SQL_TEXT) VALUES (?, ?, ?, ?)",
                    topClassCode, btnClassCode, typeNames, sqlText);
        }
    }

    public record ClassAstRuleRow(String ruleCode,
                                  String classCode,
                                  String ruleType,
                                  String fieldCode,
                                  String mtdCode,
                                  String mtdParams,
                                  Integer ruleOrder,
                                  String ruleTitle,
                                  String groupId) {
    }

    public record ClassRuleLogicRow(String classCode, String ruleLogic, String ruleMapedLogic) {
    }

    public record ClassRuleSqlRow(String topClassCode, String btnClassCode,
                                  String typeNames, String sqlText) {
    }
}
