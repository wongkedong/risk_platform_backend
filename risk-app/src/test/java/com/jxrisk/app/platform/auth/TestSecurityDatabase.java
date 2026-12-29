package com.jxrisk.app.platform.auth;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.List;

/**
 * H2 (MySQL mode) schema for platform auth/RBAC integration tests.
 */
final class TestSecurityDatabase {

    private TestSecurityDatabase() {
    }

    static void initialize(String jdbcUrl) {
        try (Connection conn = DriverManager.getConnection(jdbcUrl, "sa", "");
             Statement st = conn.createStatement()) {
            for (String ddl : ddl()) {
                st.execute(ddl);
            }
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize test security database", ex);
        }
    }

    private static List<String> ddl() {
        return List.of(
                "CREATE TABLE sys_users ("
                        + "USERID VARCHAR(64) PRIMARY KEY, ORGID VARCHAR(64), USERNAME VARCHAR(256), "
                        + "PASSWORD VARCHAR(64), STATUS INT, ADMINFLAG VARCHAR(2), ERRORTIMES INT, "
                        + "LASTERRORTIME TIMESTAMP, EFFECTFLAG VARCHAR(2), LSTMNTDATE TIMESTAMP, "
                        + "pwchangedate TIMESTAMP, changePwdDate DATE)",
                "CREATE TABLE sys_captcha_code ("
                        + "id VARCHAR(64) PRIMARY KEY, captcha_value VARCHAR(32) NOT NULL, "
                        + "expiration_time TIMESTAMP NOT NULL)",
                "CREATE TABLE tm_user_lock ("
                        + "ID VARCHAR(64) PRIMARY KEY, USER_ID VARCHAR(64) NOT NULL, ERROR_COUNT INT, "
                        + "LOCK_TYPE VARCHAR(64), LOCK_REASON VARCHAR(255), LOCK_START_TIME TIMESTAMP, "
                        + "LOCK_DURATION INT, LOCK_END_TIME TIMESTAMP, UNLOCK_TIME TIMESTAMP, "
                        + "UNLOCK_REASON VARCHAR(100), IP_ADDRESS VARCHAR(64), USER_STATUS TINYINT, "
                        + "TM_CREATETIME TIMESTAMP NOT NULL, TM_UPDATETIME TIMESTAMP NOT NULL)",
                "CREATE TABLE sys_users_pwd_his ("
                        + "USERID VARCHAR(32) NOT NULL, PWD VARCHAR(128), TIMES VARCHAR(16) NOT NULL, "
                        + "PRIMARY KEY (USERID, TIMES))",
                "CREATE TABLE tm_sys_role ("
                        + "ROLEID VARCHAR(64) PRIMARY KEY, ROLENAME VARCHAR(256) NOT NULL, "
                        + "TMFLAG VARCHAR(2), EFFECTFLAG VARCHAR(2))",
                "CREATE TABLE tm_sys_userrole ("
                        + "USERID VARCHAR(64) NOT NULL, ROLEID VARCHAR(64) NOT NULL, "
                        + "EFFECTFLAG VARCHAR(2), PRIMARY KEY (USERID, ROLEID))",
                "CREATE TABLE tm_module ("
                        + "MODULEID VARCHAR(64) PRIMARY KEY, MODULENAME VARCHAR(256), FUMODULEID VARCHAR(64), "
                        + "GROUPID VARCHAR(64), SYSID VARCHAR(64) NOT NULL, MODULETYPE VARCHAR(64) DEFAULT 'module', "
                        + "ORDE INT, ICON VARCHAR(128), PERMITTAG VARCHAR(64), PERMITFLAG VARCHAR(2), "
                        + "SHOWFLAG VARCHAR(2), URLPATH VARCHAR(128), ROUTERURL VARCHAR(64), "
                        + "COMPONENTURL VARCHAR(64), TM_FLAG VARCHAR(2), EFFECTFLAG VARCHAR(2))",
                "CREATE TABLE tm_module_btn ("
                        + "MODULEID VARCHAR(64) NOT NULL, BTNKEY VARCHAR(64) NOT NULL, BTNNM VARCHAR(256), "
                        + "MODULETYPE VARCHAR(16), ORDE INT, PERMITTAG VARCHAR(64), PERMITFLAG VARCHAR(2), "
                        + "SHOWFLAG VARCHAR(2), TM_FLAG VARCHAR(2), EFFECTFLAG VARCHAR(2), "
                        + "PRIMARY KEY (MODULEID, BTNKEY))",
                "CREATE TABLE tm_role_module_permit ("
                        + "ROLEID VARCHAR(64) NOT NULL, MODULEID VARCHAR(64) NOT NULL, "
                        + "PRIMARY KEY (ROLEID, MODULEID))",
                "CREATE TABLE tm_role_btn_permit ("
                        + "ROLEID VARCHAR(64) NOT NULL, MODULEID VARCHAR(64) NOT NULL, BTNKEY VARCHAR(64) NOT NULL, "
                        + "PRIMARY KEY (ROLEID, MODULEID, BTNKEY))");
    }
}
