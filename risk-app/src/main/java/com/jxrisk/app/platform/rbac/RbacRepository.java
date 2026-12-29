package com.jxrisk.app.platform.rbac;

import com.jxrisk.app.platform.config.PlatformDataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Read-only repository for the unified RBAC tables merged from GD-ZHFX and TICM-ZT:
 * {@code tm_sys_role}, {@code tm_sys_userrole}, {@code tm_module}, {@code tm_module_btn},
 * {@code tm_role_module_permit} and {@code tm_role_btn_permit}.
 */
@Repository
public class RbacRepository {

    private static final String ACTIVE_MODULES_SQL =
            "SELECT MODULEID, MODULENAME, FUMODULEID, GROUPID, SYSID, MODULETYPE, ORDE, ICON, "
                    + "PERMITTAG, PERMITFLAG, SHOWFLAG, URLPATH, ROUTERURL, COMPONENTURL "
                    + "FROM tm_module WHERE SYSID IN ('GD-ZHFX', 'TICM-ZT') "
                    + "AND TM_FLAG = 'E' AND EFFECTFLAG = 'E' ORDER BY ORDE, MODULEID";

    private final JdbcTemplate jdbc;

    public RbacRepository(PlatformDataSource platformDataSource) {
        this.jdbc = platformDataSource.jdbcTemplate();
    }

    public List<RoleRow> findRolesByUserId(String userId) {
        return jdbc.query(
                "SELECT r.ROLEID, r.ROLENAME FROM tm_sys_role r "
                        + "JOIN tm_sys_userrole ur ON ur.ROLEID = r.ROLEID "
                        + "WHERE ur.USERID = ? AND (ur.EFFECTFLAG IS NULL OR ur.EFFECTFLAG = 'E') "
                        + "AND (r.EFFECTFLAG IS NULL OR r.EFFECTFLAG = 'E') "
                        + "AND (r.TMFLAG IS NULL OR r.TMFLAG = 'E') ORDER BY r.ROLEID",
                (rs, rowNum) -> new RoleRow(rs.getString("ROLEID"), rs.getString("ROLENAME")),
                userId);
    }

    public List<ModuleRow> findActiveModules() {
        return jdbc.query(ACTIVE_MODULES_SQL, (rs, rowNum) -> new ModuleRow(
                rs.getString("MODULEID"),
                rs.getString("MODULENAME"),
                rs.getString("FUMODULEID"),
                rs.getString("GROUPID"),
                rs.getString("SYSID"),
                rs.getString("MODULETYPE"),
                nullableInt(rs.getObject("ORDE")),
                rs.getString("ICON"),
                rs.getString("PERMITTAG"),
                rs.getString("PERMITFLAG"),
                rs.getString("SHOWFLAG"),
                rs.getString("URLPATH"),
                rs.getString("ROUTERURL"),
                rs.getString("COMPONENTURL")));
    }

    public Set<String> findPermittedModuleIds(Collection<String> roleIds) {
        if (roleIds == null || roleIds.isEmpty()) {
            return Set.of();
        }
        String placeholders = placeholders(roleIds.size());
        List<String> args = new ArrayList<>(roleIds);
        List<String> rows = jdbc.query(
                "SELECT DISTINCT MODULEID FROM tm_role_module_permit WHERE ROLEID IN (" + placeholders + ")",
                (rs, rowNum) -> rs.getString("MODULEID"), args.toArray());
        Set<String> result = new LinkedHashSet<>();
        for (String id : rows) {
            if (id != null && !id.isBlank()) {
                result.add(id);
            }
        }
        return result;
    }

    public List<String> findAdminButtonPermissionTags() {
        return jdbc.query(
                "SELECT DISTINCT b.PERMITTAG FROM tm_module_btn b "
                        + "JOIN tm_module m ON m.MODULEID = b.MODULEID "
                        + "WHERE m.SYSID IN ('GD-ZHFX', 'TICM-ZT') AND m.TM_FLAG = 'E' "
                        + "AND m.EFFECTFLAG = 'E' AND b.TM_FLAG = 'E' AND b.EFFECTFLAG = 'E' "
                        + "AND b.PERMITTAG IS NOT NULL AND b.PERMITTAG <> '' ORDER BY b.PERMITTAG",
                (rs, rowNum) -> rs.getString("PERMITTAG"));
    }

    public List<String> findRoleButtonPermissionTags(Collection<String> roleIds) {
        if (roleIds == null || roleIds.isEmpty()) {
            return List.of();
        }
        String placeholders = placeholders(roleIds.size());
        List<String> args = new ArrayList<>(roleIds);
        return jdbc.query(
                "SELECT DISTINCT b.PERMITTAG FROM tm_role_btn_permit p "
                        + "JOIN tm_module_btn b ON b.MODULEID = p.MODULEID AND b.BTNKEY = p.BTNKEY "
                        + "JOIN tm_module m ON m.MODULEID = b.MODULEID "
                        + "WHERE p.ROLEID IN (" + placeholders + ") "
                        + "AND m.SYSID IN ('GD-ZHFX', 'TICM-ZT') AND m.TM_FLAG = 'E' "
                        + "AND m.EFFECTFLAG = 'E' AND b.TM_FLAG = 'E' AND b.EFFECTFLAG = 'E' "
                        + "AND b.PERMITTAG IS NOT NULL AND b.PERMITTAG <> '' ORDER BY b.PERMITTAG",
                (rs, rowNum) -> rs.getString("PERMITTAG"), args.toArray());
    }

    private static String placeholders(int count) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < count; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append('?');
        }
        return sb.toString();
    }

    private static Integer nullableInt(Object value) {
        if (value == null) {
            return null;
        }
        return value instanceof Number number ? number.intValue() : Integer.valueOf(value.toString());
    }

    public record RoleRow(String roleId, String roleName) {
    }

    public record ModuleRow(String moduleId, String moduleName, String parentModuleId, String groupId,
                            String sysId, String moduleType, Integer order, String icon,
                            String permissionTag, String permitFlag, String showFlag,
                            String urlPath, String routerUrl, String componentUrl) {
    }
}
