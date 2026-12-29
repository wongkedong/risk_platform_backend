package com.jxdatamid.spi.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Unified two-dimensional result with column metadata.
 */
public record TabularResult(
        List<ColumnMeta> columns,
        List<Map<String, Object>> rows,
        long totalRows,
        boolean truncated,
        Map<String, Object> metrics) {

    public record ColumnMeta(
            String name,
            String label,
            String typeName,
            boolean nullable,
            Integer precision,
            Integer scale,
            Integer length,
            String comment) {

        public ColumnMeta {
            if (name == null || name.isBlank()) {
                throw new IllegalArgumentException("column name must not be blank");
            }
            typeName = typeName == null || typeName.isBlank() ? "UNKNOWN" : typeName;
            label = label == null ? name : label;
        }
    }

    public TabularResult {
        columns = columns == null ? List.of() : List.copyOf(columns);
        rows = rows == null ? List.of() : copyRows(rows);
        metrics = metrics == null
                ? Map.of()
                : Collections.unmodifiableMap(new LinkedHashMap<>(metrics));
    }

    private static List<Map<String, Object>> copyRows(List<Map<String, Object>> source) {
        List<Map<String, Object>> copy = new java.util.ArrayList<>(source.size());
        for (Map<String, Object> row : source) {
            if (row == null) {
                copy.add(Map.of());
            } else {
                copy.add(Collections.unmodifiableMap(new LinkedHashMap<>(row)));
            }
        }
        return Collections.unmodifiableList(copy);
    }

    public static TabularResult empty() {
        return new TabularResult(List.of(), List.of(), 0L, false, Map.of());
    }
}
