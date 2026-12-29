package com.jxrisk.app.acl.api;

import com.jxrisk.app.acl.callback.AclBatchCallbackService;
import com.jxrisk.ext.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

/**
 * Internal batch callback endpoint receiving signed batch completion events.
 */
@RestController
@RequestMapping("/internal/acl")
public class AclBatchCallbackController {

    private static final String HEADER_SIGNATURE = "X-Acl-Signature";
    private static final String HEADER_TIMESTAMP = "X-Acl-Timestamp";

    private final AclBatchCallbackService callbackService;

    public AclBatchCallbackController(AclBatchCallbackService callbackService) {
        this.callbackService = callbackService;
    }

    @PostMapping("/batch-callback")
    public ApiResponse<Map<String, Object>> batchCallback(
            @RequestBody(required = false) String rawBody,
            @RequestHeader(value = HEADER_TIMESTAMP, required = false) String timestamp,
            @RequestHeader(value = HEADER_SIGNATURE, required = false) String signature,
            HttpServletRequest request) {
        Map<String, Object> result = callbackService.handleCallback(rawBody, timestamp, signature);
        String traceId = request.getHeader("X-Trace-Id");
        return ApiResponse.ok(result,
                traceId == null || traceId.isBlank()
                        ? UUID.randomUUID().toString().replace("-", "") : traceId,
                request.getRequestURI());
    }
}
