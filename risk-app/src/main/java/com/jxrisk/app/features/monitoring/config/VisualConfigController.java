package com.jxrisk.app.features.monitoring.config;

import com.jxrisk.app.platform.auth.CurrentUserContext;
import com.jxrisk.ext.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Visual configuration endpoints under {@code /api/v1/monitoring/config/visual-config}.
 */
@RestController
@RequestMapping("/api/v1/monitoring/config/visual-config")
@ConditionalOnProperty(name = "features.monitoring.enabled", havingValue = "true", matchIfMissing = true)
public class VisualConfigController {

    private final VisualConfigService visualConfigService;

    public VisualConfigController(VisualConfigService visualConfigService) {
        this.visualConfigService = visualConfigService;
    }

    @GetMapping
    public ApiResponse<List<IndicatorParamService.ParamView>> get(
            @RequestParam(value = "paraCode", required = false) String paraCode,
            HttpServletRequest request) {
        return ApiResponse.ok(visualConfigService.getVisualConfig(paraCode),
                traceId(request), request.getRequestURI());
    }

    @PutMapping
    public ApiResponse<IndicatorParamService.ParamView> save(
            @RequestBody VisualConfigService.VisualConfigRequest body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(visualConfigService.saveVisualConfig(body, operator),
                traceId(request), request.getRequestURI());
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
