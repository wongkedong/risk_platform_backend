package com.jxdatamid.spi.model;

/**
 * Unified task lifecycle states (8 states).
 */
public enum TaskState {

    PENDING_SUBMIT(false),
    QUEUED(false),
    RUNNING(false),
    CANCELLING(false),
    SUCCEEDED(true),
    FAILED(true),
    CANCELLED(true),
    TIMEOUT(true);

    private final boolean terminal;

    TaskState(boolean terminal) {
        this.terminal = terminal;
    }

    public boolean isTerminal() {
        return terminal;
    }
}
