package com.jxrisk.app.datamid.model;

import com.jxdatamid.spi.dialect.DataSourceType;
import com.jxdatamid.spi.model.ExecutionContext;
import com.jxdatamid.spi.model.TabularResult;
import com.jxrisk.app.datamid.api.ModelQueryController;
import com.jxrisk.app.datamid.datasource.DataSourceRegistry;
import com.jxrisk.app.datamid.security.SqlSafetyValidator;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.app.platform.web.GlobalExceptionHandler;
import com.jxrisk.ext.api.ErrorCode;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SqlModelExecutionTest {

    private static final String MODEL_CODE = "liq_asset_ratio_ptl_md";

    private JdbcDataSource dataSource;
    private MetadataRepository metadataRepository;
    private DataSourceRegistry registry;
    private SqlUnitModelExecutor unitExecutor;
    private CompositeModelExecutor compositeExecutor;
    private ModelQueryController controller;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() throws Exception {
        String dbName = "model_test_" + UUID.randomUUID().toString().replace("-", "");
        String url = "jdbc:h2:mem:" + dbName + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        dataSource = new JdbcDataSource();
        dataSource.setURL(url);
        dataSource.setUser("sa");
        dataSource.setPassword("");
        createMetadataTables();
        seedBusinessData();
        seedMetadata(url);

        metadataRepository = new MetadataRepository(dataSource);
        registry = new DataSourceRegistry(metadataRepository);
        assertThat(registry.findDialect(DataSourceType.MYSQL)).isPresent();
        SqlTemplateRenderer renderer = new SqlTemplateRenderer(new SqlSafetyValidator());
        unitExecutor = new SqlUnitModelExecutor(metadataRepository, registry, renderer);
        compositeExecutor = new CompositeModelExecutor(metadataRepository, unitExecutor);
        controller = new ModelQueryController(metadataRepository, unitExecutor, compositeExecutor);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private void createMetadataTables() throws Exception {
        try (Connection conn = dataSource.getConnection(); Statement st = conn.createStatement()) {
            st.execute("CREATE TABLE jxd_datamodel_datasource ("
                    + "SEQ_NO VARCHAR(32) PRIMARY KEY, DATA_SOURCE_NAME VARCHAR(100), DB_TYPE VARCHAR(32), "
                    + "DB_URL VARCHAR(1024), DATA_BASE VARCHAR(100), DB_USER VARCHAR(32), DB_PASS_CODE VARCHAR(200), "
                    + "MAXCONNE INT, MAXSHARE INT, MINCACHE INT)");
            st.execute("CREATE TABLE jxd_datamodel_single ("
                    + "MODEL_CODE VARCHAR(100) PRIMARY KEY, CLASS_INFO_ID VARCHAR(32), MODEL_NAME VARCHAR(100), "
                    + "MODEL_DESC VARCHAR(200), MODEL_TYPE VARCHAR(32), READ_DB_TYPE VARCHAR(32), "
                    + "WRITE_DB_TYPE VARCHAR(32), IS_APPEND TINYINT DEFAULT 0)");
            st.execute("CREATE TABLE jxd_datamodel_field ("
                    + "SEQ_NO VARCHAR(32), FIELD_KEY VARCHAR(100), FIELD_ALIAS VARCHAR(100), FIELD_LABEL VARCHAR(150), "
                    + "FIELD_TYPE VARCHAR(32), FIELD_DESC VARCHAR(150), model_code VARCHAR(64), "
                    + "BACK_FUNC VARCHAR(200), field_hide TINYINT DEFAULT 0)");
            st.execute("CREATE TABLE jxd_datamodel_readinfo ("
                    + "SEQ_NO VARCHAR(32), READINFO_ID VARCHAR(32), DATASOURCE_ID VARCHAR(32), DBTYPE VARCHAR(32), "
                    + "`SQL` CLOB, model_code VARCHAR(64))");
            st.execute("CREATE TABLE jxd_singlemodel_params ("
                    + "SEQ_NO VARCHAR(32), model_code VARCHAR(100), PARAM_DESC VARCHAR(100), PARAM_TYPE VARCHAR(32), "
                    + "PARAM VARCHAR(32), CRITERIA_LEFT VARCHAR(100), CALC_METHOD VARCHAR(32), "
                    + "DEFAULT_VALUE VARCHAR(100), must_not_empty TINYINT DEFAULT 0)");
            st.execute("CREATE TABLE jxd_datamodel_dubbo ("
                    + "MODEL_CODE VARCHAR(32) PRIMARY KEY, CLASS_INFO_ID VARCHAR(32), MODEL_NAME VARCHAR(32), "
                    + "MODEL_DESC VARCHAR(32), IND_LEVEL VARCHAR(32))");
            st.execute("CREATE TABLE jxd_dmdubbo_field ("
                    + "SEQ_NO VARCHAR(32), MODEL_CODE VARCHAR(32), SINGLE_MODEL_CODE VARCHAR(32), "
                    + "FIELD_KEY VARCHAR(32), FIELD_ALIAS VARCHAR(32), FIELD_LABEL VARCHAR(32), "
                    + "FIELD_TYPE VARCHAR(32), FIELD_DESC VARCHAR(32), field_hide TINYINT DEFAULT 0)");
            st.execute("CREATE TABLE jxd_dubmodel_params ("
                    + "SEQ_NO VARCHAR(32), MODEL_CODE VARCHAR(32), PARAM_NAME VARCHAR(32), PARAM_TYPE VARCHAR(32), "
                    + "PARAM_DESC VARCHAR(32), CALC_METHOD VARCHAR(32), FIELD_NAME VARCHAR(100))");
            st.execute("CREATE TABLE cjc_class_index_map ("
                    + "CLASS_INFO_ID VARCHAR(32) PRIMARY KEY, INDEX_TEXT CLOB)");
            st.execute("CREATE TABLE tag_st_asset_ind_value ("
                    + "PORT_ID VARCHAR(64), RAT DECIMAL(18,6), DATA_DATE VARCHAR(20))");
        }
    }

    private void seedBusinessData() throws Exception {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "INSERT INTO tag_st_asset_ind_value (PORT_ID, RAT, DATA_DATE) VALUES (?, ?, ?)")) {
            insertRow(ps, "p1", new BigDecimal("0.500000"), "2022-08-31");
            insertRow(ps, "p2", new BigDecimal("0.250000"), "2022-08-31");
            insertRow(ps, "p3", new BigDecimal("0.750000"), "2022-08-31");
            insertRow(ps, "p1", new BigDecimal("0.100000"), "2022-08-30");
        }
    }

    private static void insertRow(PreparedStatement ps, String portId, BigDecimal rat, String dataDate) throws Exception {
        ps.setString(1, portId);
        ps.setBigDecimal(2, rat);
        ps.setString(3, dataDate);
        ps.executeUpdate();
    }

    private void seedMetadata(String h2Url) throws Exception {
        try (Connection conn = dataSource.getConnection(); Statement st = conn.createStatement()) {
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO jxd_datamodel_datasource (SEQ_NO, DATA_SOURCE_NAME, DB_TYPE, DB_URL, DATA_BASE, DB_USER, DB_PASS_CODE, MAXCONNE, MAXSHARE, MINCACHE) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                ps.setString(1, "DS_H2");
                ps.setString(2, "h2-mysql");
                ps.setString(3, "1");
                ps.setString(4, h2Url);
                ps.setString(5, "test");
                ps.setString(6, "sa");
                ps.setString(7, "");
                ps.setInt(8, 5);
                ps.setInt(9, 0);
                ps.setInt(10, 1);
                ps.executeUpdate();

                ps.setString(1, "DS_PG");
                ps.setString(2, "postgres-stub");
                ps.setString(3, "4");
                ps.setString(4, "jdbc:postgresql://127.0.0.1:5432/cebrisk");
                ps.setString(5, "cebrisk");
                ps.setString(6, "pguser");
                ps.setString(7, "pgpass");
                ps.setInt(8, 2);
                ps.setInt(9, 0);
                ps.setInt(10, 0);
                ps.executeUpdate();
            }
            st.execute("INSERT INTO jxd_datamodel_single (MODEL_CODE, CLASS_INFO_ID, MODEL_NAME, MODEL_DESC, MODEL_TYPE, READ_DB_TYPE, WRITE_DB_TYPE, IS_APPEND) "
                    + "VALUES ('" + MODEL_CODE + "', 'C_LIQ', '流动性资产比例', 'sample B style model', 'SQL', '1', '1', 0)");
            st.execute("INSERT INTO jxd_datamodel_field (SEQ_NO, FIELD_KEY, FIELD_ALIAS, FIELD_LABEL, FIELD_TYPE, FIELD_DESC, model_code, field_hide) VALUES "
                    + "('F1', 'PORT_ID', 'PORT_ID', '组合代码', 'VARCHAR', '组合代码', '" + MODEL_CODE + "', 0),"
                    + "('F2', 'RAT', 'RAT', '占比', 'DECIMAL', '占比', '" + MODEL_CODE + "', 0)");
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO jxd_datamodel_readinfo (SEQ_NO, READINFO_ID, DATASOURCE_ID, DBTYPE, `SQL`, model_code) VALUES (?, ?, ?, ?, ?, ?)")) {
                ps.setString(1, "R1");
                ps.setString(2, MODEL_CODE);
                ps.setString(3, "DS_H2");
                ps.setString(4, "1");
                ps.setString(5, "SELECT sqlFields[PORT_ID,RAT] FROM tag_st_asset_ind_value "
                        + "WHERE DATA_DATE = {DATA_DATE} AND PORT_ID IN ({PORT_IDS}) ORDER BY PORT_ID");
                ps.setString(6, MODEL_CODE);
                ps.executeUpdate();

                ps.setString(1, "R2");
                ps.setString(2, "pg_model");
                ps.setString(3, "DS_PG");
                ps.setString(4, "4");
                ps.setString(5, "SELECT 1 AS X");
                ps.setString(6, "pg_model");
                ps.executeUpdate();
            }
            st.execute("INSERT INTO jxd_singlemodel_params (SEQ_NO, model_code, PARAM_DESC, PARAM_TYPE, PARAM, CRITERIA_LEFT, CALC_METHOD, DEFAULT_VALUE, must_not_empty) VALUES "
                    + "('P1', '" + MODEL_CODE + "', '业务日期', 'Date', 'DATA_DATE', NULL, NULL, NULL, 1),"
                    + "('P2', '" + MODEL_CODE + "', '组合列表', 'String', 'PORT_IDS', NULL, NULL, NULL, 0)");
            st.execute("INSERT INTO jxd_datamodel_single (MODEL_CODE, CLASS_INFO_ID, MODEL_NAME, MODEL_DESC, MODEL_TYPE, READ_DB_TYPE, WRITE_DB_TYPE, IS_APPEND) "
                    + "VALUES ('pg_model', 'C_PG', 'PG model', 'pg stub', 'SQL', '4', '4', 0)");
            st.execute("INSERT INTO jxd_datamodel_dubbo (MODEL_CODE, CLASS_INFO_ID, MODEL_NAME, MODEL_DESC, IND_LEVEL) VALUES "
                    + "('cycle_A', 'CYC_A', 'Cycle A', NULL, NULL),"
                    + "('cycle_B', 'CYC_B', 'Cycle B', NULL, NULL),"
                    + "('comp_liq', 'C_COMP_LIQ', 'Composite Liq', 'one child composite', NULL)");
            st.execute("INSERT INTO jxd_dmdubbo_field (SEQ_NO, MODEL_CODE, SINGLE_MODEL_CODE, FIELD_KEY, FIELD_ALIAS, FIELD_LABEL, FIELD_TYPE, FIELD_DESC, field_hide) VALUES "
                    + "('D1', 'cycle_A', 'cycle_B', 'X', 'X', 'X', 'STRING', NULL, 0),"
                    + "('D2', 'cycle_B', 'cycle_A', 'X', 'X', 'X', 'STRING', NULL, 0),"
                    + "('D3', 'comp_liq', '" + MODEL_CODE + "', 'PORT_ID', 'PORT_ID', '组合代码', 'STRING', NULL, 0),"
                    + "('D4', 'comp_liq', '" + MODEL_CODE + "', 'RAT', 'RAT', '占比', 'DECIMAL', NULL, 0)");
        }
    }

    private ExecutionContext context(Map<String, Object> params, Map<String, Object> sqlParams) {
        ExecutionContext.Builder builder = ExecutionContext.builder()
                .executionId(UUID.randomUUID().toString())
                .traceId("trace-test")
                .tenantId("default")
                .bizDate(LocalDate.of(2022, 8, 31))
                .operatorId("tester")
                .params(params)
                .sqlParams(sqlParams)
                .maxRows(10_000L)
                .queryTimeoutMs(30_000L)
                .forced(false);
        return builder.build();
    }

    @Test
    void unitModelQueryRendersProjectionBindsParamsAndPaginates() {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("DATA_DATE", "2022-08-31");
        params.put("PORT_IDS", "p1,p2,p3");

        TabularResult firstPage = unitExecutor.execute(MODEL_CODE, context(params, Map.of("sql_LIMIT", "10")),
                List.of(), 0, 2);

        assertThat(firstPage.columns()).extracting(TabularResult.ColumnMeta::name)
                .containsExactly("PORT_ID", "RAT");
        assertThat(firstPage.columns()).extracting(TabularResult.ColumnMeta::label)
                .containsExactly("组合代码", "占比");
        assertThat(firstPage.rows()).hasSize(2);
        assertThat(firstPage.rows().get(0).get("PORT_ID")).isEqualTo("p1");
        assertThat((BigDecimal) firstPage.rows().get(0).get("RAT")).isEqualByComparingTo("0.500000");
        assertThat(firstPage.totalRows()).isEqualTo(3L);
        assertThat(firstPage.truncated()).isTrue();
        assertThat(firstPage.metrics()).containsEntry("dialect", "MYSQL");

        TabularResult allRows = unitExecutor.execute(MODEL_CODE, context(params, Map.of()), List.of(), 0, 10);
        assertThat(allRows.rows()).hasSize(3);
        assertThat(allRows.totalRows()).isEqualTo(3L);
        assertThat(allRows.truncated()).isFalse();
    }

    @Test
    void emptyPortIdsReturnsEmptyTableWithColumnsWithoutSqlError() {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("DATA_DATE", "2022-08-31");
        params.put("PORT_IDS", "");
        TabularResult result = unitExecutor.execute(MODEL_CODE, context(params, Map.of()), List.of(), 0, 10);
        assertThat(result.columns()).extracting(TabularResult.ColumnMeta::name).containsExactly("PORT_ID", "RAT");
        assertThat(result.rows()).isEmpty();
        assertThat(result.totalRows()).isZero();
    }

    @Test
    void missingRequiredParamFailsWith10001() {
        Map<String, Object> params = Map.of("PORT_IDS", "p1");
        assertThatThrownBy(() -> unitExecutor.execute(MODEL_CODE, context(params, Map.of()), List.of(), 0, 10))
                .isInstanceOf(PlatformException.class)
                .satisfies(ex -> assertThat(((PlatformException) ex).errorCode()).isEqualTo(ErrorCode.INVALID_PARAMETER));
    }

    @Test
    void sqlInjectionParameterFailsWith20002() {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("DATA_DATE", "2022-08-31");
        params.put("PORT_IDS", "p1; DROP TABLE tag_st_asset_ind_value --");
        assertThatThrownBy(() -> unitExecutor.execute(MODEL_CODE, context(params, Map.of()), List.of(), 0, 10))
                .isInstanceOf(PlatformException.class)
                .satisfies(ex -> assertThat(((PlatformException) ex).errorCode()).isEqualTo(ErrorCode.SQL_SAFETY_REJECTED));
    }

    @Test
    void postgresDialectFailsWithUnsupportedDialect20003() {
        assertThatThrownBy(() -> unitExecutor.execute("pg_model", context(Map.of(), Map.of()), List.of(), 0, 10))
                .isInstanceOf(PlatformException.class)
                .satisfies(ex -> assertThat(((PlatformException) ex).errorCode()).isEqualTo(ErrorCode.UNSUPPORTED_DIALECT));
        assertThatThrownBy(() -> registry.dialectFor(DataSourceType.POSTGRESQL))
                .isInstanceOf(PlatformException.class)
                .satisfies(ex -> assertThat(((PlatformException) ex).errorCode()).isEqualTo(ErrorCode.UNSUPPORTED_DIALECT));
    }

    @Test
    void compositeCycleIsDetectedWith20004() {
        assertThatThrownBy(() -> compositeExecutor.execute("cycle_A", context(Map.of(), Map.of()), List.of(), 0, 10))
                .isInstanceOf(PlatformException.class)
                .hasMessageContaining("循环引用")
                .satisfies(ex -> assertThat(((PlatformException) ex).errorCode()).isEqualTo(ErrorCode.MODEL_CYCLE_DETECTED));
        assertThatThrownBy(() -> compositeExecutor.validateNoCycles("cycle_A"))
                .isInstanceOf(PlatformException.class)
                .satisfies(ex -> assertThat(((PlatformException) ex).errorCode()).isEqualTo(ErrorCode.MODEL_CYCLE_DETECTED));
    }

    @Test
    void compositeWithSingleChildExecutesAndProjectsFields() {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("DATA_DATE", "2022-08-31");
        params.put("PORT_IDS", "p1,p2");
        TabularResult result = compositeExecutor.execute("comp_liq", context(params, Map.of()), List.of(), 0, 10);
        assertThat(result.columns()).extracting(TabularResult.ColumnMeta::name).containsExactly("PORT_ID", "RAT");
        assertThat(result.rows()).hasSize(2);
        assertThat(result.rows().get(0).get("PORT_ID")).isEqualTo("p1");
    }

    @Test
    void controllerReturnsUnifiedResponsesForSuccessAndErrors() throws Exception {
        mockMvc.perform(post("/api/v1/platform/models/" + MODEL_CODE + "/query")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Trace-Id", "trace-http-1")
                        .content("{\"params\":{\"DATA_DATE\":\"2022-08-31\",\"PORT_IDS\":\"p1,p2\"},\"pageSize\":10,\"offset\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("0"))
                .andExpect(jsonPath("$.traceId").value("trace-http-1"))
                .andExpect(jsonPath("$.data.rows.length()").value(2))
                .andExpect(jsonPath("$.data.columns[0].name").value("PORT_ID"));

        mockMvc.perform(post("/api/v1/platform/models/" + MODEL_CODE + "/query")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"params\":{\"DATA_DATE\":\"2022-08-31\",\"PORT_IDS\":\"p1; DROP TABLE x --\"}}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("20002"));

        mockMvc.perform(post("/api/v1/platform/models/not_exists/query")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"params\":{}}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("20001"));

        mockMvc.perform(post("/api/v1/platform/models/pg_model/query")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"params\":{}}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("20003"));

        mockMvc.perform(post("/api/v1/platform/models/cycle_A/query")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"params\":{}}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("20004"));
    }
}
