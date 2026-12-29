package com.jxdatamid.spi.model;

import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Immutable execution context shared by all model and ETL executions.
 */
public record ExecutionContext(
        String executionId,
        String traceId,
        String tenantId,
        LocalDate bizDate,
        String batchNo,
        String operatorId,
        Map<String, Object> params,
        Map<String, Object> sqlParams,
        long maxRows,
        long queryTimeoutMs,
        boolean forced) {

    public ExecutionContext {
        if (executionId == null || executionId.isBlank()) {
            throw new IllegalArgumentException("executionId must not be blank");
        }
        if (traceId == null || traceId.isBlank()) {
            throw new IllegalArgumentException("traceId must not be blank");
        }
        params = immutableCopy(params);
        sqlParams = immutableCopy(sqlParams);
        if (maxRows <= 0) {
            maxRows = 10_000L;
        }
        if (queryTimeoutMs <= 0) {
            queryTimeoutMs = 30_000L;
        }
    }

    private static Map<String, Object> immutableCopy(Map<String, Object> source) {
        if (source == null || source.isEmpty()) {
            return Map.of();
        }
        return Collections.unmodifiableMap(new LinkedHashMap<>(source));
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private String executionId;
        private String traceId;
        private String tenantId;
        private LocalDate bizDate;
        private String batchNo;
        private String operatorId;
        private Map<String, Object> params = Map.of();
        private Map<String, Object> sqlParams = Map.of();
        private long maxRows = 10_000L;
        private long queryTimeoutMs = 30_000L;
        private boolean forced;

        private Builder() {
        }

        public Builder executionId(String value) {
            this.executionId = value;
            return this;
        }

        public Builder traceId(String value) {
            this.traceId = value;
            return this;
        }

        public Builder tenantId(String value) {
            this.tenantId = value;
            return this;
        }

        public Builder bizDate(LocalDate value) {
            this.bizDate = value;
            return this;
        }

        public Builder batchNo(String value) {
            this.batchNo = value;
            return this;
        }

        public Builder operatorId(String value) {
            this.operatorId = value;
            return this;
        }

        public Builder params(Map<String, Object> value) {
            this.params = value;
            return this;
        }

        public Builder sqlParams(Map<String, Object> value) {
            this.sqlParams = value;
            return this;
        }

        public Builder maxRows(long value) {
            this.maxRows = value;
            return this;
        }

        public Builder queryTimeoutMs(long value) {
            this.queryTimeoutMs = value;
            return this;
        }

        public Builder forced(boolean value) {
            this.forced = value;
            return this;
        }

        public ExecutionContext build() {
            return new ExecutionContext(
                    executionId, traceId, tenantId, bizDate, batchNo, operatorId,
                    params, sqlParams, maxRows, queryTimeoutMs, forced);
        }
    }
}
