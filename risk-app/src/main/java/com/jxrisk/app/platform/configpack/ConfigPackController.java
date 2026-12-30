package com.jxrisk.app.platform.configpack;

import com.fasterxml.jackson.databind.JsonNode;
import com.jxrisk.app.platform.auth.CurrentUserContext;
import com.jxrisk.ext.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

/**
 * Standard config-pack endpoints under {@code /api/v1/platform/config-packs}:
 * export, dry-run diff preview, transactional apply and one-click rollback.
 */
@RestController
@RequestMapping("/api/v1/platform/config-packs")
public class ConfigPackController {

    private final ConfigPackService configPackService;

    public ConfigPackController(ConfigPackService configPackService) {
        this.configPackService = configPackService;
    }

    @PostMapping("/export")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> exportPack(@RequestBody(required = false) JsonNode body,
                                                       HttpServletRequest request) {
        String packName = null;
        if (body != null && body.isObject()) {
            if (body.hasNonNull("packName")) {
                packName = body.get("packName").asText();
            } else if (body.hasNonNull("name")) {
                packName = body.get("name").asText();
            }
        }
        String operator = operator();
        return ApiResponse.ok(configPackService.exportPack(packName, operator),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/import/dry-run")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> dryRun(@RequestBody(required = false) JsonNode body,
                                                   HttpServletRequest request) {
        return ApiResponse.ok(configPackService.dryRun(body),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/import/apply")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> apply(@RequestBody(required = false) JsonNode body,
                                                  HttpServletRequest request) {
        return ApiResponse.ok(configPackService.applyImport(body, operator()),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/{historyId}/rollback")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> rollback(@PathVariable("historyId") long historyId,
                                                     HttpServletRequest request) {
        return ApiResponse.ok(configPackService.rollback(historyId, operator()),
                traceId(request), request.getRequestURI());
    }

    private static String operator() {
        return CurrentUserContext.current()
                .map(CurrentUserContext.CurrentUser::userId)
                .orElse("system");
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
