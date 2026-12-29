package com.jxdatamid.spi.model;

/**
 * Outcome of processing a single record in the ETL pipeline.
 */
public record ProcessOutcome(Action action, DataRecord record, String message) {

    public enum Action {
        PASS,
        FILTERED,
        REJECTED
    }

    public ProcessOutcome {
        if (action == null) {
            throw new IllegalArgumentException("action must not be null");
        }
    }

    public static ProcessOutcome pass(DataRecord record) {
        return new ProcessOutcome(Action.PASS, record, null);
    }

    public static ProcessOutcome filtered(DataRecord record, String reason) {
        return new ProcessOutcome(Action.FILTERED, record, reason);
    }

    public static ProcessOutcome rejected(DataRecord record, String reason) {
        return new ProcessOutcome(Action.REJECTED, record, reason);
    }
}
