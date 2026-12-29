package com.jxrisk.app.datamid.datasource;

import com.jxdatamid.spi.dialect.DataSourceConfig;
import com.jxdatamid.spi.dialect.DataSourceDialectSpi;
import com.jxdatamid.spi.dialect.DataSourceType;
import com.jxdatamid.spi.model.TabularResult;
import com.jxrisk.app.datamid.model.MetadataRepository;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.ServiceLoader;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Data source connection pool and dialect registry.
 * Reads {@code jxd_datamodel_datasource} configurations and routes execution to the
 * matching {@link DataSourceDialectSpi} plugin discovered via {@link ServiceLoader}.
 */
@Component
public class DataSourceRegistry {

    private final MetadataRepository metadataRepository;
    private final Map<DataSourceType, DataSourceDialectSpi> dialects = new EnumMap<>(DataSourceType.class);
    private final ConcurrentMap<String, DataSourceConfig> configCache = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, HikariDataSource> pools = new ConcurrentHashMap<>();

    @Autowired
    public DataSourceRegistry(MetadataRepository metadataRepository) {
        this(metadataRepository, loadServiceLoaderDialects());
    }

    public DataSourceRegistry(MetadataRepository metadataRepository, List<DataSourceDialectSpi> dialectPlugins) {
        this.metadataRepository = metadataRepository;
        if (dialectPlugins != null) {
            for (DataSourceDialectSpi dialect : dialectPlugins) {
                if (dialect != null && dialect.supportedType() != null) {
                    dialects.putIfAbsent(dialect.supportedType(), dialect);
                }
            }
        }
    }

    private static List<DataSourceDialectSpi> loadServiceLoaderDialects() {
        return ServiceLoader.load(DataSourceDialectSpi.class).stream()
                .map(ServiceLoader.Provider::get)
                .toList();
    }

    public void register(DataSourceConfig config) {
        if (config == null) {
            return;
        }
        configCache.put(config.dataSourceId(), config);
    }

    public DataSourceConfig resolveConfig(String dataSourceId) {
        if (dataSourceId == null || dataSourceId.isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "数据源 ID 不能为空");
        }
        DataSourceConfig cached = configCache.get(dataSourceId);
        if (cached != null) {
            return cached;
        }
        DataSourceConfig loaded = metadataRepository.findDataSource(dataSourceId)
                .orElseThrow(() -> new PlatformException(ErrorCode.INVALID_PARAMETER,
                        "数据源不存在: " + dataSourceId));
        DataSourceConfig normalized = normalize(loaded);
        configCache.put(dataSourceId, normalized);
        return normalized;
    }

    private static DataSourceConfig normalize(DataSourceConfig config) {
        String normalizedUrl = MetadataRepository.normalizeJdbcUrl(config.type(), config.jdbcUrl(), null);
        if (normalizedUrl.equals(config.jdbcUrl())) {
            return config;
        }
        return new DataSourceConfig(
                config.dataSourceId(), config.name(), config.type(), normalizedUrl,
                config.username(), config.secretRef(), config.maxConnections(), config.minConnections(),
                config.readOnly(), config.connectTimeoutMs(), config.properties());
    }

    public DataSourceDialectSpi dialectFor(DataSourceType type) {
        if (type == null || type == DataSourceType.UNKNOWN) {
            throw new PlatformException(ErrorCode.UNSUPPORTED_DIALECT, "未知数据源方言");
        }
        if (type == DataSourceType.POSTGRESQL) {
            throw new PlatformException(ErrorCode.UNSUPPORTED_DIALECT,
                    "不支持的数据库方言: POSTGRESQL (UNSUPPORTED_DIALECT)");
        }
        DataSourceDialectSpi dialect = dialects.get(type);
        if (dialect == null) {
            throw new PlatformException(ErrorCode.UNSUPPORTED_DIALECT,
                    "不支持的数据库方言: " + type + " (UNSUPPORTED_DIALECT)");
        }
        return dialect;
    }

    public TabularResult queryReadOnly(String dataSourceId, String sql, Map<String, Object> boundParams,
                                       int offset, int pageSize, long maxRows) {
        DataSourceConfig config = resolveConfig(dataSourceId);
        DataSourceDialectSpi dialect = dialectFor(config.type());
        try {
            return dialect.queryReadOnly(config, sql, boundParams, offset, pageSize, maxRows);
        } catch (UnsupportedOperationException ex) {
            throw new PlatformException(ErrorCode.UNSUPPORTED_DIALECT,
                    "不支持的数据库方言: " + config.type() + " (UNSUPPORTED_DIALECT)", ex);
        }
    }

    public ReadOnlyProbe probeMetadata(String dataSourceId, String probeSql) {
        DataSourceConfig config = resolveConfig(dataSourceId);
        DataSourceDialectSpi dialect = dialectFor(config.type());
        try {
            return new ReadOnlyProbe(config.type(), dialect.probeMetadata(config, probeSql));
        } catch (UnsupportedOperationException ex) {
            throw new PlatformException(ErrorCode.UNSUPPORTED_DIALECT,
                    "不支持的数据库方言: " + config.type() + " (UNSUPPORTED_DIALECT)", ex);
        }
    }

    public boolean testConnection(String dataSourceId) {
        DataSourceConfig config = resolveConfig(dataSourceId);
        DataSourceDialectSpi dialect = dialectFor(config.type());
        try {
            return dialect.testConnection(config).reachable();
        } catch (UnsupportedOperationException ex) {
            throw new PlatformException(ErrorCode.UNSUPPORTED_DIALECT,
                    "不支持的数据库方言: " + config.type() + " (UNSUPPORTED_DIALECT)", ex);
        }
    }

    /**
     * Lazily creates (and caches) a HikariCP pool for a configured data source.
     */
    public DataSource getPool(String dataSourceId) {
        DataSourceConfig config = resolveConfig(dataSourceId);
        return pools.computeIfAbsent(dataSourceId, key -> createPool(config));
    }

    private HikariDataSource createPool(DataSourceConfig config) {
        HikariDataSource ds = new HikariDataSource();
        ds.setJdbcUrl(config.jdbcUrl());
        ds.setUsername(config.username());
        ds.setPassword(config.secretRef());
        ds.setMaximumPoolSize(Math.max(1, config.maxConnections()));
        ds.setMinimumIdle(Math.max(0, config.minConnections()));
        ds.setReadOnly(config.readOnly());
        ds.setConnectionTimeout(config.connectTimeoutMs());
        ds.setPoolName("jx-ds-" + config.dataSourceId());
        return ds;
    }

    public List<DataSourceDialectSpi> dialects() {
        return dialects.values().stream().toList();
    }

    public Optional<DataSourceDialectSpi> findDialect(DataSourceType type) {
        return Optional.ofNullable(dialects.get(type));
    }

    @PreDestroy
    public void close() {
        pools.values().forEach(HikariDataSource::close);
        pools.clear();
    }

    public record ReadOnlyProbe(DataSourceType type, List<TabularResult.ColumnMeta> columns) {
    }
}
