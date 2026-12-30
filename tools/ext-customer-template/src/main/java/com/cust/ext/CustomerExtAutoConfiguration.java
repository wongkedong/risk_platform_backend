package com.cust.ext;

import com.jxrisk.ext.api.AuthProviderExt;
import com.jxrisk.ext.api.ExternalRiskPushExt;
import com.jxrisk.ext.api.FeatureModuleDescriptor;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.Environment;

import java.util.List;

/**
 * Customer extension auto-configuration discovered through
 * {@code META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports}.
 * It contributes the customer module descriptor, the {@code zgrisk} push listener and the
 * inline SSO authentication provider without any change to the platform main codebase.
 */
@AutoConfiguration
public class CustomerExtAutoConfiguration {

    public static final String MODULE_ID = "customer-ext";

    @Bean
    public FeatureModuleDescriptor customerExtFeatureModuleDescriptor() {
        return new FeatureModuleDescriptor(
                MODULE_ID,
                "Customer Extension Template",
                "1.0.0",
                List.of("platform-core", "risk-ext-api"),
                true);
    }

    @Bean
    @ConditionalOnProperty(name = "ext.zgrisk.enabled", havingValue = "true", matchIfMissing = true)
    public ExternalRiskPushExt customerZgriskPushExt(Environment environment) {
        return new CustomerZgriskPushListener(environment);
    }

    @Bean
    @Primary
    @ConditionalOnProperty(name = "ext.sso.enabled", havingValue = "true", matchIfMissing = true)
    public AuthProviderExt customerSsoAuthProviderExt(Environment environment) {
        return new CustomerSsoAuthProvider(environment);
    }
}
