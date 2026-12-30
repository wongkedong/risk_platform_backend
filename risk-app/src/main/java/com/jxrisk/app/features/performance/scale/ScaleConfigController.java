package com.jxrisk.app.features.performance.scale;

import com.jxrisk.app.platform.auth.CurrentUserContext;
import com.jxrisk.ext.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * User scale configuration endpoints under {@code /api/v1/performance/scale-configs}.
 */
@RestController
@RequestMapping("/api/v1/performance")
@ConditionalOnProperty(name = "features.performance.enabled", havingValue = "true", matchIfMissing = true)
public class ScaleConfigController {

    private final ScaleConfigService scaleConfigService;

    public ScaleConfigController(ScaleConfigService scaleConfigService) {
        this.scaleConfigService = scaleConfigService;
    }

    @GetMapping("/scale-configs")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('performance:scale:view')")
    public ApiResponse<List<Map<String, Object>>> list(
            @RequestParam(value = "userId", required = false) String userId,
            HttpServletRequest request) {
        return ApiResponse.ok(scaleConfigService.list(userId),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/scale-configs")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('performance:scale:write')")
    public ApiResponse<Map<String, Object>> create(
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(scaleConfigService.create(body, operator),
                traceId(request), request.getRequestURI());
    }

    @PutMapping("/scale-configs/{id}")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('performance:scale:write')")
    public ApiResponse<Map<String, Object>> update(
            @PathVariable("id") long id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(scaleConfigService.update(id, body, operator),
                traceId(request), request.getRequestURI());
    }

    @DeleteMapping("/scale-configs/{id}")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('performance:scale:write')")
    public ApiResponse<Map<String, Object>> delete(
            @PathVariable("id") long id,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(scaleConfigService.delete(id, operator),
                traceId(request), request.getRequestURI());
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
