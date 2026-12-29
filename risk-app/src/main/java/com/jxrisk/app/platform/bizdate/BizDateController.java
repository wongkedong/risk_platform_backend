package com.jxrisk.app.platform.bizdate;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ApiResponse;
import com.jxrisk.ext.api.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Platform business date endpoints.
 */
@RestController
@RequestMapping("/api/v1/platform/biz-date")
public class BizDateController {

    private final BizDateService bizDateService;

    public BizDateController(BizDateService bizDateService) {
        this.bizDateService = bizDateService;
    }

    @GetMapping
    public ApiResponse<BizDateService.BizDateView> current(HttpServletRequest request) {
        return ApiResponse.ok(bizDateService.getBizDate(), traceId(request), request.getRequestURI());
    }

    @PostMapping("/advance")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('platform:bizdate:advance') "
            + "or hasAuthority('platform:bizdate:update')")
    public ApiResponse<BizDateService.BizDateView> advance(
            @RequestBody(required = false) AdvanceRequest body,
            HttpServletRequest request) {
        AdvanceRequest req = body == null ? new AdvanceRequest(null, null, null) : body;
        LocalDate target = req.targetDate() != null ? req.targetDate()
                : (req.bizDate() != null ? req.bizDate() : req.date());
        if (target == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "目标平台日不能为空");
        }
        return ApiResponse.ok(bizDateService.advanceBizDate(target),
                traceId(request), request.getRequestURI());
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record AdvanceRequest(LocalDate targetDate, LocalDate bizDate, LocalDate date) {
    }
}
