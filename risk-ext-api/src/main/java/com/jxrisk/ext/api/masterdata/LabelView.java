package com.jxrisk.ext.api.masterdata;

/**
 * Immutable read model of a label/indicator definition.
 */
public record LabelView(
        String labelId,
        String labelName,
        String labelDesc,
        String labelType,
        String labelSourceTable,
        boolean dynamic,
        Integer sortOrder,
        String dateDim) {
}
