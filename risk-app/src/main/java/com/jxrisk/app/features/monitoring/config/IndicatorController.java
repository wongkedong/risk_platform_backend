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
 * Monitoring indicator and indicator-parameter configuration endpoints under
 * {@code /api/v1/monitoring/config/indicators}.
 */
@RestController
@RequestMapping("/api/v1/monitoring/config/indicators")
@ConditionalOnProperty(name = "features.monitoring.enabled", havingValue = "true", matchIfMissing = true)
public class IndicatorController {

    private final IndicatorService indicatorService;
    private final IndicatorParamService indicatorParamService;

    public IndicatorController(IndicatorService indicatorService,
                               IndicatorParamService indicatorParamService) {
        this.indicatorService = indicatorService;
        this.indicatorParamService = indicatorParamService;
    }

    @GetMapping
    public ApiResponse<List<Map<String, Object>>> list(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "supType", required = false) String supType,
            @RequestParam(value = "indType", required = false) String indType,
            @RequestParam(value = "riskCate", required = false) String riskCate,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "pageNo", required = false) Integer pageNo,
            @RequestParam(value = "pageSize", defaultValue = "100") int pageSize,
            HttpServletRequest request) {
        int effectivePage = pageNo == null ? page : pageNo;
        return ApiResponse.ok(indicatorService.list(keyword, supType, indType, riskCate,
                effectivePage, pageSize), traceId(request), request.getRequestURI());
    }

    @PostMapping
    public ApiResponse<Map<String, Object>> create(@RequestBody IndicatorService.IndicatorRequest body,
                                                   HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(indicatorService.create(body, operator),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/params")
    public ApiResponse<List<IndicatorParamService.ParamView>> params(
            @RequestParam(value = "paraCode", required = false) String paraCode,
            HttpServletRequest request) {
        return ApiResponse.ok(indicatorParamService.listParams(paraCode),
                traceId(request), request.getRequestURI());
    }

    @PutMapping("/params")
    public ApiResponse<IndicatorParamService.ParamView> upsertParams(
            @RequestBody IndicatorParamService.IndicatorParamRequest body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(indicatorParamService.upsertParam(body, operator),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/params/{paraCode}/fix-records")
    public ApiResponse<List<IndicatorParamService.FixRecordView>> fixRecords(
            @PathVariable("paraCode") String paraCode,
            HttpServletRequest request) {
        return ApiResponse.ok(indicatorParamService.listFixRecords(paraCode),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/{indId}")
    public ApiResponse<Map<String, Object>> detail(@PathVariable("indId") String indId,
                                                   HttpServletRequest request) {
        return ApiResponse.ok(indicatorService.get(indId),
                traceId(request), request.getRequestURI());
    }

    @PutMapping("/{indId}")
    public ApiResponse<Map<String, Object>> update(@PathVariable("indId") String indId,
                                                   @RequestBody IndicatorService.IndicatorRequest body,
                                                   HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(indicatorService.update(indId, body, operator),
                traceId(request), request.getRequestURI());
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
