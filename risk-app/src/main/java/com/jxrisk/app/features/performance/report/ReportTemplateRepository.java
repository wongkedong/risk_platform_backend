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
 * MySQL repository for report templates, panel collections and product-kind index
 * configuration: {@code tm_custom_template} (10 columns),
 * {@code tm_chart_panel_collect} (13 columns) and {@code ptl_kind_conf_info} (9 columns).
 */
@Repository
@ConditionalOnProperty(name = "features.performance.enabled", havingValue = "true", matchIfMissing = true)
public class ReportTemplateRepository {

    public static final String TABLE_TEMPLATE = "tm_custom_template";
    public static final String TABLE_COLLECT = "tm_chart_panel_collect";
    public static final String TABLE_KIND_CONF = "ptl_kind_conf_info";

    private static final String SELECT_TEMPLATE_COLUMNS =
            "ID, TEMPLATE_NAME, TEMPLATE_TYPE, TEMPLATE_PURPOSE, TEMPLATE_STR, VERSION, "
                    + "TM_CREATER, TM_CREATETIME, TM_UPDATER, TM_UPDATETIME";

    private static final String SELECT_COLLECT_COLUMNS =
            "ID, PANEL_ID, COLLECT_ORDER, IS_DEFAULT, TM_CREATETIME, TM_CREATER, TM_ORGID, "
                    + "TM_UPDATETIME, TM_UPDATER, TM_EFFECTFLAG, TM_FIELD1, TM_FIELD2, TM_FIELD3";

    private static final String SELECT_KIND_CONF_COLUMNS =
            "PROD_KIND_ID, PROD_KIND_NAME, INDEX_CODE, CONF_PARAMS, CREATE_USER, CREATE_DEPT, "
                    + "CREATE_TIME, UPDATE_USER, UPDATE_TIME";

    private final JdbcTemplate jdbc;

    public ReportTemplateRepository(PlatformDataSource platformDataSource) {
        this.jdbc = platformDataSource.jdbcTemplate();
    }

    // ------------------------------------------------------------------ templates

    public List<TemplateRow> findAllTemplates(String templateType) {
        StringBuilder sql = new StringBuilder("SELECT " + SELECT_TEMPLATE_COLUMNS + " FROM " + TABLE_TEMPLATE
                + " WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (templateType != null && !templateType.isBlank()) {
            sql.append(" AND TEMPLATE_TYPE = ?");
            args.add(templateType.trim());
        }
        sql.append(" ORDER BY TM_CREATETIME DESC, ID");
        return List.copyOf(jdbc.query(sql.toString(), (rs, rowNum) -> mapTemplate(rs), args.toArray()));
    }

    public TemplateRow findTemplateById(String id) {
        List<TemplateRow> rows = jdbc.query(
                "SELECT " + SELECT_TEMPLATE_COLUMNS + " FROM " + TABLE_TEMPLATE + " WHERE ID = ?",
                (rs, rowNum) -> mapTemplate(rs), id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public int insertTemplate(TemplateRow row) {
        return jdbc.update(
                "INSERT INTO " + TABLE_TEMPLATE + " (ID, TEMPLATE_NAME, TEMPLATE_TYPE, TEMPLATE_PURPOSE, "
                        + "TEMPLATE_STR, VERSION, TM_CREATER, TM_CREATETIME, TM_UPDATER, TM_UPDATETIME) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                row.id(),
                row.templateName(),
                row.templateType(),
                row.templatePurpose(),
                row.templateStr(),
                row.version(),
                row.tmCreater(),
                row.tmCreateTime(),
                row.tmUpdater(),
                row.tmUpdateTime());
    }

    public int updateTemplate(TemplateRow row) {
        return jdbc.update(
                "UPDATE " + TABLE_TEMPLATE + " SET TEMPLATE_NAME = ?, TEMPLATE_TYPE = ?, "
                        + "TEMPLATE_PURPOSE = ?, TEMPLATE_STR = ?, VERSION = ?, TM_UPDATER = ?, "
                        + "TM_UPDATETIME = ? WHERE ID = ?",
                row.templateName(),
                row.templateType(),
                row.templatePurpose(),
                row.templateStr(),
                row.version(),
                row.tmUpdater(),
                row.tmUpdateTime(),
                row.id());
    }

    public int deleteTemplate(String id) {
        return jdbc.update("DELETE FROM " + TABLE_TEMPLATE + " WHERE ID = ?", id);
    }

    // ------------------------------------------------------------------ collections

    public List<CollectRow> findAllCollections(String panelId, String creater) {
        StringBuilder sql = new StringBuilder("SELECT " + SELECT_COLLECT_COLUMNS + " FROM " + TABLE_COLLECT
                + " WHERE TM_EFFECTFLAG = '1'");
        List<Object> args = new ArrayList<>();
        if (panelId != null && !panelId.isBlank()) {
            sql.append(" AND PANEL_ID = ?");
            args.add(panelId.trim());
        }
        if (creater != null && !creater.isBlank()) {
            sql.append(" AND TM_CREATER = ?");
            args.add(creater.trim());
        }
        sql.append(" ORDER BY COLLECT_ORDER, TM_CREATETIME, ID");
        return List.copyOf(jdbc.query(sql.toString(), (rs, rowNum) -> mapCollect(rs), args.toArray()));
    }

    public CollectRow findCollectionById(String id) {
        List<CollectRow> rows = jdbc.query(
                "SELECT " + SELECT_COLLECT_COLUMNS + " FROM " + TABLE_COLLECT + " WHERE ID = ?",
                (rs, rowNum) -> mapCollect(rs), id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public int insertCollection(CollectRow row) {
        return jdbc.update(
                "INSERT INTO " + TABLE_COLLECT + " (ID, PANEL_ID, COLLECT_ORDER, IS_DEFAULT, "
                        + "TM_CREATETIME, TM_CREATER, TM_ORGID, TM_UPDATETIME, TM_UPDATER, TM_EFFECTFLAG, "
                        + "TM_FIELD1, TM_FIELD2, TM_FIELD3) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                row.id(),
                row.panelId(),
                row.collectOrder(),
                row.isDefault(),
                timestamp(row.tmCreateTime()),
                row.tmCreater(),
                row.tmOrgId(),
                timestamp(row.tmUpdateTime()),
                row.tmUpdater(),
                row.tmEffectFlag(),
                row.tmField1(),
                row.tmField2(),
                row.tmField3());
    }

    public int deleteCollection(String id) {
        return jdbc.update("DELETE FROM " + TABLE_COLLECT + " WHERE ID = ?", id);
    }

    // ------------------------------------------------------------------ kind config

    public List<KindConfRow> findAllKindConfigs() {
        return List.copyOf(jdbc.query(
                "SELECT " + SELECT_KIND_CONF_COLUMNS + " FROM " + TABLE_KIND_CONF
                        + " ORDER BY CREATE_TIME, PROD_KIND_ID",
                (rs, rowNum) -> mapKindConf(rs)));
    }

    public KindConfRow findKindConfById(String prodKindId) {
        List<KindConfRow> rows = jdbc.query(
                "SELECT " + SELECT_KIND_CONF_COLUMNS + " FROM " + TABLE_KIND_CONF + " WHERE PROD_KIND_ID = ?",
                (rs, rowNum) -> mapKindConf(rs), prodKindId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public int insertKindConf(KindConfRow row) {
        return jdbc.update(
                "INSERT INTO " + TABLE_KIND_CONF + " (PROD_KIND_ID, PROD_KIND_NAME, INDEX_CODE, "
                        + "CONF_PARAMS, CREATE_USER, CREATE_DEPT, CREATE_TIME, UPDATE_USER, UPDATE_TIME) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                row.prodKindId(),
                row.prodKindName(),
                row.indexCode(),
                row.confParams(),
                row.createUser(),
                row.createDept(),
                timestamp(row.createTime()),
                row.updateUser(),
                timestamp(row.updateTime()));
    }

    public int updateKindConf(KindConfRow row) {
        return jdbc.update(
                "UPDATE " + TABLE_KIND_CONF + " SET PROD_KIND_NAME = ?, INDEX_CODE = ?, CONF_PARAMS = ?, "
                        + "CREATE_DEPT = ?, UPDATE_USER = ?, UPDATE_TIME = ? WHERE PROD_KIND_ID = ?",
                row.prodKindName(),
                row.indexCode(),
                row.confParams(),
                row.createDept(),
                row.updateUser(),
                timestamp(row.updateTime()),
                row.prodKindId());
    }

    public int deleteKindConf(String prodKindId) {
        return jdbc.update("DELETE FROM " + TABLE_KIND_CONF + " WHERE PROD_KIND_ID = ?", prodKindId);
    }

    // ------------------------------------------------------------------ mapping

    private static TemplateRow mapTemplate(ResultSet rs) throws SQLException {
        long versionValue = rs.getLong("VERSION");
        Long version = rs.wasNull() ? null : versionValue;
        return new TemplateRow(
                rs.getString("ID"),
                rs.getString("TEMPLATE_NAME"),
                rs.getString("TEMPLATE_TYPE"),
                rs.getString("TEMPLATE_PURPOSE"),
                rs.getString("TEMPLATE_STR"),
                version,
                rs.getString("TM_CREATER"),
                rs.getString("TM_CREATETIME"),
                rs.getString("TM_UPDATER"),
                rs.getString("TM_UPDATETIME"));
    }

    private static CollectRow mapCollect(ResultSet rs) throws SQLException {
        int orderValue = rs.getInt("COLLECT_ORDER");
        Integer collectOrder = rs.wasNull() ? null : orderValue;
        return new CollectRow(
                rs.getString("ID"),
                rs.getString("PANEL_ID"),
                collectOrder,
                rs.getString("IS_DEFAULT"),
                dateTime(rs, "TM_CREATETIME"),
                rs.getString("TM_CREATER"),
                rs.getString("TM_ORGID"),
                dateTime(rs, "TM_UPDATETIME"),
                rs.getString("TM_UPDATER"),
                rs.getString("TM_EFFECTFLAG"),
                rs.getString("TM_FIELD1"),
                rs.getString("TM_FIELD2"),
                rs.getString("TM_FIELD3"));
    }

    private static KindConfRow mapKindConf(ResultSet rs) throws SQLException {
        return new KindConfRow(
                rs.getString("PROD_KIND_ID"),
                rs.getString("PROD_KIND_NAME"),
                rs.getString("INDEX_CODE"),
                rs.getString("CONF_PARAMS"),
                rs.getString("CREATE_USER"),
                rs.getString("CREATE_DEPT"),
                dateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"),
                dateTime(rs, "UPDATE_TIME"));
    }

    private static Timestamp timestamp(LocalDateTime value) {
        return value == null ? null : Timestamp.valueOf(value);
    }

    private static LocalDateTime dateTime(ResultSet rs, String column) throws SQLException {
        Timestamp ts = rs.getTimestamp(column);
        return ts == null ? null : ts.toLocalDateTime();
    }

    public record TemplateRow(
            String id,
            String templateName,
            String templateType,
            String templatePurpose,
            String templateStr,
            Long version,
            String tmCreater,
            String tmCreateTime,
            String tmUpdater,
            String tmUpdateTime) {
    }

    public record CollectRow(
            String id,
            String panelId,
            Integer collectOrder,
            String isDefault,
            LocalDateTime tmCreateTime,
            String tmCreater,
            String tmOrgId,
            LocalDateTime tmUpdateTime,
            String tmUpdater,
            String tmEffectFlag,
            String tmField1,
            String tmField2,
            String tmField3) {
    }

    public record KindConfRow(
            String prodKindId,
            String prodKindName,
            String indexCode,
            String confParams,
            String createUser,
            String createDept,
            LocalDateTime createTime,
            String updateUser,
            LocalDateTime updateTime) {
    }
}
