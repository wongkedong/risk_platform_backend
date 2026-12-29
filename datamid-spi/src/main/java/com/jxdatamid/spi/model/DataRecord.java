package com.jxdatamid.spi.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Immutable single data record used by chunked ETL streaming.
 */
public record DataRecord(long index, Map<String, Object> values) {

    public DataRecord {
        values = values == null || values.isEmpty()
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(values));
    }

    public Object get(String column) {
        return values.get(column);
    }
}
