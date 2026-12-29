package com.jxrisk.app.features.integration.export;

import com.jxdatamid.spi.model.AsyncReceipt;
import com.jxrisk.app.platform.auth.CurrentUserContext;
import com.jxrisk.ext.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

/**
 * Unified asynchronous export endpoints under {@code /api/v1/integration/exports}.
 */
@RestController
@RequestMapping("/api/v1/integration/exports")
@ConditionalOnProperty(name = "features.integration.enabled", havingValue = "true", matchIfMissing = true)
public class UnifiedExportController {

    private final UnifiedExportService exportService;

    public UnifiedExportController(UnifiedExportService exportService) {
        this.exportService = exportService;
    }

    @PostMapping("/py")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('integration:export')")
    public ApiResponse<AsyncReceipt> submitPyExport(
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(exportService.submitPyExport(body, operator),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/itb")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('integration:export')")
    public ApiResponse<AsyncReceipt> submitItbExport(
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(exportService.submitItbExport(body, operator),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/{taskId}/download")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<byte[]> download(@PathVariable("taskId") String taskId,
                                           HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        UnifiedExportService.ExportDownload download =
                exportService.downloadExportFile(taskId, operator);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(download.contentType()));
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename(download.fileName(), StandardCharsets.UTF_8)
                .build());
        headers.setContentLength(download.content().length);
        return new ResponseEntity<>(download.content(), headers, HttpStatus.OK);
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
