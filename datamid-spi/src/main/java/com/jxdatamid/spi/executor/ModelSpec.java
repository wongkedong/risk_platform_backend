package com.jxdatamid.spi.executor;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Immutable specification of a model to execute.
 */
public record ModelSpec(
        String modelCode,
        ModelEngineType engineType,
        String dataSourceId,
        String statement,
        List<String> childModelCodes,
        Map<String, Object> options) {

    public ModelSpec {
        if (modelCode == null || modelCode.isBlank()) {
            throw new IllegalArgumentException("modelCode must not be blank");
        }
        if (engineType == null) {
            throw new IllegalArgumentException("engineType must not be null");
        }
        childModelCodes = childModelCodes == null ? List.of() : List.copyOf(childModelCodes);
        options = options == null || options.isEmpty()
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(options));
    }
}
