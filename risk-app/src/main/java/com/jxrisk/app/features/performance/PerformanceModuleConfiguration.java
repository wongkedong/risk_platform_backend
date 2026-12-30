package com.jxrisk.app.features.performance;

import com.jxrisk.ext.api.FeatureModuleDescriptor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Registers the {@code performance} vertical slice descriptor. Controlled by
 * {@code features.performance.enabled} (defaults to enabled); when disabled, none of the
 * performance beans, routes or guards are registered.
 */
@Configuration
@ConditionalOnProperty(name = "features.performance.enabled", havingValue = "true", matchIfMissing = true)
public class PerformanceModuleConfiguration {

    @Bean
    public FeatureModuleDescriptor performanceModule() {
        return new FeatureModuleDescriptor(
                "performance", "绩效归因与组合分析域", "1.0.0",
                List.of("platform", "masterdata"), true);
    }
}
