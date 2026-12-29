package com.jxrisk.app.features.fivelevel;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxrisk.app.platform.auth.CurrentUserContext;
import com.jxrisk.app.platform.dict.UnifiedDictRepository;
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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Five-level classification endpoints under {@code /api/v1/fivelevel}.
 */
@RestController
@RequestMapping("/api/v1/fivelevel")
@ConditionalOnProperty(name = "features.fivelevel.enabled", havingValue = "true", matchIfMissing = true)
public class FiveLevelController {

    private final FiveLevelService fiveLevelService;
    private final ObjectMapper objectMapper;

    public FiveLevelController(FiveLevelService fiveLevelService, ObjectMapper objectMapper) {
        this.fiveLevelService = fiveLevelService;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/classifications")
    public ApiResponse<PageResult<Map<String, Object>>> classifications(
            @RequestParam(value = "secId", required = false) String secId,
            @RequestParam(value = "fundSource", required = false) String fundSource,
            @RequestParam(value = "fundSorce", required = false) String fundSorce,
            @RequestParam(value = "acctType", required = false) String acctType,
            @RequestParam(value = "assetManDept", required = false) String assetManDept,
            @RequestParam(value = "periodReviewRes", required = false) String periodReviewRes,
            @RequestParam(value = "typeStatus", required = false) String typeStatus,
            @RequestParam(value = "batchDate", required = false) String batchDate,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "pageNo", required = false) Integer pageNo,
            @RequestParam(value = "pageSize", defaultValue = "20") int pageSize,
            HttpServletRequest request) {
        String effectiveFundSource = fundSource == null || fundSource.isBlank() ? fundSorce : fundSource;
        FiveLevelRepository.ClassifyFilter filter = new FiveLevelRepository.ClassifyFilter(
                secId, effectiveFundSource, acctType, assetManDept,
                periodReviewRes, typeStatus, batchDate);
        int effectivePage = pageNo == null ? page : pageNo;
        return ApiResponse.ok(fiveLevelService.listClassifications(filter, effectivePage, pageSize),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/classifications/{secId}/confirm")
    public ApiResponse<Map<String, Object>> confirm(
            @PathVariable("secId") String secId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(fiveLevelService.confirm(secId, body, operator),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/classifications/batch-confirm")
    public ApiResponse<Map<String, Object>> batchConfirm(
            @RequestBody JsonNode body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        List<Map<String, Object>> items = new ArrayList<>();
        String batchDate = null;
        if (body != null && body.isArray()) {
            addItems(body, items);
        } else if (body != null && body.isObject()) {
            batchDate = body.hasNonNull("batchDate") ? body.get("batchDate").asText() : null;
            JsonNode node = body.get("items");
            if (node != null && node.isArray()) {
                addItems(node, items);
            } else if (body.has("secId")) {
                items.add(objectMapper.convertValue(body, Map.class));
            }
        }
        return ApiResponse.ok(fiveLevelService.batchConfirm(items, batchDate, operator),
                traceId(request), request.getRequestURI());
    }

    private void addItems(JsonNode arrayNode, List<Map<String, Object>> items) {
        for (JsonNode node : arrayNode) {
            Map<String, Object> item = objectMapper.convertValue(node, Map.class);
            items.add(new LinkedHashMap<>(item));
        }
    }

    @GetMapping("/classifications/history")
    public ApiResponse<List<Map<String, Object>>> history(
            @RequestParam(value = "secId", required = false) String secId,
            @RequestParam(value = "fundSource", required = false) String fundSource,
            @RequestParam(value = "fundSorce", required = false) String fundSorce,
            @RequestParam(value = "acctType", required = false) String acctType,
            @RequestParam(value = "assetManDept", required = false) String assetManDept,
            @RequestParam(value = "batchDate", required = false) String batchDate,
            HttpServletRequest request) {
        String effectiveFundSource = fundSource == null || fundSource.isBlank() ? fundSorce : fundSource;
        FiveLevelRepository.HistoryFilter filter = new FiveLevelRepository.HistoryFilter(
                secId, effectiveFundSource, acctType, assetManDept, batchDate);
        return ApiResponse.ok(fiveLevelService.history(filter),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/logs")
    public ApiResponse<List<Map<String, Object>>> logs(
            @RequestParam(value = "secId", required = false) String secId,
            @RequestParam(value = "warnLevel", required = false) String warnLevel,
            @RequestParam(value = "startDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            HttpServletRequest request) {
        FiveLevelRepository.RiskLogFilter filter =
                new FiveLevelRepository.RiskLogFilter(secId, warnLevel, startDate, endDate);
        return ApiResponse.ok(fiveLevelService.logs(filter),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/logs")
    public ApiResponse<Map<String, Object>> saveLog(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(fiveLevelService.saveRiskLog(body, operator),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/exports")
    public ApiResponse<Map<String, Object>> export(
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(fiveLevelService.submitExport(body, operator),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/dicts")
    public ApiResponse<List<UnifiedDictRepository.DictItem>> dict(
            @RequestParam(value = "source", defaultValue = "upms") String source,
            @RequestParam("code") String code,
            HttpServletRequest request) {
        return ApiResponse.ok(fiveLevelService.getDict(source, code),
                traceId(request), request.getRequestURI());
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
