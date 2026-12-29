package com.jxrisk.app.features.fivelevel;

import com.jxrisk.ext.api.FeatureModuleDescriptor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Registers the {@code fivelevel} vertical slice descriptor. Controlled by
 * {@code features.fivelevel.enabled} (defaults to enabled).
 */
@Configuration
@ConditionalOnProperty(name = "features.fivelevel.enabled", havingValue = "true", matchIfMissing = true)
public class FiveLevelModuleConfiguration {

    @Bean
    public FeatureModuleDescriptor fiveLevelModule() {
        return new FeatureModuleDescriptor(
                "fivelevel", "五级分类域", "1.0.0", List.of("platform", "masterdata"), true);
    }
}
