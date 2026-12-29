package com.jxrisk.ext.api;

/**
 * Guard extension point invoked before an entity deletion.
 */
public interface EntityDeleteGuardExt {

    String entityType();

    GuardDecision beforeDelete(DeleteContext context);

    record DeleteContext(String entityType, String entityId, String operatorId, String tenantId) {
    }

    record GuardDecision(boolean allowed, String reason) {
        public static GuardDecision allow() {
            return new GuardDecision(true, null);
        }

        public static GuardDecision deny(String reason) {
            return new GuardDecision(false, reason);
        }
    }
}
