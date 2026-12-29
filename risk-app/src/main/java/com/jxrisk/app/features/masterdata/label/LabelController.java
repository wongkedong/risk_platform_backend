package com.jxrisk.app.features.masterdata.label;

import com.jxrisk.app.platform.auth.CurrentUserContext;
import com.jxrisk.ext.api.ApiResponse;
import com.jxrisk.ext.api.PageResult;
import com.jxrisk.ext.api.masterdata.LabelView;
import jakarta.servlet.http.HttpServletRequest;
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
 * Label system endpoints under {@code /api/v1/md/labels}.
 */
@RestController
@RequestMapping("/api/v1/md/labels")
public class LabelController {

    private final LabelService labelService;

    public LabelController(LabelService labelService) {
        this.labelService = labelService;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:label:view')")
    public ApiResponse<PageResult<LabelView>> list(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "pageNo", required = false) Integer pageNo,
            @RequestParam(value = "pageSize", defaultValue = "20") int pageSize,
            HttpServletRequest request) {
        int effectivePage = pageNo == null ? page : pageNo;
        return ApiResponse.ok(labelService.pageLabels(keyword, effectivePage, pageSize),
                traceId(request), request.getRequestURI());
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:label:write')")
    public ApiResponse<LabelView> create(@RequestBody LabelService.LabelRequest body,
                                         HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(labelService.createLabel(body, operator),
                traceId(request), request.getRequestURI());
    }

    @PutMapping("/{labelId}")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:label:write')")
    public ApiResponse<LabelView> update(@PathVariable("labelId") String labelId,
                                         @RequestBody LabelService.LabelRequest body,
                                         HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(labelService.updateLabel(labelId, body, operator),
                traceId(request), request.getRequestURI());
    }

    @DeleteMapping("/{labelId}")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:label:write')")
    public ApiResponse<Map<String, Object>> delete(@PathVariable("labelId") String labelId,
                                                   HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(labelService.deleteLabel(labelId, operator),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/batch-assign")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:label:write')")
    public ApiResponse<List<LabelView>> batchAssign(@RequestBody LabelService.BatchAssignRequest body,
                                                    HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(labelService.batchAssign(body, operator),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/{labelId}/attributes")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:label:view')")
    public ApiResponse<LabelService.LabelAttributesView> attributes(
            @PathVariable("labelId") String labelId,
            @RequestParam(value = "busType", required = false) String busType,
            HttpServletRequest request) {
        return ApiResponse.ok(labelService.getLabelAttributes(labelId, busType),
                traceId(request), request.getRequestURI());
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
