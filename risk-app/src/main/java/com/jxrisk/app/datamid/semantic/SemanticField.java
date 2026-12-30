package com.jxrisk.app.datamid.semantic;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.Locale;

/**
 * Semantic field/metric metadata record (one row of {@code dm_semantic_field}).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SemanticField(
        @JsonAlias({"field_code", "code"}) String fieldCode,
        @JsonAlias({"physical_column", "column", "columnName"}) String physicalColumn,
        @JsonAlias({"display_name", "fieldName", "name", "label"}) String displayName,
        @JsonAlias({"field_type", "type", "typeName"}) String fieldType,
        @JsonAlias({"aggregate_expr", "aggregateExpr", "expr", "expression"}) String aggregateExpr,
        @JsonAlias({"dict_code", "dictCode", "dict"}) String dictCode,
        @JsonAlias({"filterable", "canFilter"}) Boolean filterable,
        @JsonAlias({"scale_no", "scaleNo", "scale", "decimalScale"}) Integer scale,
        @JsonAlias({"column_width", "columnWidth", "width"}) Integer columnWidth,
        @JsonAlias({"sort_no", "sortNo", "sortOrder"}) Integer sortNo) {

    public static final String TYPE_STRING = "STRING";
    public static final String TYPE_DECIMAL = "DECIMAL";
    public static final String TYPE_DATE = "DATE";
    public static final String TYPE_ENUM = "ENUM";

    public String normalizedFieldType() {
        return fieldType == null ? TYPE_STRING : fieldType.trim().toUpperCase(Locale.ROOT);
    }

    public boolean isFilterable() {
        return filterable == null || filterable;
    }

    public int effectiveScale() {
        if (scale != null) {
            return Math.max(0, scale);
        }
        return TYPE_DECIMAL.equals(normalizedFieldType()) ? 2 : 0;
    }

    public int effectiveWidth() {
        return columnWidth == null || columnWidth <= 0 ? 120 : columnWidth;
    }

    public int effectiveSortNo() {
        return sortNo == null ? 0 : sortNo;
    }

    public String effectiveLabel() {
        return displayName == null || displayName.isBlank() ? fieldCode : displayName;
    }
}
