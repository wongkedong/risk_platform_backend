package com.jxrisk.app.datamid.semantic;

import com.jxdatamid.spi.model.AsyncReceipt;
import com.jxrisk.app.platform.auth.CurrentUserContext;
import com.jxrisk.ext.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Declarative semantic view endpoints under {@code /api/v1/datamid/semantic}:
 * metadata CRUD (write permission), unified query and one-click asynchronous export.
 */
@RestController
@RequestMapping("/api/v1/datamid/semantic")
public class SemanticViewController {

    private static final String WRITE_PERMISSION = "hasRole('ADMIN') or hasAuthority('datamid:semantic:write')";

    private final SemanticQueryService semanticQueryService;

    public SemanticViewController(SemanticQueryService semanticQueryService) {
        this.semanticQueryService = semanticQueryService;
    }

    @GetMapping("/views")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<SemanticViewDefinition>> listViews(HttpServletRequest request) {
        return ApiResponse.ok(semanticQueryService.listViews(),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/views/{viewCode}")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<SemanticViewDefinition> getView(@PathVariable("viewCode") String viewCode,
                                                       HttpServletRequest request) {
        return ApiResponse.ok(semanticQueryService.getView(viewCode),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/views")
    @PreAuthorize(WRITE_PERMISSION)
    public ApiResponse<SemanticViewDefinition> createView(
            @RequestBody SemanticViewDefinition body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(semanticQueryService.createView(body, operator),
                traceId(request), request.getRequestURI());
    }

    @PutMapping("/views/{viewCode}")
    @PreAuthorize(WRITE_PERMISSION)
    public ApiResponse<SemanticViewDefinition> updateView(
            @PathVariable("viewCode") String viewCode,
            @RequestBody SemanticViewDefinition body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(semanticQueryService.updateView(viewCode, body, operator),
                traceId(request), request.getRequestURI());
    }

    @DeleteMapping("/views/{viewCode}")
    @PreAuthorize(WRITE_PERMISSION)
    public ApiResponse<Map<String, Object>> deleteView(@PathVariable("viewCode") String viewCode,
                                                       HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        boolean deleted = semanticQueryService.deleteView(viewCode, operator);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("viewCode", viewCode);
        result.put("deleted", deleted);
        return ApiResponse.ok(result, traceId(request), request.getRequestURI());
    }

    @PostMapping("/views/{viewCode}/query")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<SemanticQueryService.SemanticQueryResult> query(
            @PathVariable("viewCode") String viewCode,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        return ApiResponse.ok(semanticQueryService.query(viewCode, body),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/views/{viewCode}/export")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<AsyncReceipt> export(
            @PathVariable("viewCode") String viewCode,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(semanticQueryService.exportView(viewCode, body, operator),
                traceId(request), request.getRequestURI());
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
