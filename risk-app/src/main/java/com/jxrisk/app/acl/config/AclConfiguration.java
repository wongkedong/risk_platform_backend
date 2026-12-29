package com.jxrisk.app.acl.config;

import com.jxrisk.app.datamid.queue.DbLocalTaskQueue;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

import javax.sql.DataSource;

/**
 * ACL infrastructure beans: dedicated JDBC pool (ACL governance tables + legacy
 * compatibility tables) and the lightweight DB task queue implementation.
 */
@Configuration
public class AclConfiguration {

    @Bean(name = "aclDataSource", destroyMethod = "close")
    public HikariDataSource aclDataSource(Environment environment, AclProperties properties) {
        String jdbcUrl = firstNonBlank(
                properties.getPersistence().getJdbcUrl(),
                environment.getProperty("acl.persistence.jdbc-url"),
                environment.getProperty("jxdatamid.metadata.jdbc-url"));
        String username = firstNonBlank(
                properties.getPersistence().getUsername(),
                environment.getProperty("acl.persistence.username"),
                environment.getProperty("jxdatamid.metadata.username"));
        String password = firstNonBlank(
                properties.getPersistence().getPassword(),
                environment.getProperty("acl.persistence.password"),
                environment.getProperty("jxdatamid.metadata.password"));

        HikariDataSource ds = new HikariDataSource();
        ds.setJdbcUrl(jdbcUrl == null ? "" : jdbcUrl);
        ds.setUsername(username == null ? "" : username);
        ds.setPassword(password == null ? "" : password);
        int maxPool = environment.getProperty("acl.persistence.max-pool-size", Integer.class, 6);
        ds.setMaximumPoolSize(Math.max(1, maxPool));
        ds.setMinimumIdle(0);
        ds.setConnectionTimeout(environment.getProperty("acl.persistence.connection-timeout-ms", Long.class, 5_000L));
        ds.setPoolName("jx-acl-pool");
        return ds;
    }

    @Bean
    public DbLocalTaskQueue aclTaskQueue(@Qualifier("aclDataSource") DataSource aclDataSource) {
        return new DbLocalTaskQueue(aclDataSource);
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }
}
