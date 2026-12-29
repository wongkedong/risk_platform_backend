package com.jxrisk.app.features.monitoring;

import com.jxrisk.ext.api.FeatureModuleDescriptor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Registers the {@code monitoring} vertical slice descriptor. Controlled by
 * {@code features.monitoring.enabled} (defaults to enabled); when disabled, none of the
 * monitoring configuration beans or routes are registered.
 */
@Configuration
@ConditionalOnProperty(name = "features.monitoring.enabled", havingValue = "true", matchIfMissing = true)
public class MonitoringModuleConfiguration {

    @Bean
    public FeatureModuleDescriptor monitoringModule() {
        return new FeatureModuleDescriptor(
                "monitoring", "风险监控域", "1.0.0", List.of("platform", "masterdata"), true);
    }
}
