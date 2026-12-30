package com.jxrisk.app.features.stresstest.task;

import com.jxdatamid.spi.model.AsyncReceipt;
import com.jxrisk.app.features.stresstest.engine.RiskFactorCalcService;
import com.jxrisk.app.platform.auth.CurrentUserContext;
import com.jxrisk.ext.api.ApiResponse;
import com.jxrisk.ext.api.PageResult;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

/**
 * Stress-test task orchestration and synchronous risk-factor calculation endpoints under
 * {@code /api/v1/stresstest}.
 */
@RestController
@RequestMapping("/api/v1/stresstest")
@ConditionalOnProperty(name = "features.stresstest.enabled", havingValue = "true", matchIfMissing = true)
public class StressTaskController {

    private final StressTaskService stressTaskService;
    private final RiskFactorCalcService riskFactorCalcService;

    public StressTaskController(StressTaskService stressTaskService,
                                RiskFactorCalcService riskFactorCalcService) {
        this.stressTaskService = stressTaskService;
        this.riskFactorCalcService = riskFactorCalcService;
    }

    @PostMapping("/tasks")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<AsyncReceipt> submitTask(
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(stressTaskService.submitTask(body, operator),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/tasks")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<PageResult<Map<String, Object>>> listTasks(
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "engineType", required = false) String engineType,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "pageNo", required = false) Integer pageNo,
            @RequestParam(value = "pageSize", defaultValue = "20") int pageSize,
            HttpServletRequest request) {
        int effectivePage = pageNo == null ? page : pageNo;
        return ApiResponse.ok(stressTaskService.listTasks(status, engineType, effectivePage, pageSize),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/tasks/{taskId}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> taskDetail(
            @PathVariable("taskId") String taskId,
            HttpServletRequest request) {
        return ApiResponse.ok(stressTaskService.getTaskDetail(taskId),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/tasks/{taskId}/cancel")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<AsyncReceipt> cancelTask(
            @PathVariable("taskId") String taskId,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(stressTaskService.cancelTask(taskId, operator),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/factor-calc/simulate")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> simulate(
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        return ApiResponse.ok(riskFactorCalcService.simulate(body),
                traceId(request), request.getRequestURI());
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
