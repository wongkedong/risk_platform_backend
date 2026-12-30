package com.jxrisk.app.platform.resilience;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wires the workload bulkheads from {@code platform.resilience.*}.
 */
@Configuration
@EnableConfigurationProperties(WorkloadBulkheadProperties.class)
public class WorkloadBulkheadConfiguration {

    @Bean
    public BulkheadExecutor bulkheadExecutor(WorkloadBulkheadProperties properties) {
        return new BulkheadExecutor(properties);
    }
}
