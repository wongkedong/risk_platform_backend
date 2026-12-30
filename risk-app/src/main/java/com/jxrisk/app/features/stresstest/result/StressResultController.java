package com.jxrisk.app.features.stresstest.result;

import com.jxdatamid.spi.model.AsyncReceipt;
import com.jxrisk.app.platform.auth.CurrentUserContext;
import com.jxrisk.ext.api.ApiResponse;
import com.jxrisk.ext.api.PageResult;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

/**
 * Stress-test result analysis endpoints under {@code /api/v1/stresstest/results}.
 */
@RestController
@RequestMapping("/api/v1/stresstest/results")
@ConditionalOnProperty(name = "features.stresstest.enabled", havingValue = "true", matchIfMissing = true)
public class StressResultController {

    private final StressResultService resultService;

    public StressResultController(StressResultService resultService) {
        this.resultService = resultService;
    }

    @GetMapping("/{testId}/portfolios")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> portfolios(
            @PathVariable("testId") String testId,
            HttpServletRequest request) {
        return ApiResponse.ok(resultService.portfolios(testId),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/{testId}/assets")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<PageResult<Map<String, Object>>> assets(
            @PathVariable("testId") String testId,
            @RequestParam(value = "portId", required = false) String portId,
            @RequestParam(value = "secId", required = false) String secId,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "pageNo", required = false) Integer pageNo,
            @RequestParam(value = "pageSize", defaultValue = "20") int pageSize,
            HttpServletRequest request) {
        int effectivePage = pageNo == null ? page : pageNo;
        return ApiResponse.ok(resultService.assets(testId, portId, secId, effectivePage, pageSize),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/{testId}/explain")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> explain(
            @PathVariable("testId") String testId,
            @RequestParam(value = "portId", required = false) String portId,
            @RequestParam(value = "indId", required = false) String indId,
            HttpServletRequest request) {
        return ApiResponse.ok(resultService.explain(testId, portId, indId),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/liquidity")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<PageResult<Map<String, Object>>> liquidity(
            @RequestParam(value = "portId", required = false) String portId,
            @RequestParam(value = "bizDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate bizDate,
            @RequestParam(value = "penetrateClass", required = false) String penetrateClass,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "pageNo", required = false) Integer pageNo,
            @RequestParam(value = "pageSize", defaultValue = "20") int pageSize,
            HttpServletRequest request) {
        int effectivePage = pageNo == null ? page : pageNo;
        return ApiResponse.ok(
                resultService.liquidity(portId, bizDate, penetrateClass, effectivePage, pageSize),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/daily")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<PageResult<Map<String, Object>>> dailyResults(
            @RequestParam(value = "tagId", required = false) String tagId,
            @RequestParam(value = "tagValue", required = false) String tagValue,
            @RequestParam(value = "tagType", required = false) String tagType,
            @RequestParam(value = "startTime", required = false) String startTime,
            @RequestParam(value = "endTime", required = false) String endTime,
            @RequestParam(value = "startDate", required = false) String startDate,
            @RequestParam(value = "endDate", required = false) String endDate,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "pageNo", required = false) Integer pageNo,
            @RequestParam(value = "pageSize", defaultValue = "20") int pageSize,
            HttpServletRequest request) {
        int effectivePage = pageNo == null ? page : pageNo;
        String start = startTime == null || startTime.isBlank() ? startDate : startTime;
        String end = endTime == null || endTime.isBlank() ? endDate : endTime;
        return ApiResponse.ok(
                resultService.dailyResults(tagId, tagValue, tagType, start, end, effectivePage, pageSize),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/static")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<PageResult<Map<String, Object>>> staticResults(
            @RequestParam(value = "tagId", required = false) String tagId,
            @RequestParam(value = "tagValue", required = false) String tagValue,
            @RequestParam(value = "tagType", required = false) String tagType,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "pageNo", required = false) Integer pageNo,
            @RequestParam(value = "pageSize", defaultValue = "20") int pageSize,
            HttpServletRequest request) {
        int effectivePage = pageNo == null ? page : pageNo;
        return ApiResponse.ok(resultService.staticResults(tagId, tagValue, tagType, effectivePage, pageSize),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/{testId}/exports")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<AsyncReceipt> export(
            @PathVariable("testId") String testId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(resultService.submitExport(testId, body, operator),
                traceId(request), request.getRequestURI());
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
