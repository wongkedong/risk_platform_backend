package com.jxdatamid.spi.executor;

/**
 * Engine type of a model executable by {@code ModelExecutorSpi}.
 */
public enum ModelEngineType {
    SQL_UNIT,
    SQL_COMPOSITE,
    ONLINE_REMOTE,
    ASYNC_RECALC,
    EXTERNAL_BATCH
}
