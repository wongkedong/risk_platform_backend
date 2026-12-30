package com.jxrisk.app.features.performance.attribution;

import com.jxdatamid.spi.model.AsyncReceipt;
import com.jxrisk.app.platform.auth.CurrentUserContext;
import com.jxrisk.ext.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.format.annotation.DateTimeFormat;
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

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Income decomposition and attribution endpoints under
 * {@code /api/v1/performance/attribution}.
 */
@RestController
@RequestMapping("/api/v1/performance/attribution")
@ConditionalOnProperty(name = "features.performance.enabled", havingValue = "true", matchIfMissing = true)
public class AttributionController {

    private final AttributionService attributionService;

    public AttributionController(AttributionService attributionService) {
        this.attributionService = attributionService;
    }

    @GetMapping("/brinson")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> brinson(
            @RequestParam(value = "portId", required = false) String portId,
            @RequestParam(value = "startDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            HttpServletRequest request) {
        return ApiResponse.ok(attributionService.brinson(portId, startDate, endDate),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/campisi")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> campisi(
            @RequestParam(value = "portId", required = false) String portId,
            @RequestParam(value = "startDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            HttpServletRequest request) {
        return ApiResponse.ok(attributionService.campisi(portId, startDate, endDate),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/contributions")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> contributions(
            @RequestParam(value = "portId", required = false) String portId,
            @RequestParam(value = "bizDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate bizDate,
            HttpServletRequest request) {
        return ApiResponse.ok(attributionService.contributions(portId, bizDate),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/models")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> models(
            @RequestParam(value = "portId", required = false) String portId,
            @RequestParam(value = "startDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            HttpServletRequest request) {
        return ApiResponse.ok(attributionService.models(portId, startDate, endDate),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/campisi-mappings")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<Map<String, Object>>> listMappings(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "fcType", required = false) String fcType,
            HttpServletRequest request) {
        return ApiResponse.ok(attributionService.listMappings(keyword, fcType),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/campisi-mappings")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> createMapping(
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        return ApiResponse.ok(attributionService.createMapping(body, CurrentUserContext.currentUserId()),
                traceId(request), request.getRequestURI());
    }

    @PutMapping("/campisi-mappings")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> updateMappingByBody(
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        return ApiResponse.ok(attributionService.updateMapping(null, body, CurrentUserContext.currentUserId()),
                traceId(request), request.getRequestURI());
    }

    @PutMapping("/campisi-mappings/{decisionRules}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> updateMapping(
            @PathVariable("decisionRules") String decisionRules,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        return ApiResponse.ok(attributionService.updateMapping(decisionRules, body,
                        CurrentUserContext.currentUserId()),
                traceId(request), request.getRequestURI());
    }

    @DeleteMapping("/campisi-mappings/{decisionRules}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> deleteMapping(
            @PathVariable("decisionRules") String decisionRules,
            HttpServletRequest request) {
        return ApiResponse.ok(attributionService.deleteMapping(decisionRules),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/recalculate")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<AsyncReceipt> recalculate(
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        return ApiResponse.ok(attributionService.recalculate(body, CurrentUserContext.currentUserId()),
                traceId(request), request.getRequestURI());
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
