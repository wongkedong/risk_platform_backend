package com.jxrisk.app.acl.inbound;

import com.jxrisk.ext.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

/**
 * Inbound legacy facade for the 155 fin notebooks:
 * /dataModel/getModelConfigList, /dataModel/getAllDbConnList, /port/getUserPortList,
 * /export/exportStatusUpdate and its alias /export/pythonExportFinished.
 */
@RestController
public class FinInboundLegacyController {

    private final FinInboundLegacyService legacyService;

    public FinInboundLegacyController(FinInboundLegacyService legacyService) {
        this.legacyService = legacyService;
    }

    @PostMapping("/dataModel/getModelConfigList")
    public Map<String, Object> getModelConfigList(@RequestBody(required = false) Map<String, Object> body) {
        return legacyService.getModelConfigList(body == null ? Map.of() : body);
    }

    @PostMapping("/dataModel/getAllDbConnList")
    public Map<String, Object> getAllDbConnList(@RequestBody(required = false) Map<String, Object> body) {
        return legacyService.getAllDbConnList(body == null ? Map.of() : body);
    }

    @PostMapping("/port/getUserPortList")
    public Map<String, Object> getUserPortList(@RequestBody(required = false) Map<String, Object> body) {
        return legacyService.getUserPortList(body == null ? Map.of() : body);
    }

    @PostMapping({"/export/exportStatusUpdate", "/export/pythonExportFinished"})
    public ApiResponse<Map<String, Object>> exportStatusUpdate(
            @RequestBody(required = false) Map<String, Object> body, HttpServletRequest request) {
        Map<String, Object> result = legacyService.handleExportStatusUpdate(body == null ? Map.of() : body);
        return ApiResponse.ok(result, traceId(request), request.getRequestURI());
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
