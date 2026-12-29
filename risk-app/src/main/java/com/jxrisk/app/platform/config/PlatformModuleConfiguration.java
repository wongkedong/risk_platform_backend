package com.jxrisk.app.platform.config;

import com.jxrisk.ext.api.FeatureModuleDescriptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;
import java.util.List;

/**
 * Registers built-in feature module descriptors exposed by the capabilities endpoint.
 */
@Configuration
public class PlatformModuleConfiguration {

    @Bean
    public FeatureModuleDescriptor platformCoreModule() {
        return new FeatureModuleDescriptor(
                "platform-core", "Platform Core", "1.0.0",
                List.of(), true);
    }

    @Bean
    public FeatureModuleDescriptor datamidSpiModule() {
        return new FeatureModuleDescriptor(
                "datamid-spi", "DataMid SPI", "1.0.0",
                List.of("platform-core"), true);
    }

    @Bean
    public FeatureModuleDescriptor riskExtApiModule() {
        return new FeatureModuleDescriptor(
                "risk-ext-api", "Risk Extension API", "1.0.0",
                List.of("platform-core"), true);
    }

    /**
     * Exposes the existing MySQL platform pool as the single {@code @Primary} DataSource bean,
     * keeping unqualified {@code DataSource} injection deterministic now that the explicit
     * ClickHouse data source is registered as a second pool.
     */
    @Bean(name = "platformMysqlDataSource")
    @Primary
    public DataSource platformMysqlDataSource(PlatformDataSource platformDataSource) {
        return platformDataSource.dataSource();
    }

    /**
     * Transaction manager bound to the platform business database so {@code @Transactional}
     * services (e.g. dual-table platform date advance) commit/rollback atomically.
     */
    @Bean
    public PlatformTransactionManager platformTransactionManager(PlatformDataSource platformDataSource) {
        return new DataSourceTransactionManager(platformDataSource.dataSource());
    }
}
