package com.jxrisk.app.platform.config;

import com.zaxxer.hikari.HikariDataSource;
import jakarta.annotation.PreDestroy;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;

/**
 * Lightweight JDBC access point for platform tables (auth / RBAC). Reuses the
 * {@code jxdatamid.metadata.*} connection settings so platform data lives in the same
 * business database without registering a Spring {@link DataSource} bean that would
 * change Flyway/JDBC auto-configuration behaviour.
 */
@Component
public class PlatformDataSource {

    private final HikariDataSource dataSource;
    private final JdbcTemplate jdbcTemplate;

    public PlatformDataSource(Environment environment) {
        HikariDataSource ds = new HikariDataSource();
        ds.setJdbcUrl(environment.getProperty("jxdatamid.metadata.jdbc-url",
                "jdbc:mysql://127.0.0.1:3306/cebrisk?useUnicode=true&characterEncoding=UTF-8"
                        + "&useSSL=false&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true"));
        ds.setUsername(environment.getProperty("jxdatamid.metadata.username", ""));
        ds.setPassword(environment.getProperty("jxdatamid.metadata.password", ""));
        int maxPool = environment.getProperty("jxdatamid.metadata.max-pool-size", Integer.class, 4);
        ds.setMaximumPoolSize(Math.max(1, Math.min(maxPool, 4)));
        ds.setMinimumIdle(0);
        ds.setPoolName("jx-platform-pool");
        ds.setConnectionTimeout(environment.getProperty(
                "jxdatamid.metadata.connection-timeout-ms", Long.class, 5_000L));
        this.dataSource = ds;
        this.jdbcTemplate = new JdbcTemplate(ds);
    }

    public JdbcTemplate jdbcTemplate() {
        return jdbcTemplate;
    }

    public DataSource dataSource() {
        return dataSource;
    }

    @PreDestroy
    public void close() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
        }
    }
}
