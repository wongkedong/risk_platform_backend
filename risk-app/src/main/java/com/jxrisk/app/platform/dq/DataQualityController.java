package com.jxrisk.app.platform.dq;

import com.fasterxml.jackson.databind.JsonNode;
import com.jxrisk.app.platform.auth.CurrentUserContext;
import com.jxrisk.ext.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Data quality probe endpoints under {@code /api/v1/platform/dq}.
 */
@RestController
@RequestMapping("/api/v1/platform/dq")
public class DataQualityController {

    private final DataQualityProbeService probeService;

    public DataQualityController(DataQualityProbeService probeService) {
        this.probeService = probeService;
    }

    @GetMapping("/rules")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<DataQualityRuleRepository.DataQualityRule>> rules(HttpServletRequest request) {
        return ApiResponse.ok(probeService.listRules(), traceId(request), request.getRequestURI());
    }

    @PostMapping("/run")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> run(@RequestBody(required = false) JsonNode body,
                                               @RequestParam(value = "bizDate", required = false) String bizDateParam,
                                               HttpServletRequest request) {
        LocalDate bizDate = resolveBizDate(body, bizDateParam);
        String triggerType = body != null && body.hasNonNull("triggerType")
                ? body.get("triggerType").asText() : DataQualityProbeService.TRIGGER_MANUAL;
        String operator = CurrentUserContext.current()
                .map(CurrentUserContext.CurrentUser::userId)
                .orElse("system");
        return ApiResponse.ok(probeService.runAll(bizDate, triggerType, operator),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/runs/latest")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> latest(HttpServletRequest request) {
        return ApiResponse.ok(probeService.latestRun(), traceId(request), request.getRequestURI());
    }

    private static LocalDate resolveBizDate(JsonNode body, String bizDateParam) {
        String raw = null;
        if (body != null && body.isObject()) {
            if (body.hasNonNull("bizDate")) {
                raw = body.get("bizDate").asText();
            } else if (body.hasNonNull("date")) {
                raw = body.get("date").asText();
            }
        }
        if (raw == null || raw.isBlank()) {
            raw = bizDateParam;
        }
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(raw.trim());
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("bizDate 格式非法，应为 yyyy-MM-dd: " + raw);
        }
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
