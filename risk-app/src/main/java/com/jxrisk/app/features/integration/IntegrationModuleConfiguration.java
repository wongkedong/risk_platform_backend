package com.jxrisk.app.features.integration;

import com.jxrisk.ext.api.FeatureModuleDescriptor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Registers the {@code integration} vertical slice descriptor. Controlled by
 * {@code features.integration.enabled} (defaults to enabled); when disabled, none of the
 * integration beans or routes are registered.
 */
@Configuration
@ConditionalOnProperty(name = "features.integration.enabled", havingValue = "true", matchIfMissing = true)
public class IntegrationModuleConfiguration {

    @Bean
    public FeatureModuleDescriptor integrationModule() {
        return new FeatureModuleDescriptor(
                "integration", "集成与导入导出域", "1.0.0", List.of("platform", "masterdata"), true);
    }
}
