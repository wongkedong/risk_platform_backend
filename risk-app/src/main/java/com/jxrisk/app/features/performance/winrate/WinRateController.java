package com.jxrisk.app.features.performance.winrate;

import com.jxrisk.ext.api.ApiResponse;
import com.jxrisk.ext.api.PageResult;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Win-rate analysis endpoints under {@code /api/v1/performance/winrate}.
 */
@RestController
@RequestMapping("/api/v1/performance/winrate")
@ConditionalOnProperty(name = "features.performance.enabled", havingValue = "true", matchIfMissing = true)
public class WinRateController {

    private final WinRateService winRateService;

    public WinRateController(WinRateService winRateService) {
        this.winRateService = winRateService;
    }

    @GetMapping("/summary")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<Map<String, Object>>> summary(
            @RequestParam(value = "portIds", required = false) List<String> portIds,
            @RequestParam(value = "portId", required = false) String portId,
            @RequestParam(value = "bizDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate bizDate,
            HttpServletRequest request) {
        List<String> effective = portIds == null ? List.of() : portIds;
        if ((effective == null || effective.isEmpty()) && portId != null && !portId.isBlank()) {
            effective = List.of(portId);
        }
        return ApiResponse.ok(winRateService.summary(effective, bizDate),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/timeseries")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<Map<String, Object>>> timeseries(
            @RequestParam(value = "portId", required = false) String portId,
            @RequestParam(value = "startDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            HttpServletRequest request) {
        return ApiResponse.ok(winRateService.timeseries(portId, startDate, endDate),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/metrics")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<PageResult<Map<String, Object>>> metrics(
            @RequestParam(value = "portIds", required = false) List<String> portIds,
            @RequestParam(value = "portId", required = false) String portId,
            @RequestParam(value = "startDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "pageNo", required = false) Integer pageNo,
            @RequestParam(value = "pageSize", defaultValue = "20") int pageSize,
            HttpServletRequest request) {
        List<String> effective = portIds == null ? List.of() : portIds;
        if ((effective == null || effective.isEmpty()) && portId != null && !portId.isBlank()) {
            effective = List.of(portId);
        }
        int effectivePage = pageNo == null ? page : pageNo;
        return ApiResponse.ok(winRateService.metrics(effective, startDate, endDate, effectivePage, pageSize),
                traceId(request), request.getRequestURI());
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
