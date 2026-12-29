package com.jxrisk.app.features.masterdata.label;

import com.jxrisk.app.platform.config.PlatformDataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * MySQL repository for the label system tables:
 * {@code cjc_label_info}, {@code cjc_label_attr_cfg}, {@code cjc_label_params},
 * {@code cjc_label_params_ctrl} and {@code cjc_label_sat_field}.
 */
@Repository
public class LabelRepository {

    private static final String LABEL_COLUMNS =
            "LABEL_ID, LABEL_NAME, LABEL_DESC, LABEL_TYPE, LABEL_SOURCE_TABLE, "
                    + "LABEL_DYNAMIC, SORT_ORDER, DATE_DIM, LABEL_GROUP_NO";

    private final JdbcTemplate jdbc;

    public LabelRepository(PlatformDataSource platformDataSource) {
        this.jdbc = platformDataSource.jdbcTemplate();
    }

    public long count(String keyword) {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM cjc_label_info");
        List<Object> args = new ArrayList<>();
        appendKeywordFilter(sql, args, keyword);
        Long total = jdbc.queryForObject(sql.toString(), Long.class, args.toArray());
        return total == null ? 0L : total;
    }

    public List<LabelRow> findPage(String keyword, int offset, int limit) {
        StringBuilder sql = new StringBuilder("SELECT " + LABEL_COLUMNS + " FROM cjc_label_info");
        List<Object> args = new ArrayList<>();
        appendKeywordFilter(sql, args, keyword);
        sql.append(" ORDER BY SORT_ORDER, LABEL_ID LIMIT ? OFFSET ?");
        args.add(limit);
        args.add(offset);
        return List.copyOf(jdbc.query(sql.toString(), (rs, rowNum) -> mapLabel(rs), args.toArray()));
    }

    public LabelRow findById(String labelId) {
        List<LabelRow> rows = jdbc.query(
                "SELECT " + LABEL_COLUMNS + " FROM cjc_label_info WHERE LABEL_ID = ?",
                (rs, rowNum) -> mapLabel(rs), labelId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public List<LabelRow> findByIds(Collection<String> labelIds) {
        if (labelIds == null || labelIds.isEmpty()) {
            return List.of();
        }
        String placeholders = String.join(",", Collections.nCopies(labelIds.size(), "?"));
        return List.copyOf(jdbc.query(
                "SELECT " + LABEL_COLUMNS + " FROM cjc_label_info WHERE LABEL_ID IN (" + placeholders + ") "
                        + "ORDER BY SORT_ORDER, LABEL_ID",
                (rs, rowNum) -> mapLabel(rs), labelIds.toArray()));
    }

    public void insert(LabelRow row) {
        jdbc.update("INSERT INTO cjc_label_info "
                        + "(" + LABEL_COLUMNS + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                row.labelId(), row.labelName(), row.labelDesc(), row.labelType(),
                row.labelSourceTable(), row.dynamic() ? "1" : "0",
                row.sortOrder(), row.dateDim(), row.labelGroupNo());
    }

    public int update(LabelRow row) {
        return jdbc.update("UPDATE cjc_label_info SET LABEL_NAME = ?, LABEL_DESC = ?, LABEL_TYPE = ?, "
                        + "LABEL_SOURCE_TABLE = ?, LABEL_DYNAMIC = ?, SORT_ORDER = ?, DATE_DIM = ?, "
                        + "LABEL_GROUP_NO = ? WHERE LABEL_ID = ?",
                row.labelName(), row.labelDesc(), row.labelType(), row.labelSourceTable(),
                row.dynamic() ? "1" : "0", row.sortOrder(), row.dateDim(), row.labelGroupNo(),
                row.labelId());
    }

    public int delete(String labelId) {
        return jdbc.update("DELETE FROM cjc_label_info WHERE LABEL_ID = ?", labelId);
    }

    /**
     * Atomic batch update of label fields. Caller guarantees at least one update column.
     */
    public int batchAssign(Collection<String> labelIds, BatchAssignValues values) {
        List<String> sets = new ArrayList<>();
        List<Object> args = new ArrayList<>();
        if (values.labelGroupNo() != null) {
            sets.add("LABEL_GROUP_NO = ?");
            args.add(values.labelGroupNo());
        }
        if (values.labelType() != null) {
            sets.add("LABEL_TYPE = ?");
            args.add(values.labelType());
        }
        if (values.dynamic() != null) {
            sets.add("LABEL_DYNAMIC = ?");
            args.add(values.dynamic() ? "1" : "0");
        }
        if (values.labelDesc() != null) {
            sets.add("LABEL_DESC = ?");
            args.add(values.labelDesc());
        }
        if (values.sortOrder() != null) {
            sets.add("SORT_ORDER = ?");
            args.add(values.sortOrder());
        }
        if (values.dateDim() != null) {
            sets.add("DATE_DIM = ?");
            args.add(values.dateDim());
        }
        if (values.labelSourceTable() != null) {
            sets.add("LABEL_SOURCE_TABLE = ?");
            args.add(values.labelSourceTable());
        }
        if (sets.isEmpty()) {
            return 0;
        }
        String placeholders = String.join(",", Collections.nCopies(labelIds.size(), "?"));
        String sql = "UPDATE cjc_label_info SET " + String.join(", ", sets)
                + " WHERE LABEL_ID IN (" + placeholders + ")";
        args.addAll(labelIds);
        return jdbc.update(sql, args.toArray());
    }

    public List<LabelAttrCfgRow> findAttrCfgByLabelId(String labelId) {
        return List.copyOf(jdbc.query(
                "SELECT seq_no, related_label_id, label_decimal, label_numdate_type, label_width, "
                        + "label_num_type, label_desc FROM cjc_label_attr_cfg "
                        + "WHERE related_label_id = ? ORDER BY seq_no",
                (rs, rowNum) -> new LabelAttrCfgRow(
                        rs.getString("seq_no"),
                        rs.getString("related_label_id"),
                        rs.getString("label_decimal"),
                        rs.getString("label_numdate_type"),
                        rs.getString("label_width"),
                        rs.getString("label_num_type"),
                        rs.getString("label_desc")),
                labelId));
    }

    public List<LabelParamRow> findParamsByLabelId(String labelId) {
        return List.copyOf(jdbc.query(
                "SELECT SEQ_NO, PARAM_CTRL, IND_ID, FIELD_NAME, PARAM_DESC, PARAM, SOURCE_TABLE, "
                        + "REQUIRE, CALC_METHOD, LABEL_DYNAMIC FROM cjc_label_params "
                        + "WHERE IND_ID = ? ORDER BY SEQ_NO",
                (rs, rowNum) -> new LabelParamRow(
                        rs.getString("SEQ_NO"),
                        rs.getString("PARAM_CTRL"),
                        rs.getString("IND_ID"),
                        rs.getString("FIELD_NAME"),
                        rs.getString("PARAM_DESC"),
                        rs.getString("PARAM"),
                        rs.getString("SOURCE_TABLE"),
                        rs.getString("REQUIRE"),
                        rs.getString("CALC_METHOD"),
                        rs.getString("LABEL_DYNAMIC")),
                labelId));
    }

    public List<LabelParamCtrlRow> findParamCtrlsBySeqNos(Collection<String> seqNos) {
        if (seqNos == null || seqNos.isEmpty()) {
            return List.of();
        }
        String placeholders = String.join(",", Collections.nCopies(seqNos.size(), "?"));
        return List.copyOf(jdbc.query(
                "SELECT SEQ_NO, PARAM_NAME, PARAM_DESC, PARAM_TYPE, PARAM_CODE "
                        + "FROM cjc_label_params_ctrl WHERE SEQ_NO IN (" + placeholders + ") ORDER BY SEQ_NO",
                (rs, rowNum) -> new LabelParamCtrlRow(
                        rs.getString("SEQ_NO"),
                        rs.getString("PARAM_NAME"),
                        rs.getString("PARAM_DESC"),
                        rs.getString("PARAM_TYPE"),
                        rs.getString("PARAM_CODE")),
                seqNos.toArray()));
    }

    public List<LabelSatFieldRow> findSatFields(String busType) {
        String base = "SELECT SEQ_NO, BUS_TYPE, FIELD, ALGO, ALGO_PARAMS, ALGO_TYPE FROM cjc_label_sat_field";
        if (busType == null || busType.isBlank()) {
            return List.copyOf(jdbc.query(base + " ORDER BY BUS_TYPE, SEQ_NO",
                    (rs, rowNum) -> mapSatField(rs)));
        }
        return List.copyOf(jdbc.query(base + " WHERE BUS_TYPE = ? ORDER BY SEQ_NO",
                (rs, rowNum) -> mapSatField(rs), busType));
    }

    private static void appendKeywordFilter(StringBuilder sql, List<Object> args, String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return;
        }
        String pattern = "%" + keyword.trim() + "%";
        sql.append(" WHERE (LABEL_ID LIKE ? OR LABEL_NAME LIKE ? OR LABEL_DESC LIKE ?)");
        args.add(pattern);
        args.add(pattern);
        args.add(pattern);
    }

    private static LabelRow mapLabel(java.sql.ResultSet rs) throws java.sql.SQLException {
        String dynamic = rs.getString("LABEL_DYNAMIC");
        return new LabelRow(
                rs.getString("LABEL_ID"),
                rs.getString("LABEL_NAME"),
                rs.getString("LABEL_DESC"),
                rs.getString("LABEL_TYPE"),
                rs.getString("LABEL_SOURCE_TABLE"),
                "1".equals(dynamic) || "true".equalsIgnoreCase(dynamic),
                rs.getObject("SORT_ORDER") == null ? 0 : rs.getInt("SORT_ORDER"),
                rs.getString("DATE_DIM"),
                rs.getString("LABEL_GROUP_NO"));
    }

    private static LabelSatFieldRow mapSatField(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new LabelSatFieldRow(
                rs.getString("SEQ_NO"),
                rs.getString("BUS_TYPE"),
                rs.getString("FIELD"),
                rs.getString("ALGO"),
                rs.getString("ALGO_PARAMS"),
                rs.getString("ALGO_TYPE"));
    }

    public record LabelRow(String labelId,
                           String labelName,
                           String labelDesc,
                           String labelType,
                           String labelSourceTable,
                           boolean dynamic,
                           Integer sortOrder,
                           String dateDim,
                           String labelGroupNo) {
    }

    public record BatchAssignValues(String labelGroupNo,
                                    String labelType,
                                    Boolean dynamic,
                                    String labelDesc,
                                    Integer sortOrder,
                                    String dateDim,
                                    String labelSourceTable) {
    }

    public record LabelAttrCfgRow(String seqNo, String relatedLabelId, String labelDecimal,
                                  String labelNumdateType, String labelWidth, String labelNumType,
                                  String labelDesc) {
    }

    public record LabelParamRow(String seqNo, String paramCtrl, String indId, String fieldName,
                                String paramDesc, String param, String sourceTable, String require,
                                String calcMethod, String labelDynamic) {
    }

    public record LabelParamCtrlRow(String seqNo, String paramName, String paramDesc,
                                    String paramType, String paramCode) {
    }

    public record LabelSatFieldRow(String seqNo, String busType, String field, String algo,
                                   String algoParams, String algoType) {
    }
}
