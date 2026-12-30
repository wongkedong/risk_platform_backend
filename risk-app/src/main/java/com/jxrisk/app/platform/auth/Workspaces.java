package com.jxrisk.app.platform.auth;

import java.util.List;
import java.util.Locale;

/**
 * Phase 4C workspace domain constants and boundary helpers shared by profile assembly
 * and the workspace isolation filter.
 */
public final class Workspaces {

    public static final String BUSINESS = "BUSINESS";
    public static final String ADMIN = "ADMIN";
    public static final String COMMON = "COMMON";

    private static final List<String> MANAGEMENT_PREFIXES = List.of(
            "/api/v1/datamid",
            "/api/v1/platform/dq",
            "/api/v1/platform/config-packs",
            "/api/v1/acl",
            "/api/v1/admin",
            "/api/v1/rbac",
            "/api/v1/platform/rbac",
            "/api/v1/platform/users",
            "/api/v1/platform/roles",
            "/api/v1/platform/menus");

    private static final List<String> BUSINESS_PREFIXES = List.of(
            "/api/v1/md",
            "/api/v1/monitoring",
            "/api/v1/fivelevel",
            "/api/v1/threelist",
            "/api/v1/performance",
            "/api/v1/stresstest",
            "/api/v1/integration");

    private static final String ACL_TASK_SELF_PREFIX = "/api/v1/acl/tasks";

    private Workspaces() {
    }

    public static String domainOf(String permitFlag) {
        if (permitFlag == null || permitFlag.isBlank()) {
            return COMMON;
        }
        String normalized = permitFlag.trim().toUpperCase(Locale.ROOT);
        if ("A".equals(normalized)) {
            return ADMIN;
        }
        if ("B".equals(normalized)) {
            return BUSINESS;
        }
        return COMMON;
    }

    public static boolean isManagementPath(String path) {
        if (path == null || path.isBlank()) {
            return false;
        }
        if (matchesPrefix(path, ACL_TASK_SELF_PREFIX)) {
            return false;
        }
        for (String prefix : MANAGEMENT_PREFIXES) {
            if (matchesPrefix(path, prefix)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isBusinessPath(String path) {
        if (path == null || path.isBlank()) {
            return false;
        }
        for (String prefix : BUSINESS_PREFIXES) {
            if (matchesPrefix(path, prefix)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isAdminAccount(CurrentUserContext.CurrentUser user) {
        if (user == null) {
            return false;
        }
        return user.isAdmin() || "Y".equalsIgnoreCase(user.adminFlag());
    }

    private static boolean matchesPrefix(String path, String prefix) {
        return path.equals(prefix) || path.startsWith(prefix + "/");
    }
}
