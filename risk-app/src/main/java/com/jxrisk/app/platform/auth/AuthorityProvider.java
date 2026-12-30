package com.jxrisk.app.platform.auth;

import java.util.Set;

/**
 * Extension seam used by authentication to obtain the effective permission codes of a user.
 * Implemented by the RBAC module without creating a dependency cycle back into auth.
 */
public interface AuthorityProvider {

    Set<String> permissionsOf(String userId, String orgId, String adminFlag);

    /**
     * Effective workspace domains granted to the user, derived from authorized
     * {@code tm_module.PERMITFLAG} rows. Values are {@code BUSINESS} and/or {@code ADMIN}.
     */
    Set<String> workspacesOf(String userId, String orgId, String adminFlag);
}
