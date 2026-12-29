package com.jxrisk.app.features.threelist;

import com.jxrisk.app.platform.auth.CurrentUserContext;
import com.jxrisk.ext.api.ApiResponse;
import com.jxrisk.ext.api.PageResult;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Three-list endpoints under {@code /api/v1/threelist}.
 */
@RestController
@RequestMapping("/api/v1/threelist")
@ConditionalOnProperty(name = "features.threelist.enabled", havingValue = "true", matchIfMissing = true)
public class ThreeListController {

    private final ThreeListService threeListService;

    public ThreeListController(ThreeListService threeListService) {
        this.threeListService = threeListService;
    }

    @GetMapping("/summary")
    public ApiResponse<PageResult<Map<String, Object>>> summary(
            @RequestParam(value = "customerId", required = false) String customerId,
            @RequestParam(value = "batch", required = false) String batch,
            @RequestParam(value = "batchDate", required = false) String batchDate,
            @RequestParam(value = "riskLevel", required = false) String riskLevel,
            @RequestParam(value = "custerName", required = false) String custerName,
            @RequestParam(value = "customerName", required = false) String customerName,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "isSubmit", required = false) String isSubmit,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "pageNo", required = false) Integer pageNo,
            @RequestParam(value = "pageSize", defaultValue = "20") int pageSize,
            HttpServletRequest request) {
        String effectiveName = custerName == null || custerName.isBlank() ? customerName : custerName;
        String effectiveBatch = batch == null || batch.isBlank() ? batchDate : batch;
        ThreeListRepository.SummaryFilter filter = new ThreeListRepository.SummaryFilter(
                customerId, ThreeListService.parseDateLenient(effectiveBatch), riskLevel,
                effectiveName, keyword, isSubmit);
        int effectivePage = pageNo == null ? page : pageNo;
        return ApiResponse.ok(threeListService.listSummaries(filter, effectivePage, pageSize),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/summary")
    public ApiResponse<Map<String, Object>> saveSummary(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(threeListService.saveSummary(body, operator),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/items")
    public ApiResponse<PageResult<Map<String, Object>>> items(
            @RequestParam(value = "customerId", required = false) String customerId,
            @RequestParam(value = "secId", required = false) String secId,
            @RequestParam(value = "batch", required = false) String batch,
            @RequestParam(value = "batchDate", required = false) String batchDate,
            @RequestParam(value = "marketId", required = false) String marketId,
            @RequestParam(value = "riskClass", required = false) String riskClass,
            @RequestParam(value = "custerName", required = false) String custerName,
            @RequestParam(value = "customerName", required = false) String customerName,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "isSubmit", required = false) String isSubmit,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "pageNo", required = false) Integer pageNo,
            @RequestParam(value = "pageSize", defaultValue = "20") int pageSize,
            HttpServletRequest request) {
        String effectiveName = custerName == null || custerName.isBlank() ? customerName : custerName;
        String effectiveBatch = batch == null || batch.isBlank() ? batchDate : batch;
        ThreeListRepository.ItemFilter filter = new ThreeListRepository.ItemFilter(
                customerId, secId, ThreeListService.parseDateLenient(effectiveBatch), marketId,
                riskClass, effectiveName, keyword, isSubmit);
        int effectivePage = pageNo == null ? page : pageNo;
        return ApiResponse.ok(threeListService.listItems(filter, effectivePage, pageSize),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/items")
    public ApiResponse<Map<String, Object>> saveItem(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(threeListService.saveItem(body, operator),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/batches")
    public ApiResponse<List<Map<String, Object>>> batches(
            @RequestParam(value = "isValid", required = false) String isValid,
            @RequestParam(value = "batch", required = false) String batch,
            HttpServletRequest request) {
        return ApiResponse.ok(threeListService.listBatches(isValid, batch),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/batches")
    public ApiResponse<Map<String, Object>> createBatch(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(threeListService.createBatch(body, operator),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/batches/{batchId}/activate")
    public ApiResponse<Map<String, Object>> activateBatch(
            @PathVariable("batchId") String batchId,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(threeListService.activateBatch(batchId, operator),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/department-leads")
    public ApiResponse<List<Map<String, Object>>> departmentLeads(
            @RequestParam(value = "deptId", required = false) String deptId,
            @RequestParam(value = "keyword", required = false) String keyword,
            HttpServletRequest request) {
        return ApiResponse.ok(threeListService.listDepartmentLeads(deptId, keyword),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/department-leads")
    public ApiResponse<Map<String, Object>> saveDepartmentLead(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(threeListService.saveDepartmentLead(body, operator),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/risk-logs")
    public ApiResponse<List<Map<String, Object>>> riskLogs(
            @RequestParam(value = "secId", required = false) String secId,
            @RequestParam(value = "customerId", required = false) String customerId,
            @RequestParam(value = "riskType", required = false) String riskType,
            @RequestParam(value = "warnLevel", required = false) String warnLevel,
            @RequestParam(value = "startDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            HttpServletRequest request) {
        ThreeListRepository.RiskLogFilter filter = new ThreeListRepository.RiskLogFilter(
                secId, customerId, riskType, warnLevel, startDate, endDate);
        return ApiResponse.ok(threeListService.listRiskLogs(filter),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/risk-logs")
    public ApiResponse<Map<String, Object>> saveRiskLog(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(threeListService.saveRiskLog(body, operator),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/exports")
    public ApiResponse<Map<String, Object>> export(
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(threeListService.submitExport(body, operator),
                traceId(request), request.getRequestURI());
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
