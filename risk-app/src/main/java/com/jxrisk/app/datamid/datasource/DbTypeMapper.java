package com.jxrisk.app.datamid.datasource;

import com.jxdatamid.spi.dialect.DataSourceType;

import java.util.Locale;

/**
 * Maps legacy {@code jxd_datamodel_*} DB_TYPE values (both numeric codes and names) to {@link DataSourceType}.
 */
public final class DbTypeMapper {

    private DbTypeMapper() {
    }

    public static DataSourceType fromLegacy(String raw) {
        if (raw == null || raw.isBlank()) {
            return DataSourceType.UNKNOWN;
        }
        String value = raw.trim();
        return switch (value) {
            case "1" -> DataSourceType.MYSQL;
            case "2" -> DataSourceType.ORACLE;
            case "3" -> DataSourceType.CLICKHOUSE;
            case "4" -> DataSourceType.POSTGRESQL;
            case "5" -> DataSourceType.GBASE;
            case "7" -> DataSourceType.DB2;
            case "6" -> DataSourceType.UNKNOWN;
            default -> fromName(value);
        };
    }

    private static DataSourceType fromName(String value) {
        String normalized = value.toLowerCase(Locale.ROOT).replace("_", "").replace(" ", "");
        if (normalized.contains("clickhouse") || "ch".equals(normalized)) {
            return DataSourceType.CLICKHOUSE;
        }
        if (normalized.contains("mysql")) {
            return DataSourceType.MYSQL;
        }
        if (normalized.contains("postgres") || "pgsql".equals(normalized)) {
            return DataSourceType.POSTGRESQL;
        }
        if (normalized.contains("oracle") || "orcal".equals(normalized)) {
            return DataSourceType.ORACLE;
        }
        if (normalized.contains("gbase")) {
            return DataSourceType.GBASE;
        }
        if (normalized.contains("goldendb")) {
            return DataSourceType.GOLDENDB;
        }
        if (normalized.contains("db2")) {
            return DataSourceType.DB2;
        }
        return DataSourceType.UNKNOWN;
    }
}
