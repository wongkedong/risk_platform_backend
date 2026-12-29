package com.jxrisk.app.acl;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.List;

/**
 * Builds the H2 (MySQL mode) test schema: Task 3 jx_acl_* tables plus the legacy
 * compatibility tables used by ACL inbound/outbound adapters.
 */
final class AclTestDatabase {

    private AclTestDatabase() {
    }

    static void initialize(String jdbcUrl) {
        try (Connection conn = DriverManager.getConnection(jdbcUrl, "sa", "");
             Statement st = conn.createStatement()) {
            for (String sql : migrationStatements()) {
                st.execute(sql);
            }
            for (String ddl : legacyDdl()) {
                st.execute(ddl);
            }
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize ACL test database", ex);
        }
    }

    private static List<String> migrationStatements() throws Exception {
        String script;
        try (var in = AclTestDatabase.class.getResourceAsStream("/db/migration/V1_0_0__init_jx_acl_tables.sql")) {
            if (in == null) {
                throw new IllegalStateException("migration script missing");
            }
            script = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        StringBuilder cleaned = new StringBuilder();
        for (String line : script.split("\\R")) {
            if (!line.trim().startsWith("--")) {
                cleaned.append(line).append('\n');
            }
        }
        return List.of(cleaned.toString().split(";")).stream()
                .map(String::trim)
                .filter(sql -> !sql.isEmpty())
                .toList();
    }

    private static List<String> legacyDdl() {
        return List.of(
                "CREATE TABLE cjc_view ("
                        + "SEQ_NO VARCHAR(32) PRIMARY KEY, LABEL_TYPE VARCHAR(50), "
                        + "VIEW_NAME VARCHAR(200) NOT NULL, VIEW_PARAMS CLOB, "
                        + "CREATE_USER VARCHAR(20), CREATE_DEPT VARCHAR(32), CREATE_TIME TIMESTAMP, "
                        + "UPDATE_USER VARCHAR(20), UPDATE_TIME TIMESTAMP, API_DESC VARCHAR(200), "
                        + "API_ADDRESS CLOB, CLASS_ID VARCHAR(50))",
                "CREATE TABLE tm_sys_parameter ("
                        + "PARACODE VARCHAR(64) PRIMARY KEY, DATATYPE VARCHAR(10), PARANAME VARCHAR(256), "
                        + "PARAVALUE VARCHAR(4000), SYSID VARCHAR(64), PARACLSNO VARCHAR(64), "
                        + "REMARK VARCHAR(1200), EFFECTFLAG VARCHAR(2))",
                "CREATE TABLE jxd_interfacelog ("
                        + "seq_no BIGINT AUTO_INCREMENT PRIMARY KEY, curstatus INT, endtime TIMESTAMP NOT NULL, "
                        + "errormsg CLOB, exeuser VARCHAR(200), sourceid VARCHAR(200), starttime TIMESTAMP, "
                        + "read_num BIGINT, classify VARCHAR(10), req_msg CLOB)",
                "CREATE TABLE export_task ("
                        + "TASK_ID VARCHAR(64) PRIMARY KEY, FUNCTION_NAME VARCHAR(128), "
                        + "FUNCTION_CODE VARCHAR(64), USER_ID VARCHAR(64), USER_NAME VARCHAR(128), "
                        + "FILE_TYPE VARCHAR(16), BUSINESS_PARAMS CLOB, VIEW_PARAMS VARCHAR(2000), "
                        + "PARAM_MD5 CHAR(32), STATUS VARCHAR(20), RETRY_COUNT INT DEFAULT 0, "
                        + "WORKER_NODE VARCHAR(256), REUSLT_FILE VARCHAR(1024), FILE_NAME VARCHAR(512), "
                        + "FILE_BYTE_SIZE BIGINT, FILE_SIZE VARCHAR(64), TOTAL_ROWS BIGINT, "
                        + "EXPORT_DURATION_MS BIGINT, DOWNLOAD_TIME TIMESTAMP, ERROR_CODE VARCHAR(64), "
                        + "ERROR_MESSAGE VARCHAR(2000), CREATED_TIME TIMESTAMP, UPDATE_TIME TIMESTAMP, "
                        + "LOCK_VERSION INT DEFAULT 0, DEL_FLAG TINYINT DEFAULT 0, DELETE_TIME TIMESTAMP)",
                "CREATE TABLE jxd_datamodel_single ("
                        + "MODEL_CODE VARCHAR(64) PRIMARY KEY, CLASS_INFO_ID VARCHAR(64), "
                        + "MODEL_NAME VARCHAR(200), MODEL_DESC VARCHAR(500), MODEL_TYPE VARCHAR(32), "
                        + "READ_DB_TYPE VARCHAR(32), WRITE_DB_TYPE VARCHAR(32), IS_APPEND INT DEFAULT 0)",
                "CREATE TABLE jxd_datamodel_readinfo ("
                        + "READINFO_ID VARCHAR(64) PRIMARY KEY, MODEL_CODE VARCHAR(64), "
                        + "DATASOURCE_ID VARCHAR(64), DBTYPE VARCHAR(32), `SQL` CLOB)",
                "CREATE TABLE jxd_datamodel_field ("
                        + "FIELD_KEY VARCHAR(128), FIELD_ALIAS VARCHAR(128), FIELD_LABEL VARCHAR(128), "
                        + "FIELD_TYPE VARCHAR(32), FIELD_DESC VARCHAR(256), FIELD_HIDE BOOLEAN, "
                        + "BACK_FUNC VARCHAR(64), model_code VARCHAR(64))",
                "CREATE TABLE jxd_singlemodel_params ("
                        + "PARAM VARCHAR(128), PARAM_DESC VARCHAR(256), PARAM_TYPE VARCHAR(32), "
                        + "CRITERIA_LEFT VARCHAR(64), CALC_METHOD VARCHAR(64), DEFAULT_VALUE VARCHAR(128), "
                        + "must_not_empty BOOLEAN, model_code VARCHAR(64))",
                "CREATE TABLE jxd_datamodel_datasource ("
                        + "SEQ_NO VARCHAR(64) PRIMARY KEY, DATA_SOURCE_NAME VARCHAR(128), DB_TYPE VARCHAR(32), "
                        + "DB_URL VARCHAR(1024), DATA_BASE VARCHAR(128), DB_USER VARCHAR(64), "
                        + "DB_PASS_CODE VARCHAR(256), MAXCONNE INT, MAXSHARE INT, MINCACHE INT)"
        );
    }
}
