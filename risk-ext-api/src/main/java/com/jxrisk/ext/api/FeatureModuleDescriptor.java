package com.jxrisk.ext.api;

import java.util.List;

/**
 * Descriptor of a feature module exposed by the platform or by an external extension package.
 */
public record FeatureModuleDescriptor(
        String moduleId,
        String name,
        String version,
        List<String> requiredModules,
        boolean enabled) {

    public FeatureModuleDescriptor {
        if (moduleId == null || moduleId.isBlank()) {
            throw new IllegalArgumentException("moduleId must not be blank");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        if (version == null || version.isBlank()) {
            throw new IllegalArgumentException("version must not be blank");
        }
        requiredModules = requiredModules == null ? List.of() : List.copyOf(requiredModules);
    }
}
