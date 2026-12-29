package com.jxrisk.app.features.integration.riskinbound;

import com.jxrisk.ext.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Signed inbound adapter for {@code /interf/risk/**}. Every request must pass
 * {@link ApiSignatureVerifier} (X-Api-Key + X-Timestamp + X-Signature, HMAC-SHA256,
 * ±5 minute replay window) before entering business handling.
 */
@RestController
@RequestMapping("/interf/risk")
@ConditionalOnProperty(name = "features.integration.enabled", havingValue = "true", matchIfMissing = true)
public class RiskInboundController {

    private static final String HEADER_API_KEY = "X-Api-Key";
    private static final String HEADER_TIMESTAMP = "X-Timestamp";
    private static final String HEADER_SIGNATURE = "X-Signature";

    private final ApiSignatureVerifier signatureVerifier;

    public RiskInboundController(ApiSignatureVerifier signatureVerifier) {
        this.signatureVerifier = signatureVerifier;
    }

    @RequestMapping(value = {"", "/", "/**"})
    public ApiResponse<Map<String, Object>> inbound(
            @RequestBody(required = false) String rawBody,
            HttpServletRequest request) {
        signatureVerifier.verify(
                request.getHeader(HEADER_API_KEY),
                request.getHeader(HEADER_TIMESTAMP),
                request.getHeader(HEADER_SIGNATURE),
                rawBody);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("received", true);
        data.put("path", request.getRequestURI());
        data.put("method", request.getMethod());
        data.put("apiKey", request.getHeader(HEADER_API_KEY));
        data.put("payloadLength", rawBody == null ? 0 : rawBody.length());
        return ApiResponse.ok(data, traceId(request), request.getRequestURI());
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
