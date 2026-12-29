package com.cust.smoke;

import com.jxrisk.ext.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Customer-specific smoke endpoint mounted by the external extension jar.
 */
@RestController
@RequestMapping("/api/v1/ext/smoke")
public class SmokePingController {

    @GetMapping("/ping")
    public ApiResponse<Map<String, Object>> ping(HttpServletRequest request) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("moduleId", SmokeExtAutoConfiguration.MODULE_ID);
        body.put("status", "pong");
        String traceId = request == null ? null : request.getHeader("X-Trace-Id");
        if (traceId == null || traceId.isBlank()) {
            traceId = UUID.randomUUID().toString().replace("-", "");
        }
        String path = request == null ? "/api/v1/ext/smoke/ping" : request.getRequestURI();
        return ApiResponse.ok(body, traceId, path);
    }
}
