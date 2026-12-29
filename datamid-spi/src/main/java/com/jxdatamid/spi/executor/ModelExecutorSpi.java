package com.jxdatamid.spi.executor;

import com.jxdatamid.spi.model.ExecutionContext;
import com.jxdatamid.spi.model.TabularResult;

/**
 * Unified model execution SPI.
 */
public interface ModelExecutorSpi {

    ModelEngineType supportedEngineType();

    TabularResult execute(ModelSpec modelSpec, ExecutionContext context);

    default boolean supports(ModelSpec modelSpec) {
        return modelSpec != null && supportedEngineType() == modelSpec.engineType();
    }
}
