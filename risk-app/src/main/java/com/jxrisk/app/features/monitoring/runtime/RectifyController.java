package com.jxrisk.app.features.monitoring.runtime;

import com.jxrisk.app.platform.auth.CurrentUserContext;
import com.jxrisk.ext.api.ApiResponse;
import com.jxrisk.ext.api.PageResult;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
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
 * Rectification management endpoints under {@code /api/v1/monitoring/runtime}.
 */
@RestController
@RequestMapping("/api/v1/monitoring/runtime")
@ConditionalOnProperty(name = "features.monitoring.enabled", havingValue = "true", matchIfMissing = true)
public class RectifyController {

    private final RectifyService rectifyService;

    public RectifyController(RectifyService rectifyService) {
        this.rectifyService = rectifyService;
    }

    @GetMapping("/rectifications")
    public ApiResponse<PageResult<Map<String, Object>>> list(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "pageNo", required = false) Integer pageNo,
            @RequestParam(value = "pageSize", defaultValue = "20") int pageSize,
            HttpServletRequest request) {
        int effectivePage = pageNo == null ? page : pageNo;
        return ApiResponse.ok(rectifyService.list(keyword, effectivePage, pageSize),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/rectifications/{seqNo}")
    public ApiResponse<Map<String, Object>> detail(@PathVariable("seqNo") String seqNo,
                                                   HttpServletRequest request) {
        return ApiResponse.ok(rectifyService.get(seqNo),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/rectifications")
    public ApiResponse<Map<String, Object>> create(
            @RequestBody RectifyService.RectifyRequest body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(rectifyService.create(body, operator),
                traceId(request), request.getRequestURI());
    }

    @PutMapping("/rectifications/{seqNo}")
    public ApiResponse<Map<String, Object>> update(
            @PathVariable("seqNo") String seqNo,
            @RequestBody RectifyService.RectifyRequest body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(rectifyService.update(seqNo, body, operator),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/rectifications/{seqNo}/details")
    public ApiResponse<Map<String, Object>> addDetail(
            @PathVariable("seqNo") String seqNo,
            @RequestBody RectifyService.RectifyDetailRequest body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(rectifyService.addDetail(seqNo, body, operator),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/reminds")
    public ApiResponse<List<Map<String, Object>>> reminds(
            @RequestParam(value = "eventStatus", required = false) String eventStatus,
            @RequestParam(value = "remindUser", required = false) String remindUser,
            @RequestParam(value = "remindDept", required = false) String remindDept,
            @RequestParam(value = "keyword", required = false) String keyword,
            HttpServletRequest request) {
        return ApiResponse.ok(rectifyService.listReminds(eventStatus, remindUser, remindDept, keyword),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/reminds")
    public ApiResponse<Map<String, Object>> createRemind(
            @RequestBody RectifyService.RemindRequest body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(rectifyService.createRemind(body, operator),
                traceId(request), request.getRequestURI());
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
