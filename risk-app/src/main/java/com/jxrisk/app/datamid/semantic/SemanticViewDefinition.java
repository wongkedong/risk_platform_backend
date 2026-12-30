package com.jxrisk.app.datamid.semantic;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

/**
 * API request/response model for a semantic view and its fields.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SemanticViewDefinition(
        Long id,
        @JsonAlias({"view_code"}) String viewCode,
        @JsonAlias({"view_name"}) String viewName,
        String description,
        String datasource,
        @JsonAlias({"table_name", "sourceTable", "source_table"}) String tableName,
        @JsonAlias({"default_sort", "defaultSort"}) String defaultSort,
        @JsonAlias({"required_permission", "requiredPermission"}) String requiredPermission,
        @JsonAlias({"export_enabled", "exportEnabled"}) Boolean exportEnabled,
        String status,
        @JsonAlias({"version_no", "version"}) Integer versionNo,
        @JsonAlias({"base_filter", "baseFilter"}) String baseFilter,
        List<SemanticField> fields) {

    public SemanticViewDefinition withViewCode(String code) {
        return new SemanticViewDefinition(id, code, viewName, description, datasource, tableName,
                defaultSort, requiredPermission, exportEnabled, status, versionNo, baseFilter, fields);
    }
}
