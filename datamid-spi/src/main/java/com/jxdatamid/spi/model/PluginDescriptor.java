package com.jxdatamid.spi.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Immutable plugin metadata descriptor.
 */
public record PluginDescriptor(
        String pluginId,
        String pluginName,
        String pluginVersion,
        String spiVersion,
        PluginKind pluginKind,
        String provider,
        String entryPoint,
        SourceType sourceType,
        String artifactLocation,
        String checksum,
        int priority,
        List<String> requires,
        Map<String, Object> capabilities,
        boolean enabled) {

    public enum PluginKind {
        DIALECT,
        MODEL_EXECUTOR,
        SOURCE_READER,
        PROCESSOR,
        SINK_WRITER,
        ETL_WHOLE_TASK,
        CACHE,
        QUEUE,
        LOCK,
        OTHER
    }

    public enum SourceType {
        BUILTIN,
        EXTERNAL_JAR
    }

    public PluginDescriptor {
        if (pluginId == null || pluginId.isBlank()) {
            throw new IllegalArgumentException("pluginId must not be blank");
        }
        if (pluginName == null || pluginName.isBlank()) {
            throw new IllegalArgumentException("pluginName must not be blank");
        }
        if (pluginVersion == null || pluginVersion.isBlank()) {
            throw new IllegalArgumentException("pluginVersion must not be blank");
        }
        if (spiVersion == null || spiVersion.isBlank()) {
            throw new IllegalArgumentException("spiVersion must not be blank");
        }
        if (pluginKind == null) {
            throw new IllegalArgumentException("pluginKind must not be null");
        }
        if (entryPoint == null || entryPoint.isBlank()) {
            throw new IllegalArgumentException("entryPoint must not be blank");
        }
        requires = requires == null ? List.of() : List.copyOf(requires);
        capabilities = capabilities == null
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(capabilities));
        sourceType = sourceType == null ? SourceType.BUILTIN : sourceType;
        provider = provider == null || provider.isBlank() ? "builtin" : provider;
    }
}
