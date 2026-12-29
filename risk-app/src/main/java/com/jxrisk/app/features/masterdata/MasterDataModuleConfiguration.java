package com.jxrisk.app.features.masterdata;

import com.jxrisk.ext.api.FeatureModuleDescriptor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Registers the {@code masterdata} vertical slice descriptor. Enabled by
 * {@code features.masterdata.enabled} (defaults to enabled).
 */
@Configuration
@ConditionalOnProperty(name = "features.masterdata.enabled", havingValue = "true", matchIfMissing = true)
public class MasterDataModuleConfiguration {

    @Bean
    public FeatureModuleDescriptor masterDataModule() {
        return new FeatureModuleDescriptor(
                "masterdata", "主数据域", "1.0.0", List.of("platform"), true);
    }
}
