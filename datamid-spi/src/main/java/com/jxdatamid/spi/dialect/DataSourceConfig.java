package com.jxdatamid.spi.dialect;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Immutable data source configuration. Credential values are referenced, never raw passwords.
 */
public record DataSourceConfig(
        String dataSourceId,
        String name,
        DataSourceType type,
        String jdbcUrl,
        String username,
        String secretRef,
        int maxConnections,
        int minConnections,
        boolean readOnly,
        long connectTimeoutMs,
        Map<String, Object> properties) {

    public DataSourceConfig {
        if (dataSourceId == null || dataSourceId.isBlank()) {
            throw new IllegalArgumentException("dataSourceId must not be blank");
        }
        if (type == null) {
            throw new IllegalArgumentException("type must not be null");
        }
        if (jdbcUrl == null || jdbcUrl.isBlank()) {
            throw new IllegalArgumentException("jdbcUrl must not be blank");
        }
        if (maxConnections <= 0) {
            maxConnections = 8;
        }
        if (minConnections < 0) {
            minConnections = 0;
        }
        if (connectTimeoutMs <= 0) {
            connectTimeoutMs = 5_000L;
        }
        properties = properties == null || properties.isEmpty()
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(properties));
    }

    @Override
    public String toString() {
        return "DataSourceConfig[dataSourceId=" + dataSourceId
                + ", type=" + type
                + ", jdbcUrl=" + jdbcUrl
                + ", username=" + username
                + ", secretRef=" + (secretRef == null ? "null" : "***")
                + ", readOnly=" + readOnly + "]";
    }
}
