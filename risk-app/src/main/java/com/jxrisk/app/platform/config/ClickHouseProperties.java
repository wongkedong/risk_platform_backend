package com.jxrisk.app.platform.config;

import com.jxdatamid.spi.dialect.DataSourceConfig;
import com.jxdatamid.spi.dialect.DataSourceType;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Configuration properties for the platform ClickHouse data source ({@code platform.clickhouse.*}).
 */
@ConfigurationProperties(prefix = "platform.clickhouse")
public class ClickHouseProperties {

    public static final String DEFAULT_JDBC_URL = "jdbc:ch://127.0.0.1:8123/chdb";

    private boolean enabled = true;
    private String jdbcUrl;
    private String url;
    private String username = "default";
    private String password = "";
    private int maxPoolSize = 4;
    private long connectionTimeoutMs = 5_000L;
    private boolean clusterEnabled = false;
    private String clusterName = "";

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getJdbcUrl() {
        return jdbcUrl;
    }

    public void setJdbcUrl(String jdbcUrl) {
        this.jdbcUrl = jdbcUrl;
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public int getMaxPoolSize() {
        return maxPoolSize;
    }

    public void setMaxPoolSize(int maxPoolSize) {
        this.maxPoolSize = maxPoolSize;
    }

    public long getConnectionTimeoutMs() {
        return connectionTimeoutMs;
    }

    public void setConnectionTimeoutMs(long connectionTimeoutMs) {
        this.connectionTimeoutMs = connectionTimeoutMs;
    }

    public boolean isClusterEnabled() {
        return clusterEnabled;
    }

    public void setClusterEnabled(boolean clusterEnabled) {
        this.clusterEnabled = clusterEnabled;
    }

    public String getClusterName() {
        return clusterName;
    }

    public void setClusterName(String clusterName) {
        this.clusterName = clusterName;
    }

    public String effectiveJdbcUrl() {
        if (jdbcUrl != null && !jdbcUrl.isBlank()) {
            return jdbcUrl.trim();
        }
        if (url != null && !url.isBlank()) {
            return url.trim();
        }
        return DEFAULT_JDBC_URL;
    }

    public DataSourceConfig toDataSourceConfig() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("clusterEnabled", clusterEnabled);
        properties.put("clusterName", clusterName == null ? "" : clusterName);
        return new DataSourceConfig(
                "platform-clickhouse",
                "ClickHouse",
                DataSourceType.CLICKHOUSE,
                effectiveJdbcUrl(),
                username,
                password,
                maxPoolSize,
                0,
                false,
                connectionTimeoutMs,
                properties);
    }
}
