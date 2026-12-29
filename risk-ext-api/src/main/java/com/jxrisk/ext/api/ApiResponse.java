package com.jxrisk.ext.api;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;

/**
 * Unified API response envelope. Success uses {@code code = "0"}.
 * {@code timestamp} is ISO-8601 formatted in Asia/Shanghai.
 */
public record ApiResponse<T>(
        String code,
        String message,
        T data,
        String traceId,
        String timestamp,
        String path,
        List<ErrorDetail> details) {

    public static final String SUCCESS_CODE = "0";
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter ISO_OFFSET = DateTimeFormatter.ISO_OFFSET_DATE_TIME;

    public record ErrorDetail(String field, String reason, boolean retryable) {
    }

    public ApiResponse {
        Objects.requireNonNull(code, "code must not be null");
        message = message == null ? "" : message;
        traceId = traceId == null ? "" : traceId;
        timestamp = timestamp == null ? nowIso() : timestamp;
        details = details == null ? List.of() : List.copyOf(details);
    }

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(SUCCESS_CODE, "OK", data, "", nowIso(), null, List.of());
    }

    public static <T> ApiResponse<T> ok(T data, String traceId, String path) {
        return new ApiResponse<>(SUCCESS_CODE, "OK", data, traceId, nowIso(), path, List.of());
    }

    public static <T> ApiResponse<T> fail(ErrorCode code, String detail) {
        Objects.requireNonNull(code, "error code must not be null");
        String message = detail == null || detail.isBlank() ? code.defaultMessage() : detail;
        return new ApiResponse<>(code.code(), message, null, "", nowIso(), null, List.of());
    }

    public static <T> ApiResponse<T> fail(ErrorCode code, String detail, String traceId, String path) {
        Objects.requireNonNull(code, "error code must not be null");
        String message = detail == null || detail.isBlank() ? code.defaultMessage() : detail;
        return new ApiResponse<>(code.code(), message, null, traceId, nowIso(), path, List.of());
    }

    public boolean success() {
        return SUCCESS_CODE.equals(code);
    }

    public static String nowIso() {
        return OffsetDateTime.now(SHANGHAI).format(ISO_OFFSET);
    }
}
