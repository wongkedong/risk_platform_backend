package com.jxrisk.app.acl.fin;

import java.util.List;

/**
 * Normalized stress test submission request (stress_test_base / stress_test).
 */
public record FinStressRequest(
        String taskType,
        String baseDate,
        List<String> portIds,
        String sceneId,
        String testName,
        String penetrateType,
        String testId,
        String remark,
        String sceneType,
        String sceneProfitType,
        String userId,
        String dept,
        String tenantId) {

    public FinStressRequest {
        portIds = portIds == null ? List.of() : List.copyOf(portIds);
    }
}
