package com.jxrisk.ext.api;

import java.util.List;

/**
 * Unified pagination payload for {@code ApiResponse.data}.
 */
public record PageResult<T>(
        List<T> items,
        long total,
        int pageNo,
        int pageSize,
        boolean hasMore) {

    public PageResult {
        items = items == null ? List.of() : List.copyOf(items);
        if (pageNo < 1) {
            pageNo = 1;
        }
        if (pageSize < 1) {
            pageSize = 20;
        }
        total = Math.max(total, 0L);
    }

    public static <T> PageResult<T> of(List<T> items, long total, int pageNo, int pageSize) {
        long offset = (long) (pageNo - 1) * pageSize;
        boolean hasMore = offset + (items == null ? 0 : items.size()) < total;
        return new PageResult<>(items, total, pageNo, pageSize, hasMore);
    }

    public static <T> PageResult<T> empty(int pageNo, int pageSize) {
        return new PageResult<>(List.of(), 0L, pageNo, pageSize, false);
    }
}
