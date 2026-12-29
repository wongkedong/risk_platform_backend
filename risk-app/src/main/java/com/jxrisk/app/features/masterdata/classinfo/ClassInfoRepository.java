package com.jxrisk.app.features.masterdata.classinfo;

import com.jxrisk.app.platform.config.PlatformDataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * MySQL repository owning {@code cjc_class_info} and the classification mapping tables
 * ({@code cjc_class_info_map}, {@code cjc_class_data_role}, {@code cjc_class_data_user},
 * {@code cjc_class_report_map}, {@code sys_field_mapper}).
 */
@Repository
public class ClassInfoRepository {

    private static final String NODE_COLUMNS =
            "CODE, FATHERNODE, GROUPLEVEL, ORDER_NO, TYPE_NAME, TYPE_CODE, ACTIVE_FLAG";

    private final JdbcTemplate jdbc;

    public ClassInfoRepository(PlatformDataSource platformDataSource) {
        this.jdbc = platformDataSource.jdbcTemplate();
    }

    public List<ClassNodeRow> findActiveNodes() {
        return List.copyOf(jdbc.query(
                "SELECT " + NODE_COLUMNS + " FROM cjc_class_info "
                        + "WHERE ACTIVE_FLAG = 1 ORDER BY ORDER_NO, CODE",
                (rs, rowNum) -> mapNode(rs)));
    }

    public ClassNodeRow findNodeByCode(String code) {
        List<ClassNodeRow> rows = jdbc.query(
                "SELECT " + NODE_COLUMNS + " FROM cjc_class_info WHERE CODE = ?",
                (rs, rowNum) -> mapNode(rs), code);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public void insertNode(ClassNodeRow row, String operator) {
        jdbc.update("INSERT INTO cjc_class_info "
                        + "(CODE, FATHERNODE, GROUPLEVEL, ORDER_NO, TYPE_NAME, TYPE_CODE, ACTIVE_FLAG, "
                        + "CREATE_USER, CREATE_TIME, UPDATE_USER, UPDATE_TIME) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP, ?, CURRENT_TIMESTAMP)",
                row.code(), row.parentCode(), row.level(), row.orderNo(), row.name(),
                row.typeCode(), row.active() ? 1 : 0, operator, operator);
    }

    public int updateNode(ClassNodeRow row, String operator) {
        return jdbc.update("UPDATE cjc_class_info SET FATHERNODE = ?, GROUPLEVEL = ?, ORDER_NO = ?, "
                        + "TYPE_NAME = ?, TYPE_CODE = ?, ACTIVE_FLAG = ?, UPDATE_USER = ?, "
                        + "UPDATE_TIME = CURRENT_TIMESTAMP WHERE CODE = ?",
                row.parentCode(), row.level(), row.orderNo(), row.name(), row.typeCode(),
                row.active() ? 1 : 0, operator, row.code());
    }

    /**
     * Logical delete: {@code ACTIVE_FLAG = 0} (1 active, 0 deleted).
     */
    public int deactivateNode(String code, String operator) {
        return jdbc.update("UPDATE cjc_class_info SET ACTIVE_FLAG = 0, UPDATE_USER = ?, "
                + "UPDATE_TIME = CURRENT_TIMESTAMP WHERE CODE = ? AND ACTIVE_FLAG = 1", operator, code);
    }

    public List<ClassInfoMapRow> findInfoMapsByClassCode(String classCode) {
        return List.copyOf(jdbc.query(
                "SELECT SEQ_NO, CLASS_INFO_ID, RELATED_ID, RELATED_TYPE FROM cjc_class_info_map "
                        + "WHERE CLASS_INFO_ID = ? ORDER BY SEQ_NO",
                (rs, rowNum) -> new ClassInfoMapRow(
                        rs.getString("SEQ_NO"),
                        rs.getString("CLASS_INFO_ID"),
                        rs.getString("RELATED_ID"),
                        rs.getInt("RELATED_TYPE")),
                classCode));
    }

    public List<DataRoleRow> findDataRolesByClassCode(String classCode) {
        return List.copyOf(jdbc.query(
                "SELECT SEQ_NO, DATA_ROLE_ID, CLASS_CODE, CLASS_TYPE FROM cjc_class_data_role "
                        + "WHERE CLASS_CODE = ? ORDER BY SEQ_NO",
                (rs, rowNum) -> new DataRoleRow(
                        rs.getString("SEQ_NO"),
                        rs.getString("DATA_ROLE_ID"),
                        rs.getString("CLASS_CODE"),
                        rs.getInt("CLASS_TYPE")),
                classCode));
    }

    public List<DataUserRow> findDataUsers(String userId) {
        if (userId == null || userId.isBlank()) {
            return List.copyOf(jdbc.query(
                    "SELECT SEQ_NO, USER_ID, PORT_ID FROM cjc_class_data_user ORDER BY SEQ_NO",
                    (rs, rowNum) -> new DataUserRow(
                            rs.getString("SEQ_NO"),
                            rs.getString("USER_ID"),
                            rs.getString("PORT_ID"))));
        }
        return List.copyOf(jdbc.query(
                "SELECT SEQ_NO, USER_ID, PORT_ID FROM cjc_class_data_user "
                        + "WHERE USER_ID = ? ORDER BY SEQ_NO",
                (rs, rowNum) -> new DataUserRow(
                        rs.getString("SEQ_NO"),
                        rs.getString("USER_ID"),
                        rs.getString("PORT_ID")),
                userId));
    }

    public List<ReportMapRow> findReportMapsByClassCode(String classCode) {
        return List.copyOf(jdbc.query(
                "SELECT REPORT_ID, CLASS_CODE, REPORT_NAME, REPORT_PARAMS, ORDER_NO "
                        + "FROM cjc_class_report_map WHERE CLASS_CODE = ? ORDER BY ORDER_NO, REPORT_ID",
                (rs, rowNum) -> new ReportMapRow(
                        rs.getString("REPORT_ID"),
                        rs.getString("CLASS_CODE"),
                        rs.getString("REPORT_NAME"),
                        rs.getString("REPORT_PARAMS"),
                        rs.getObject("ORDER_NO") == null ? null : rs.getInt("ORDER_NO")),
                classCode));
    }

    public List<FieldMapperRow> findFieldMappers(String tableCode) {
        if (tableCode == null || tableCode.isBlank()) {
            return List.copyOf(jdbc.query(
                    "SELECT TABLE_CODE, TABLE_CODE_ALIAS, FIELD_CODE, FIELD_NAME, RULE_TYPE, "
                            + "VALUE_MAPPER, CALC_METHOD FROM sys_field_mapper "
                            + "ORDER BY TABLE_CODE, FIELD_CODE",
                    (rs, rowNum) -> mapFieldMapper(rs)));
        }
        return List.copyOf(jdbc.query(
                "SELECT TABLE_CODE, TABLE_CODE_ALIAS, FIELD_CODE, FIELD_NAME, RULE_TYPE, "
                        + "VALUE_MAPPER, CALC_METHOD FROM sys_field_mapper "
                        + "WHERE TABLE_CODE = ? ORDER BY FIELD_CODE",
                (rs, rowNum) -> mapFieldMapper(rs), tableCode));
    }

    private static ClassNodeRow mapNode(java.sql.ResultSet rs) throws java.sql.SQLException {
        int activeFlag = rs.getInt("ACTIVE_FLAG");
        return new ClassNodeRow(
                rs.getString("CODE"),
                rs.getString("FATHERNODE"),
                rs.getString("TYPE_NAME"),
                rs.getObject("TYPE_CODE") == null ? null : rs.getInt("TYPE_CODE"),
                rs.getObject("GROUPLEVEL") == null ? null : rs.getInt("GROUPLEVEL"),
                rs.getObject("ORDER_NO") == null ? null : rs.getInt("ORDER_NO"),
                activeFlag == 1);
    }

    private static FieldMapperRow mapFieldMapper(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new FieldMapperRow(
                rs.getString("TABLE_CODE"),
                rs.getString("TABLE_CODE_ALIAS"),
                rs.getString("FIELD_CODE"),
                rs.getString("FIELD_NAME"),
                rs.getString("RULE_TYPE"),
                rs.getString("VALUE_MAPPER"),
                rs.getString("CALC_METHOD"));
    }

    public record ClassNodeRow(String code,
                               String parentCode,
                               String name,
                               Integer typeCode,
                               Integer level,
                               Integer orderNo,
                               boolean active) {
    }

    public record ClassInfoMapRow(String seqNo, String classInfoId, String relatedId, Integer relatedType) {
    }

    public record DataRoleRow(String seqNo, String dataRoleId, String classCode, Integer classType) {
    }

    public record DataUserRow(String seqNo, String userId, String portId) {
    }

    public record ReportMapRow(String reportId, String classCode, String reportName,
                               String reportParams, Integer orderNo) {
    }

    public record FieldMapperRow(String tableCode, String tableCodeAlias, String fieldCode,
                                 String fieldName, String ruleType, String valueMapper,
                                 String calcMethod) {
    }
}
