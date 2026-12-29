package com.jxrisk.app.platform.config;

import com.jxdatamid.plugin.dialect.clickhouse.ClickHouseCollapseWriter;
import com.jxdatamid.spi.dialect.DataSourceConfig;
import com.jxdatamid.spi.dialect.DataSourceDialectSpi;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

/**
 * Explicit ClickHouse data-source assembly for the main application.
 *
 * <p>The MySQL platform data source remains {@code @Primary}; ClickHouse beans are
 * exposed under the dedicated names {@code clickHouseDataSource},
 * {@code clickHouseJdbcTemplate} and {@code clickHouseCollapseWriter} so no caller can
 * accidentally route a ClickHouse SQL statement to the MySQL pool (or vice versa).
 * The ClickHouse pool is created lazily and does not fail application startup when
 * ClickHouse is temporarily unreachable.</p>
 */
@Configuration("clickHouseDataSourceConfig")
@EnableConfigurationProperties(ClickHouseProperties.class)
@ConditionalOnProperty(prefix = "platform.clickhouse", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ClickHouseDataSource {

    public static final String DATA_SOURCE_BEAN = "clickHouseDataSource";
    public static final String JDBC_TEMPLATE_BEAN = "clickHouseJdbcTemplate";
    public static final String COLLAPSE_WRITER_BEAN = "clickHouseCollapseWriter";

    private static final String CLICKHOUSE_DRIVER = "com.clickhouse.jdbc.ClickHouseDriver";

    @Bean(name = DATA_SOURCE_BEAN, destroyMethod = "close")
    @Qualifier(DATA_SOURCE_BEAN)
    public HikariDataSource clickHouseDataSource(ClickHouseProperties properties) {
        ClickHouseProperties safe = properties == null ? new ClickHouseProperties() : properties;
        HikariDataSource dataSource = new HikariDataSource();
        dataSource.setJdbcUrl(safe.effectiveJdbcUrl());
        dataSource.setUsername(safe.getUsername() == null ? "" : safe.getUsername());
        dataSource.setPassword(safe.getPassword() == null ? "" : safe.getPassword());
        dataSource.setDriverClassName(CLICKHOUSE_DRIVER);
        dataSource.setMaximumPoolSize(Math.max(1, safe.getMaxPoolSize()));
        dataSource.setMinimumIdle(0);
        dataSource.setConnectionTimeout(safe.getConnectionTimeoutMs() > 0 ? safe.getConnectionTimeoutMs() : 5_000L);
        dataSource.setInitializationFailTimeout(-1L);
        dataSource.setPoolName("jx-clickhouse-pool");
        return dataSource;
    }

    @Bean(name = JDBC_TEMPLATE_BEAN)
    @Qualifier(JDBC_TEMPLATE_BEAN)
    public JdbcTemplate clickHouseJdbcTemplate(
            @Qualifier(DATA_SOURCE_BEAN) DataSource clickHouseDataSource) {
        return new JdbcTemplate(clickHouseDataSource);
    }

    @Bean(name = COLLAPSE_WRITER_BEAN)
    @Qualifier(COLLAPSE_WRITER_BEAN)
    public ClickHouseCollapseWriter clickHouseCollapseWriter(
            @Qualifier(DATA_SOURCE_BEAN) DataSource clickHouseDataSource,
            ClickHouseProperties properties) {
        ClickHouseProperties safe = properties == null ? new ClickHouseProperties() : properties;
        DataSourceConfig dataSourceConfig = safe.toDataSourceConfig();
        return new ClickHouseCollapseWriter(null, dataSourceConfig) {
            @Override
            public DataSourceDialectSpi.BatchWriteResult write(DataSourceDialectSpi.BatchWritePlan plan) {
                if (plan == null) {
                    throw new IllegalArgumentException("writePlan must not be null");
                }
                try (Connection connection = clickHouseDataSource.getConnection()) {
                    return new ClickHouseCollapseWriter(connection, dataSourceConfig).write(plan);
                } catch (SQLException ex) {
                    return DataSourceDialectSpi.BatchWriteResult.failure(
                            "ClickHouse connection failed: " + ex.getMessage());
                }
            }
        };
    }
}
