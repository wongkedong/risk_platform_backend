package com.jxrisk.app.datamid.semantic;

/**
 * Semantic view metadata record (one row of {@code dm_semantic_view}).
 */
public record SemanticView(
        String viewCode,
        String viewName,
        String description,
        String datasource,
        String tableName,
        String defaultSort,
        String requiredPermission,
        boolean exportEnabled,
        String status,
        int versionNo,
        String baseFilter) {

    public static final String DATASOURCE_MYSQL = "mysql";
    public static final String DATASOURCE_CLICKHOUSE = "clickhouse";
    public static final String STATUS_ACTIVE = "ACTIVE";

    public boolean isClickHouse() {
        return DATASOURCE_CLICKHOUSE.equalsIgnoreCase(datasource);
    }

    public boolean isActive() {
        return status == null || status.isBlank() || STATUS_ACTIVE.equalsIgnoreCase(status);
    }
}
