package com.jxrisk.ext.api.masterdata;

import java.util.List;

/**
 * Node of the master-data classification tree (recursively nested children).
 */
public record ClassNodeView(
        String code,
        String parentCode,
        String name,
        Integer typeCode,
        Integer level,
        Integer orderNo,
        boolean active,
        List<ClassNodeView> children) {

    public ClassNodeView {
        children = children == null ? List.of() : List.copyOf(children);
    }
}
