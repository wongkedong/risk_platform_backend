package com.jxrisk.app.features.monitoring.config;

import com.jxrisk.app.platform.auth.CurrentUserContext;
import com.jxrisk.ext.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Portfolio monitoring points, packages and auto-relation endpoints under
 * {@code /api/v1/monitoring/config}.
 */
@RestController
@RequestMapping("/api/v1/monitoring/config")
@ConditionalOnProperty(name = "features.monitoring.enabled", havingValue = "true", matchIfMissing = true)
public class PortfolioIndicatorController {

    private final PortfolioIndicatorService portfolioIndicatorService;
    private final AutoRelateService autoRelateService;

    public PortfolioIndicatorController(PortfolioIndicatorService portfolioIndicatorService,
                                        AutoRelateService autoRelateService) {
        this.portfolioIndicatorService = portfolioIndicatorService;
        this.autoRelateService = autoRelateService;
    }

    @GetMapping("/portfolio-indicators")
    public ApiResponse<List<Map<String, Object>>> listPortfolioIndicators(
            @RequestParam(value = "portfolioId", required = false) String portfolioId,
            @RequestParam(value = "indId", required = false) String indId,
            HttpServletRequest request) {
        return ApiResponse.ok(portfolioIndicatorService.listPortfolioIndicators(portfolioId, indId),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/portfolio-indicators")
    public ApiResponse<Map<String, Object>> bindPortfolioIndicator(
            @RequestBody PortfolioIndicatorService.PortfolioIndicatorRequest body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(portfolioIndicatorService.bindPortfolioIndicator(body, operator),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/packages")
    public ApiResponse<List<Map<String, Object>>> listPackages(
            @RequestParam(value = "keyword", required = false) String keyword,
            HttpServletRequest request) {
        return ApiResponse.ok(portfolioIndicatorService.listPackages(keyword),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/packages")
    public ApiResponse<Map<String, Object>> savePackage(
            @RequestBody PortfolioIndicatorService.PackageRequest body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(portfolioIndicatorService.savePackage(body, operator),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/auto-relate/execute")
    public ApiResponse<Map<String, Object>> executeAutoRelate(
            @RequestBody AutoRelateService.AutoRelateRequest body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(autoRelateService.execute(body, operator),
                traceId(request), request.getRequestURI());
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
