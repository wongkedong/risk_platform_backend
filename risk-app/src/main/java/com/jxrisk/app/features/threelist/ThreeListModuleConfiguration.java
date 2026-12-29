package com.jxrisk.app.features.threelist;

import com.jxrisk.ext.api.FeatureModuleDescriptor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Registers the {@code threelist} vertical slice descriptor. Controlled by
 * {@code features.threelist.enabled} (defaults to enabled); when disabled, none of the
 * three-list beans, routes, guards or widgets are registered.
 */
@Configuration
@ConditionalOnProperty(name = "features.threelist.enabled", havingValue = "true", matchIfMissing = true)
public class ThreeListModuleConfiguration {

    @Bean
    public FeatureModuleDescriptor threeListModule() {
        return new FeatureModuleDescriptor(
                "threelist", "三单管理域", "1.0.0", List.of("platform", "masterdata"), true);
    }
}
