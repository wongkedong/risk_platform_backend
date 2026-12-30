package com.jxrisk.app.features.stresstest.engine;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Pluggable stress-test execution engine SPI (aligned with the Phase 1 {@code ModelExecutorSpi}
 * conventions: explicit engine type, stateless execute call and immutable request/result DTOs).
 */
public interface StressExecutionEngine {

    String engineType();

    default boolean supports(String type) {
        return type != null && engineType().equalsIgnoreCase(type.trim());
    }

    StressExecutionResult execute(StressExecutionRequest request);

    @FunctionalInterface
    interface ProgressListener {
        void onProgress(String phase, int progressPercent, String message);
    }

    record StressExecutionRequest(
            String taskId,
            String testId,
            String operator,
            LocalDate bizDate,
            List<String> portIds,
            Map<String, Object> scenario,
            Map<String, Object> template,
            Map<String, Object> parameters,
            Instant deadline,
            ProgressListener progressListener) {

        public StressExecutionRequest {
            portIds = portIds == null ? List.of() : List.copyOf(portIds);
            scenario = scenario == null ? Map.of() : Map.copyOf(scenario);
            template = template == null ? Map.of() : Map.copyOf(template);
            parameters = parameters == null ? Map.of() : Map.copyOf(parameters);
        }
    }

    record StressExecutionResult(
            boolean cancelled,
            String externalTaskId,
            Map<String, Object> summary) {

        public StressExecutionResult {
            summary = summary == null ? Map.of() : Map.copyOf(summary);
        }

        public static StressExecutionResult success(Map<String, Object> summary) {
            return new StressExecutionResult(false, null, summary);
        }

        public static StressExecutionResult successWithExternal(String externalTaskId,
                                                                 Map<String, Object> summary) {
            return new StressExecutionResult(false, externalTaskId, summary);
        }

        public static StressExecutionResult cancelledResult() {
            return new StressExecutionResult(true, null, Map.of());
        }
    }
}
