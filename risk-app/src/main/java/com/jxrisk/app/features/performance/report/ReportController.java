package com.jxrisk.app.features.performance.report;

import com.jxdatamid.spi.model.AsyncReceipt;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Portfolio report endpoints under {@code /api/v1/performance/reports}: panels,
 * historical report snapshots (with ClickHouse compliance info), cards, comments,
 * form columns, custom templates, collections, product-kind index configuration and
 * asynchronous export. Operator identity always comes from {@link CurrentUserContext}.
 */
@RestController
@RequestMapping("/api/v1/performance/reports")
@ConditionalOnProperty(name = "features.performance.enabled", havingValue = "true", matchIfMissing = true)
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    // ------------------------------------------------------------------ panels

    @GetMapping("/panels")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<Map<String, Object>>> listPanels(
            @RequestParam(value = "panelType", required = false) String panelType,
            @RequestParam(value = "panelClassify", required = false) String panelClassify,
            @RequestParam(value = "classify", required = false) String classify,
            @RequestParam(value = "relateId", required = false) String relateId,
            @RequestParam(value = "keyword", required = false) String keyword,
            HttpServletRequest request) {
        String effectiveClassify = panelClassify == null || panelClassify.isBlank() ? classify : panelClassify;
        return ApiResponse.ok(reportService.listPanels(panelType, effectiveClassify, relateId, keyword),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/panels/{panelId}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> getPanel(
            @PathVariable("panelId") String panelId,
            HttpServletRequest request) {
        return ApiResponse.ok(reportService.getPanel(panelId),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/panels")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> createPanel(
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        return ApiResponse.ok(reportService.createPanel(body, CurrentUserContext.currentUserId()),
                traceId(request), request.getRequestURI());
    }

    @PutMapping("/panels/{panelId}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> updatePanel(
            @PathVariable("panelId") String panelId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        return ApiResponse.ok(reportService.updatePanel(panelId, body, CurrentUserContext.currentUserId()),
                traceId(request), request.getRequestURI());
    }

    @DeleteMapping("/panels/{panelId}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> deletePanel(
            @PathVariable("panelId") String panelId,
            HttpServletRequest request) {
        return ApiResponse.ok(reportService.deletePanel(panelId, CurrentUserContext.currentUserId()),
                traceId(request), request.getRequestURI());
    }

    // ------------------------------------------------------------------ histories

    @GetMapping("/histories")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<Map<String, Object>>> listHistories(
            @RequestParam(value = "panelId", required = false) String panelId,
            @RequestParam(value = "reportId", required = false) String reportId,
            HttpServletRequest request) {
        return ApiResponse.ok(reportService.listHistories(panelId, reportId),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/histories")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> createHistory(
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        return ApiResponse.ok(reportService.createHistory(body, CurrentUserContext.currentUserId()),
                traceId(request), request.getRequestURI());
    }

    @DeleteMapping("/histories/{reportId}/{panelId}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> deleteHistory(
            @PathVariable("reportId") String reportId,
            @PathVariable("panelId") String panelId,
            HttpServletRequest request) {
        return ApiResponse.ok(reportService.deleteHistory(reportId, panelId,
                        CurrentUserContext.currentUserId()),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/histories/{hisId}/compliance")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<Map<String, Object>>> compliance(
            @PathVariable("hisId") String hisId,
            HttpServletRequest request) {
        return ApiResponse.ok(reportService.compliance(hisId),
                traceId(request), request.getRequestURI());
    }

    // ------------------------------------------------------------------ cards

    @GetMapping("/cards")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<Map<String, Object>>> listCards(
            @RequestParam(value = "cardType1", required = false) String cardType1,
            @RequestParam(value = "keyword", required = false) String keyword,
            HttpServletRequest request) {
        return ApiResponse.ok(reportService.listCards(cardType1, keyword),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/cards/{cardId}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> getCard(
            @PathVariable("cardId") String cardId,
            HttpServletRequest request) {
        return ApiResponse.ok(reportService.getCard(cardId),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/cards")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> createCard(
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        return ApiResponse.ok(reportService.createCard(body, CurrentUserContext.currentUserId()),
                traceId(request), request.getRequestURI());
    }

    @PutMapping("/cards/{cardId}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> updateCard(
            @PathVariable("cardId") String cardId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        return ApiResponse.ok(reportService.updateCard(cardId, body, CurrentUserContext.currentUserId()),
                traceId(request), request.getRequestURI());
    }

    @DeleteMapping("/cards/{cardId}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> deleteCard(
            @PathVariable("cardId") String cardId,
            HttpServletRequest request) {
        return ApiResponse.ok(reportService.deleteCard(cardId, CurrentUserContext.currentUserId()),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/cards/{cardId}/comments")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<Map<String, Object>>> listComments(
            @PathVariable("cardId") String cardId,
            @RequestParam(value = "reportId", required = false) String reportId,
            HttpServletRequest request) {
        return ApiResponse.ok(reportService.listComments(cardId, reportId),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/cards/{cardId}/comments")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> createComment(
            @PathVariable("cardId") String cardId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        return ApiResponse.ok(reportService.createComment(cardId, body,
                        CurrentUserContext.currentUserId()),
                traceId(request), request.getRequestURI());
    }

    @DeleteMapping("/comments/{seqNo}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> deleteComment(
            @PathVariable("seqNo") String seqNo,
            HttpServletRequest request) {
        return ApiResponse.ok(reportService.deleteComment(seqNo, CurrentUserContext.currentUserId()),
                traceId(request), request.getRequestURI());
    }

    // ------------------------------------------------------------------ form cols

    @GetMapping("/form-cols")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<Map<String, Object>>> listFormCols(HttpServletRequest request) {
        return ApiResponse.ok(reportService.listFormCols(), traceId(request), request.getRequestURI());
    }

    @GetMapping("/form-cols/{cardId}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> getFormCols(
            @PathVariable("cardId") String cardId,
            HttpServletRequest request) {
        return ApiResponse.ok(reportService.getFormCols(cardId),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/form-cols")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> createFormCols(
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        return ApiResponse.ok(reportService.createFormCols(body, CurrentUserContext.currentUserId()),
                traceId(request), request.getRequestURI());
    }

    @PutMapping("/form-cols/{cardId}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> updateFormCols(
            @PathVariable("cardId") String cardId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        return ApiResponse.ok(reportService.updateFormCols(cardId, body, CurrentUserContext.currentUserId()),
                traceId(request), request.getRequestURI());
    }

    @DeleteMapping("/form-cols/{cardId}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> deleteFormCols(
            @PathVariable("cardId") String cardId,
            HttpServletRequest request) {
        return ApiResponse.ok(reportService.deleteFormCols(cardId, CurrentUserContext.currentUserId()),
                traceId(request), request.getRequestURI());
    }

    // ------------------------------------------------------------------ templates

    @GetMapping("/templates")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<Map<String, Object>>> listTemplates(
            @RequestParam(value = "templateType", required = false) String templateType,
            HttpServletRequest request) {
        return ApiResponse.ok(reportService.listTemplates(templateType),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/templates")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> createTemplate(
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        return ApiResponse.ok(reportService.createTemplate(body, CurrentUserContext.currentUserId()),
                traceId(request), request.getRequestURI());
    }

    @PutMapping("/templates/{id}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> updateTemplate(
            @PathVariable("id") String id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        return ApiResponse.ok(reportService.updateTemplate(id, body, CurrentUserContext.currentUserId()),
                traceId(request), request.getRequestURI());
    }

    @DeleteMapping("/templates/{id}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> deleteTemplate(
            @PathVariable("id") String id,
            HttpServletRequest request) {
        return ApiResponse.ok(reportService.deleteTemplate(id, CurrentUserContext.currentUserId()),
                traceId(request), request.getRequestURI());
    }

    // ------------------------------------------------------------------ collections

    @GetMapping("/collections")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<Map<String, Object>>> listCollections(
            @RequestParam(value = "panelId", required = false) String panelId,
            @RequestParam(value = "tmCreater", required = false) String tmCreater,
            HttpServletRequest request) {
        return ApiResponse.ok(reportService.listCollections(panelId, tmCreater),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/collections")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> createCollection(
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        return ApiResponse.ok(reportService.createCollection(body, CurrentUserContext.currentUserId()),
                traceId(request), request.getRequestURI());
    }

    @DeleteMapping("/collections/{id}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> deleteCollection(
            @PathVariable("id") String id,
            HttpServletRequest request) {
        return ApiResponse.ok(reportService.deleteCollection(id, null, CurrentUserContext.currentUserId()),
                traceId(request), request.getRequestURI());
    }

    @DeleteMapping("/collections")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> deleteCollectionByParam(
            @RequestParam(value = "id", required = false) String id,
            @RequestParam(value = "panelId", required = false) String panelId,
            HttpServletRequest request) {
        return ApiResponse.ok(reportService.deleteCollection(id, panelId, CurrentUserContext.currentUserId()),
                traceId(request), request.getRequestURI());
    }

    // ------------------------------------------------------------------ kind config

    @GetMapping("/kind-configs")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<Map<String, Object>>> listKindConfigs(HttpServletRequest request) {
        return ApiResponse.ok(reportService.listKindConfigs(), traceId(request), request.getRequestURI());
    }

    @GetMapping("/kind-configs/{prodKindId}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> getKindConfig(
            @PathVariable("prodKindId") String prodKindId,
            HttpServletRequest request) {
        return ApiResponse.ok(reportService.getKindConfig(prodKindId),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/kind-configs")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> createKindConfig(
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        return ApiResponse.ok(reportService.createKindConfig(body, CurrentUserContext.currentUserId()),
                traceId(request), request.getRequestURI());
    }

    @PutMapping("/kind-configs/{prodKindId}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> updateKindConfig(
            @PathVariable("prodKindId") String prodKindId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        return ApiResponse.ok(reportService.updateKindConfig(prodKindId, body,
                        CurrentUserContext.currentUserId()),
                traceId(request), request.getRequestURI());
    }

    @DeleteMapping("/kind-configs/{prodKindId}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<Map<String, Object>> deleteKindConfig(
            @PathVariable("prodKindId") String prodKindId,
            HttpServletRequest request) {
        return ApiResponse.ok(reportService.deleteKindConfig(prodKindId, CurrentUserContext.currentUserId()),
                traceId(request), request.getRequestURI());
    }

    // ------------------------------------------------------------------ export

    @PostMapping("/exports")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<AsyncReceipt> export(
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        return ApiResponse.ok(reportService.export(body, CurrentUserContext.currentUserId()),
                traceId(request), request.getRequestURI());
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
