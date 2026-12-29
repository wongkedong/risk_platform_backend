package com.jxrisk.app.features.monitoring.config;

import com.jxrisk.app.platform.auth.CurrentUserContext;
import com.jxrisk.ext.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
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
 * Specific asset classification endpoints under
 * {@code /api/v1/monitoring/config/specific-assets}.
 */
@RestController
@RequestMapping("/api/v1/monitoring/config/specific-assets")
@ConditionalOnProperty(name = "features.monitoring.enabled", havingValue = "true", matchIfMissing = true)
public class SpecificAssetController {

    private final SpecificAssetService specificAssetService;

    public SpecificAssetController(SpecificAssetService specificAssetService) {
        this.specificAssetService = specificAssetService;
    }

    @GetMapping
    public ApiResponse<List<Map<String, Object>>> list(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "finprodId", required = false) String finprodId,
            HttpServletRequest request) {
        return ApiResponse.ok(specificAssetService.list(keyword, finprodId),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/{specificId}")
    public ApiResponse<Map<String, Object>> detail(@PathVariable("specificId") String specificId,
                                                   HttpServletRequest request) {
        return ApiResponse.ok(specificAssetService.get(specificId),
                traceId(request), request.getRequestURI());
    }

    @PostMapping
    public ApiResponse<Map<String, Object>> create(
            @RequestBody SpecificAssetService.SpecificAssetRequest body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(specificAssetService.create(body, operator),
                traceId(request), request.getRequestURI());
    }

    @PutMapping("/{specificId}")
    public ApiResponse<Map<String, Object>> update(
            @PathVariable("specificId") String specificId,
            @RequestBody SpecificAssetService.SpecificAssetRequest body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(specificAssetService.update(specificId, body, operator),
                traceId(request), request.getRequestURI());
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
