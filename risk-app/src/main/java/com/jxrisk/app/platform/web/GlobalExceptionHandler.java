package com.jxrisk.app.platform.web;

import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ApiResponse;
import com.jxrisk.ext.api.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Global exception handler returning the unified {@link ApiResponse}.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(PlatformException.class)
    public ResponseEntity<ApiResponse<Void>> handlePlatformException(PlatformException ex,
                                                                     HttpServletRequest request) {
        ErrorCode code = ex.errorCode();
        return ResponseEntity.status(statusOf(code))
                .body(ApiResponse.fail(code, ex.getMessage(), traceIdOf(request), request.getRequestURI()));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Void>> handleAccessDenied(AccessDeniedException ex,
                                                                 HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ApiResponse.fail(ErrorCode.FORBIDDEN, "无权限访问该资源",
                        traceIdOf(request), request.getRequestURI()));
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiResponse<Void>> handleAuthentication(AuthenticationException ex,
                                                                   HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ApiResponse.fail(ErrorCode.UNAUTHENTICATED, "未登录或登录已过期",
                        traceIdOf(request), request.getRequestURI()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiResponse<Void>> handleIllegalArgument(IllegalArgumentException ex,
                                                                 HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.fail(ErrorCode.INVALID_PARAMETER, ex.getMessage(),
                        traceIdOf(request), request.getRequestURI()));
    }

    @ExceptionHandler(UnsupportedOperationException.class)
    public ResponseEntity<ApiResponse<Void>> handleUnsupported(UnsupportedOperationException ex,
                                                             HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED)
                .body(ApiResponse.fail(ErrorCode.SYSTEM_ERROR, ex.getMessage(),
                        traceIdOf(request), request.getRequestURI()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleGeneric(Exception ex, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.fail(ErrorCode.SYSTEM_ERROR, "系统内部错误",
                        traceIdOf(request), request.getRequestURI()));
    }

    private static HttpStatus statusOf(ErrorCode code) {
        return switch (code) {
            case MODEL_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case INVALID_PARAMETER, IDEMPOTENCY_CONFLICT, SQL_SAFETY_REJECTED,
                    UNSUPPORTED_DIALECT, MODEL_CYCLE_DETECTED, PASSWORD_REUSE -> HttpStatus.BAD_REQUEST;
            case UNAUTHENTICATED, TOKEN_INVALID -> HttpStatus.UNAUTHORIZED;
            case FORBIDDEN -> HttpStatus.FORBIDDEN;
            case ENTITY_DELETE_BLOCKED -> HttpStatus.CONFLICT;
            case ACCOUNT_LOCKED -> HttpStatus.LOCKED;
            case CACHE_DEGRADED -> HttpStatus.SERVICE_UNAVAILABLE;
            case BULKHEAD_REJECTED -> HttpStatus.TOO_MANY_REQUESTS;
            case FIN_TIMEOUT, BATCH_POLL_TIMEOUT -> HttpStatus.GATEWAY_TIMEOUT;
            case FIN_UNREACHABLE -> HttpStatus.BAD_GATEWAY;
            default -> HttpStatus.INTERNAL_SERVER_ERROR;
        };
    }

    private static String traceIdOf(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null ? "" : header;
    }
}
