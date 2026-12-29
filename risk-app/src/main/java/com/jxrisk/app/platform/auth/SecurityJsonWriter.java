package com.jxrisk.app.platform.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxrisk.ext.api.ApiResponse;
import com.jxrisk.ext.api.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Writes unified {@link ApiResponse} JSON error bodies from the Spring Security filter chain.
 */
public final class SecurityJsonWriter {

    private SecurityJsonWriter() {
    }

    public static void write(HttpServletResponse response, ObjectMapper mapper, HttpStatus status,
                             ErrorCode errorCode, String message, HttpServletRequest request) throws IOException {
        if (response.isCommitted()) {
            return;
        }
        String traceId = request.getHeader("X-Trace-Id");
        ApiResponse<Void> body = ApiResponse.fail(errorCode, message,
                traceId == null ? "" : traceId, request.getRequestURI());
        response.setStatus(status.value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        mapper.writeValue(response.getWriter(), body);
    }
}
