package com.jxrisk.app.features.stresstest.config;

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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Stress-test configuration endpoints under {@code /api/v1/stresstest/config}.
 */
@RestController
@RequestMapping("/api/v1/stresstest/config")
@ConditionalOnProperty(name = "features.stresstest.enabled", havingValue = "true", matchIfMissing = true)
public class StressConfigController {

    private final StressConfigService stressConfigService;

    public StressConfigController(StressConfigService stressConfigService) {
        this.stressConfigService = stressConfigService;
    }

    // ------------------------------------------------------------------ scenarios

    @GetMapping("/scenarios")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('stresstest:config:view')")
    public ApiResponse<List<Map<String, Object>>> listScenarios(HttpServletRequest request) {
        return ApiResponse.ok(stressConfigService.listScenarios(),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/scenarios")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('stresstest:config:write')")
    public ApiResponse<Map<String, Object>> createScenario(
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(stressConfigService.createScenario(body, operator),
                traceId(request), request.getRequestURI());
    }

    @PutMapping("/scenarios/{scenarioId}")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('stresstest:config:write')")
    public ApiResponse<Map<String, Object>> updateScenario(
            @PathVariable("scenarioId") long scenarioId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(stressConfigService.updateScenario(scenarioId, body, operator),
                traceId(request), request.getRequestURI());
    }

    @DeleteMapping("/scenarios/{scenarioId}")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('stresstest:config:write')")
    public ApiResponse<Map<String, Object>> deleteScenario(
            @PathVariable("scenarioId") long scenarioId,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(stressConfigService.deleteScenario(scenarioId, operator),
                traceId(request), request.getRequestURI());
    }

    // ------------------------------------------------------------------ templates

    @GetMapping("/templates")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('stresstest:config:view')")
    public ApiResponse<List<Map<String, Object>>> listTemplates(HttpServletRequest request) {
        return ApiResponse.ok(stressConfigService.listTemplates(),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/templates")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('stresstest:config:write')")
    public ApiResponse<Map<String, Object>> createTemplate(
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(stressConfigService.createTemplate(body, operator),
                traceId(request), request.getRequestURI());
    }

    @PutMapping("/templates/{templateId}")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('stresstest:config:write')")
    public ApiResponse<Map<String, Object>> updateTemplate(
            @PathVariable("templateId") long templateId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(stressConfigService.updateTemplate(templateId, body, operator),
                traceId(request), request.getRequestURI());
    }

    @DeleteMapping("/templates/{templateId}")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('stresstest:config:write')")
    public ApiResponse<Map<String, Object>> deleteTemplate(
            @PathVariable("templateId") long templateId,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(stressConfigService.deleteTemplate(templateId, operator),
                traceId(request), request.getRequestURI());
    }

    // ------------------------------------------------------------------ liquidity coefficients

    @GetMapping("/liquidity-coeffs")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('stresstest:config:view')")
    public ApiResponse<List<Map<String, Object>>> listLiquidityCoeffs(HttpServletRequest request) {
        return ApiResponse.ok(stressConfigService.listLiquidityCoeffs(),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/liquidity-coeffs")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('stresstest:config:write')")
    public ApiResponse<Map<String, Object>> createLiquidityCoeff(
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(stressConfigService.createLiquidityCoeff(body, operator),
                traceId(request), request.getRequestURI());
    }

    @PutMapping("/liquidity-coeffs/{id}")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('stresstest:config:write')")
    public ApiResponse<Map<String, Object>> updateLiquidityCoeff(
            @PathVariable("id") long id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(stressConfigService.updateLiquidityCoeff(id, body, operator),
                traceId(request), request.getRequestURI());
    }

    @DeleteMapping("/liquidity-coeffs/{id}")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('stresstest:config:write')")
    public ApiResponse<Map<String, Object>> deleteLiquidityCoeff(
            @PathVariable("id") long id,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(stressConfigService.deleteLiquidityCoeff(id, operator),
                traceId(request), request.getRequestURI());
    }

    // ------------------------------------------------------------------ factor presets

    @GetMapping("/factor-presets")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('stresstest:config:view')")
    public ApiResponse<List<Map<String, Object>>> listFactorPresets(HttpServletRequest request) {
        return ApiResponse.ok(stressConfigService.listFactorPresets(),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/factor-presets")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('stresstest:config:write')")
    public ApiResponse<Map<String, Object>> createFactorPreset(
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(stressConfigService.createFactorPreset(body, operator),
                traceId(request), request.getRequestURI());
    }

    @DeleteMapping("/factor-presets/{id}")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('stresstest:config:write')")
    public ApiResponse<Map<String, Object>> deleteFactorPreset(
            @PathVariable("id") long id,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(stressConfigService.deleteFactorPreset(id, operator),
                traceId(request), request.getRequestURI());
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
