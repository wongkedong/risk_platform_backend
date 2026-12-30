package com.jxrisk.app.features.stresstest;

import com.jxrisk.ext.api.FeatureModuleDescriptor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Registers the {@code strestest} vertical slice descriptor. Controlled by
 * {@code features.stresstest.enabled} (defaults to enabled); when disabled, none of the
 * stress-test beans, routes or guards are registered.
 */
@Configuration
@ConditionalOnProperty(name = "features.stresstest.enabled", havingValue = "true", matchIfMissing = true)
public class StressTestModuleConfiguration {

    @Bean
    public FeatureModuleDescriptor stressTestModule() {
        return new FeatureModuleDescriptor(
                "stresstest", "压力测试域", "1.0.0",
                List.of("platform", "masterdata"), true);
    }
}
