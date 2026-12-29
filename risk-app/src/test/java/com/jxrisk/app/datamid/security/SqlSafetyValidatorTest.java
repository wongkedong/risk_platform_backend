package com.jxrisk.app.datamid.security;

import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SqlSafetyValidatorTest {

    private final SqlSafetyValidator validator = new SqlSafetyValidator();

    @Test
    void acceptsSelectAndWithQueriesAndStripsTrailingSemicolon() {
        assertThat(validator.validateReadOnlySql("SELECT PORT_ID, RAT FROM tag_st_asset_ind_value ;"))
                .isEqualTo("SELECT PORT_ID, RAT FROM tag_st_asset_ind_value");
        assertThat(validator.validateReadOnlySql("WITH t AS (SELECT 1 AS x) SELECT x FROM t"))
                .startsWith("WITH");
    }

    @Test
    void rejectsMultiStatementAndCommentsAndDdlDml() {
        assertRejected("SELECT 1; DROP TABLE tag_st_asset_ind_value", "多语句");
        assertRejected("SELECT * FROM t WHERE 1=1 -- comment", "注释");
        assertRejected("SELECT * FROM t /* comment */", "注释");
        assertRejected("DELETE FROM tag_st_asset_ind_value", "SELECT/WITH");
        assertRejected("UPDATE tag_st_asset_ind_value SET RAT = 1", "SELECT/WITH");
        assertRejected("SELECT * FROM t; SELECT * FROM t2", "多语句");
    }

    @Test
    void rejectsDdlDmlKeywordsInsideSelect() {
        assertRejected("SELECT * FROM t WHERE id IN (SELECT id FROM t2) AND 1=1 DROP TABLE x", "DROP");
        assertRejected("INSERT INTO t SELECT * FROM t2", "SELECT/WITH");
        assertRejected("ALTER TABLE t ADD COLUMN x INT", "SELECT/WITH");
    }

    @Test
    void doesNotMisjudgeColumnNamesContainingKeywordSubstrings() {
        assertThat(validator.validateReadOnlySql(
                "SELECT UPDATE_TIME, DELETE_FLAG, CREATED_BY FROM t WHERE UPDATE_TIME IS NOT NULL"))
                .contains("UPDATE_TIME");
    }

    @Test
    void rejectsTableOutsideAllowlist() {
        SqlSafetyValidator restricted = new SqlSafetyValidator(List.of("tag_st_asset_ind_value", "cjc_view"));
        assertThatCode(() -> restricted.validateReadOnlySql(
                "SELECT * FROM tag_st_asset_ind_value t JOIN cjc_view v ON t.ID = v.ID"))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> restricted.validateReadOnlySql("SELECT * FROM unknown_table"))
                .isInstanceOf(PlatformException.class)
                .satisfies(ex -> assertThat(((PlatformException) ex).errorCode())
                        .isEqualTo(ErrorCode.SQL_SAFETY_REJECTED));
        assertThatThrownBy(() -> restricted.validateReadOnlySql(
                "SELECT * FROM tag_st_asset_ind_value, secret_table"))
                .isInstanceOf(PlatformException.class);
        assertThatThrownBy(() -> restricted.validateReadOnlySql(
                "SELECT * FROM tag_st_asset_ind_value WHERE ID IN (SELECT ID FROM secret_table)"))
                .isInstanceOf(PlatformException.class);
    }

    @Test
    void validatesParameterValues() {
        assertThatCode(() -> validator.validateParameterValue("DATA_DATE", "2022-08-31")).doesNotThrowAnyException();
        assertThatCode(() -> validator.validateParameterValue("PORT_IDS", "0800099C91,1100099C88"))
                .doesNotThrowAnyException();
        assertThatCode(() -> validator.validateParameterValue("IN_SEC_TAGS", List.of("一级流动性资产", "二级流动性资产")))
                .doesNotThrowAnyException();

        assertParameterRejected("1=1 --");
        assertParameterRejected("x'; DROP TABLE tag_st_asset_ind_value; --");
        assertParameterRejected("a; DROP TABLE x");
    }

    private void assertRejected(String sql, String messagePart) {
        assertThatThrownBy(() -> validator.validateReadOnlySql(sql))
                .isInstanceOf(PlatformException.class)
                .hasMessageContaining(messagePart)
                .satisfies(ex -> assertThat(((PlatformException) ex).errorCode().code()).isEqualTo("20002"));
    }

    private void assertParameterRejected(String value) {
        assertThatThrownBy(() -> validator.validateParameterValue("bad", value))
                .isInstanceOf(PlatformException.class)
                .satisfies(ex -> assertThat(((PlatformException) ex).errorCode()).isEqualTo(ErrorCode.SQL_SAFETY_REJECTED));
    }
}
