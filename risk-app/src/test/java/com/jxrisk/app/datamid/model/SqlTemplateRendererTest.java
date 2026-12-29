package com.jxrisk.app.datamid.model;

import com.jxrisk.app.datamid.security.SqlSafetyValidator;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SqlTemplateRendererTest {

    private final SqlTemplateRenderer renderer = new SqlTemplateRenderer(new SqlSafetyValidator());

    @Test
    void rendersSampleBStyleSqlWithProjectionInExpansionAndSqlPrefixParams() {
        SqlTemplateRenderer.ParamSpec dataDateSpec = new SqlTemplateRenderer.ParamSpec(
                "DATA_DATE", "Date", null, null, null, true);
        SqlTemplateRenderer.ParamSpec portIdsSpec = new SqlTemplateRenderer.ParamSpec(
                "PORT_IDS", "String", null, null, null, false);

        String template = "SELECT sqlFields[PORT_ID,RAT] FROM tag_st_asset_ind_value t "
                + "WHERE t.DATA_DATE = {DATA_DATE} AND t.PORT_ID IN ({PORT_IDS}) "
                + "AND t.PORT_ID IN ({IN_SEC_TAGS}) ORDER BY t.PORT_ID";

        SqlTemplateRenderer.RenderedSql rendered = renderer.render(template,
                Map.of(
                        "sql_DATA_DATE", "2022-08-31",
                        "PORT_IDS", "0800099C91,1100099C88",
                        "IN_SEC_TAGS", List.of("一级流动性资产", "二级流动性资产"),
                        "sql_LIMIT", 10),
                List.of(dataDateSpec, portIdsSpec),
                List.of(),
                false);

        assertThat(rendered.sql())
                .startsWith("SELECT PORT_ID, RAT FROM tag_st_asset_ind_value t")
                .contains("t.DATA_DATE = ?")
                .contains("t.PORT_ID IN (?, ?)")
                .contains("t.PORT_ID IN (?, ?)")
                .doesNotContain("sqlFields")
                .doesNotContain("{")
                .doesNotContain("__JX_BIND_");
        assertThat(rendered.projectedFields()).containsExactly("PORT_ID", "RAT");
        assertThat(rendered.positionalParams())
                .containsExactly("2022-08-31", "0800099C91", "1100099C88", "一级流动性资产", "二级流动性资产");
        assertThat(rendered.boundParams().values())
                .containsExactly("2022-08-31", "0800099C91", "1100099C88", "一级流动性资产", "二级流动性资产");
    }

    @Test
    void emptyInParameterRendersNullLiteralWithoutSqlError() {
        String template = "SELECT sqlFields[PORT_ID,RAT] FROM tag_st_asset_ind_value WHERE PORT_ID IN ({PORT_IDS})";
        SqlTemplateRenderer.ParamSpec portIdsSpec = new SqlTemplateRenderer.ParamSpec(
                "PORT_IDS", "String", null, null, null, false);
        SqlTemplateRenderer.RenderedSql rendered = renderer.render(template,
                Map.of("PORT_IDS", ""), List.of(portIdsSpec), List.of(), false);

        assertThat(rendered.sql()).contains("IN (NULL)");
        assertThat(rendered.positionalParams()).isEmpty();
    }

    @Test
    void sqlPrefixedLimitParamBindsToLimitPlaceholder() {
        SqlTemplateRenderer.RenderedSql rendered = renderer.render(
                "SELECT sqlFields[PORT_ID,RAT] FROM tag_st_asset_ind_value WHERE DATA_DATE = {DATA_DATE} LIMIT {limit}",
                Map.of("DATA_DATE", "2022-08-31", "sql_LIMIT", 10));
        assertThat(rendered.sql()).endsWith("LIMIT ?");
        assertThat(rendered.positionalParams()).containsExactly("2022-08-31", 10);
        assertThat(rendered.boundParams()).containsEntry("p1", 10);
    }

    @Test
    void supportsSelectAllProjectionAndSelectedFieldsOverride() {
        SqlTemplateRenderer.RenderedSql all = renderer.render(
                "SELECT sqlFields[*] FROM tag_st_asset_ind_value WHERE DATA_DATE = {D}",
                Map.of("D", "2022-08-31"));
        assertThat(all.sql()).startsWith("SELECT * FROM");

        SqlTemplateRenderer.RenderedSql overridden = renderer.render(
                "SELECT sqlFields[*] FROM tag_st_asset_ind_value",
                Map.of(), List.of(), List.of("PORT_ID", "RAT"));
        assertThat(overridden.sql()).isEqualTo("SELECT PORT_ID, RAT FROM tag_st_asset_ind_value");
        assertThat(overridden.projectedFields()).containsExactly("PORT_ID", "RAT");
    }

    @Test
    void repeatedPlaceholderBindsInTextualOrder() {
        SqlTemplateRenderer.RenderedSql rendered = renderer.render(
                "SELECT PORT_ID FROM t WHERE DATA_DATE = {D} OR PREV_DATE = {D}",
                Map.of("D", "2022-08-31"));
        assertThat(rendered.sql()).isEqualTo("SELECT PORT_ID FROM t WHERE DATA_DATE = ? OR PREV_DATE = ?");
        assertThat(rendered.positionalParams()).containsExactly("2022-08-31", "2022-08-31");
    }

    @Test
    void missingRequiredParameterThrows10001() {
        SqlTemplateRenderer.ParamSpec required = new SqlTemplateRenderer.ParamSpec(
                "DATA_DATE", "Date", null, null, null, true);
        assertThatThrownBy(() -> renderer.render(
                "SELECT PORT_ID FROM t WHERE DATA_DATE = {DATA_DATE}",
                Map.of(), List.of(required), List.of(), false))
                .isInstanceOf(PlatformException.class)
                .satisfies(ex -> assertThat(((PlatformException) ex).errorCode())
                        .isEqualTo(ErrorCode.INVALID_PARAMETER));
    }

    @Test
    void optionalParameterUsesDefaultValue() {
        SqlTemplateRenderer.ParamSpec optional = new SqlTemplateRenderer.ParamSpec(
                "TAG", "String", null, null, "ALL", false);
        SqlTemplateRenderer.RenderedSql rendered = renderer.render(
                "SELECT PORT_ID FROM t WHERE TAG = {TAG}", Map.of(), List.of(optional), List.of(), false);
        assertThat(rendered.positionalParams()).containsExactly("ALL");
    }

    @Test
    void trustedIdentifierAllowsDollarPlaceholderOnlyWithWhitelistValue() {
        SqlTemplateRenderer.ParamSpec trusted = new SqlTemplateRenderer.ParamSpec(
                "SORT_COL", "TRUSTED_IDENTIFIER", null, null, null, false);

        assertThatThrownBy(() -> renderer.render(
                "SELECT PORT_ID FROM t ORDER BY ${SORT_COL}",
                Map.of("SORT_COL", "PORT_ID"), List.of(), List.of(), false))
                .isInstanceOf(PlatformException.class)
                .satisfies(ex -> assertThat(((PlatformException) ex).errorCode())
                        .isEqualTo(ErrorCode.SQL_SAFETY_REJECTED));

        SqlTemplateRenderer.RenderedSql ok = renderer.render(
                "SELECT PORT_ID FROM t ORDER BY ${SORT_COL}",
                Map.of("SORT_COL", "PORT_ID"), List.of(trusted), List.of(), false);
        assertThat(ok.sql()).endsWith("ORDER BY PORT_ID");
        assertThat(ok.positionalParams()).isEmpty();

        assertThatThrownBy(() -> renderer.render(
                "SELECT PORT_ID FROM t ORDER BY ${SORT_COL}",
                Map.of("SORT_COL", "PORT_ID; DROP TABLE t"), List.of(trusted), List.of(), false))
                .isInstanceOf(PlatformException.class);
    }

    @Test
    void rejectsDangerousParameterValuesWith20002() {
        assertThatThrownBy(() -> renderer.render(
                "SELECT PORT_ID FROM t WHERE DATA_DATE = {D}",
                Map.of("D", "1=1 --")))
                .isInstanceOf(PlatformException.class)
                .satisfies(ex -> assertThat(((PlatformException) ex).errorCode())
                        .isEqualTo(ErrorCode.SQL_SAFETY_REJECTED));
        assertThatThrownBy(() -> renderer.render(
                "SELECT PORT_ID FROM t WHERE PORT_ID = {P}",
                Map.of("P", "x'; DROP TABLE t; --")))
                .isInstanceOf(PlatformException.class)
                .satisfies(ex -> assertThat(((PlatformException) ex).errorCode())
                        .isEqualTo(ErrorCode.SQL_SAFETY_REJECTED));
    }

    @Test
    void appParamListAppendsSafeWhereConditionsWhenEnabled() {
        SqlTemplateRenderer.ParamSpec dataDate = new SqlTemplateRenderer.ParamSpec(
                "DATA_DATE", "Date", "t.DATA_DATE", "=", null, false);
        SqlTemplateRenderer.ParamSpec tag = new SqlTemplateRenderer.ParamSpec(
                "SEC_TAG", "String", "t.SEC_TAG", "IN", null, false);
        String template = "SELECT sqlFields[PORT_ID,RAT] FROM tag_st_asset_ind_value t "
                + "WHERE t.PORT_ID IN ({PORT_IDS}) ORDER BY t.PORT_ID";

        SqlTemplateRenderer.RenderedSql rendered = renderer.render(template,
                Map.of("PORT_IDS", "p1,p2", "DATA_DATE", "2022-08-31", "SEC_TAG", "一级流动性资产,二级流动性资产"),
                List.of(dataDate, tag), List.of(), true);

        assertThat(rendered.sql())
                .contains("AND t.DATA_DATE = ?")
                .contains("AND t.SEC_TAG IN (?, ?)")
                .contains("ORDER BY t.PORT_ID");
        assertThat(rendered.positionalParams())
                .containsExactly("p1", "p2", "2022-08-31", "一级流动性资产", "二级流动性资产");
        int whereIdx = rendered.sql().indexOf(" WHERE ");
        int orderIdx = rendered.sql().indexOf(" ORDER BY ");
        assertThat(rendered.sql().indexOf("t.DATA_DATE = ?")).isBetween(whereIdx, orderIdx);
    }

    @Test
    void appParamListInsertsWhereWhenTemplateHasNoWhere() {
        SqlTemplateRenderer.ParamSpec dataDate = new SqlTemplateRenderer.ParamSpec(
                "DATA_DATE", "Date", "t.DATA_DATE", ">=", null, false);
        SqlTemplateRenderer.RenderedSql rendered = renderer.render(
                "SELECT PORT_ID FROM tag_st_asset_ind_value t ORDER BY t.PORT_ID",
                Map.of("DATA_DATE", "2022-08-31"), List.of(dataDate), List.of(), true);
        assertThat(rendered.sql())
                .contains("WHERE t.DATA_DATE >= ?")
                .contains("ORDER BY t.PORT_ID");
    }

    @Test
    void appParamListRejectsUnsafeOperatorOrCriteriaLeft() {
        SqlTemplateRenderer.ParamSpec badOp = new SqlTemplateRenderer.ParamSpec(
                "D", "Date", "t.DATA_DATE", "= 1 OR 1=1 --", null, false);
        assertThatThrownBy(() -> renderer.render(
                "SELECT PORT_ID FROM t", Map.of("D", "2022-08-31"), List.of(badOp), List.of(), true))
                .isInstanceOf(PlatformException.class)
                .satisfies(ex -> assertThat(((PlatformException) ex).errorCode())
                        .isEqualTo(ErrorCode.SQL_SAFETY_REJECTED));

        SqlTemplateRenderer.ParamSpec badLeft = new SqlTemplateRenderer.ParamSpec(
                "D", "Date", "t.DATA_DATE; DROP TABLE t", "=", null, false);
        assertThatThrownBy(() -> renderer.render(
                "SELECT PORT_ID FROM t", Map.of("D", "2022-08-31"), List.of(badLeft), List.of(), true))
                .isInstanceOf(PlatformException.class);
    }
}
