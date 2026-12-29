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
 * Individuation configuration endpoints under {@code /api/v1/monitoring/config/individ}.
 */
@RestController
@RequestMapping("/api/v1/monitoring/config/individ")
@ConditionalOnProperty(name = "features.monitoring.enabled", havingValue = "true", matchIfMissing = true)
public class IndividuationController {

    private final IndividuationService individuationService;

    public IndividuationController(IndividuationService individuationService) {
        this.individuationService = individuationService;
    }

    @GetMapping("/conditions")
    public ApiResponse<List<Map<String, Object>>> listConditions(
            @RequestParam(value = "prtBagId", required = false) String prtBagId,
            @RequestParam(value = "indId", required = false) String indId,
            HttpServletRequest request) {
        return ApiResponse.ok(individuationService.listConditions(prtBagId, indId),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/conditions")
    public ApiResponse<Map<String, Object>> createCondition(
            @RequestBody IndividuationService.IndividuationConditionRequest body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(individuationService.createCondition(body, operator),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/special-stages")
    public ApiResponse<List<Map<String, Object>>> listSpecialStages(
            @RequestParam(value = "prtBagId", required = false) String prtBagId,
            @RequestParam(value = "indId", required = false) String indId,
            HttpServletRequest request) {
        return ApiResponse.ok(individuationService.listSpecialStages(prtBagId, indId),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/special-stages")
    public ApiResponse<Map<String, Object>> createSpecialStage(
            @RequestBody IndividuationService.SpecialStageRequest body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(individuationService.createSpecialStage(body, operator),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/excluded-assets")
    public ApiResponse<List<Map<String, Object>>> listExcludedAssets(
            @RequestParam(value = "prtBagId", required = false) String prtBagId,
            @RequestParam(value = "indId", required = false) String indId,
            HttpServletRequest request) {
        return ApiResponse.ok(individuationService.listExcludedAssets(prtBagId, indId),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/excluded-assets")
    public ApiResponse<Map<String, Object>> createExcludedAsset(
            @RequestBody IndividuationService.ExcludedAssetRequest body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(individuationService.createExcludedAsset(body, operator),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/unites")
    public ApiResponse<List<Map<String, Object>>> listUnites(
            @RequestParam(value = "prtBagId", required = false) String prtBagId,
            @RequestParam(value = "indId", required = false) String indId,
            HttpServletRequest request) {
        return ApiResponse.ok(individuationService.listUnites(prtBagId, indId),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/unites")
    public ApiResponse<Map<String, Object>> createUnite(
            @RequestBody IndividuationService.UniteRequest body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(individuationService.createUnite(body, operator),
                traceId(request), request.getRequestURI());
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
