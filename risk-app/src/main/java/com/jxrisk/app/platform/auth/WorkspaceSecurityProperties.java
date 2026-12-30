package com.jxrisk.app.platform.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Phase 4C workspace isolation switches bound from {@code security.*}.
 */
@Component
@ConfigurationProperties(prefix = "security")
public class WorkspaceSecurityProperties {

    private boolean strictBizAdminSeparation = false;

    public boolean isStrictBizAdminSeparation() {
        return strictBizAdminSeparation;
    }

    public void setStrictBizAdminSeparation(boolean strictBizAdminSeparation) {
        this.strictBizAdminSeparation = strictBizAdminSeparation;
    }
}
