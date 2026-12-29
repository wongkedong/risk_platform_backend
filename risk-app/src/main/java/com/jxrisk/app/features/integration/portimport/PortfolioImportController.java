package com.jxrisk.app.features.integration.portimport;

import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.app.platform.auth.CurrentUserContext;
import com.jxrisk.ext.api.ApiResponse;
import com.jxrisk.ext.api.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/**
 * Product basic information import endpoints under {@code /api/v1/integration/portfolios}.
 * Template download requires authentication (no longer on the legacy anonymous whitelist).
 */
@RestController
@RequestMapping("/api/v1/integration/portfolios")
@ConditionalOnProperty(name = "features.integration.enabled", havingValue = "true", matchIfMissing = true)
public class PortfolioImportController {

    private static final MediaType XLSX_MEDIA_TYPE = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
    private static final String IMPORT_VALIDATION_CODE = "65001";
    private static final String IMPORT_VALIDATION_MESSAGE = "导入数据校验失败";

    private final PortfolioImportService importService;

    public PortfolioImportController(PortfolioImportService importService) {
        this.importService = importService;
    }

    @GetMapping("/import-template")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<byte[]> importTemplate(HttpServletRequest request) {
        byte[] bytes = importService.buildTemplate();
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(XLSX_MEDIA_TYPE);
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("产品基本信息导入模板.xlsx", StandardCharsets.UTF_8)
                .build());
        headers.setContentLength(bytes.length);
        return new ResponseEntity<>(bytes, headers, HttpStatus.OK);
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('integration:import') or hasAuthority('md:portfolio:write')")
    public ResponseEntity<ApiResponse<PortfolioImportService.ImportResult>> importPortfolios(
            @RequestParam("file") MultipartFile file,
            HttpServletRequest request) {
        if (file == null || file.isEmpty()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "上传文件不能为空");
        }
        String operator = CurrentUserContext.currentUserId();
        PortfolioImportService.ImportResult result;
        try {
            result = importService.importPortfolios(file.getInputStream(),
                    file.getOriginalFilename(), file.getSize(), operator);
        } catch (IOException ex) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "读取上传文件失败: " + ex.getMessage());
        }
        String traceId = traceId(request);
        if (result.hasErrors()) {
            List<ApiResponse.ErrorDetail> details = result.errors().stream()
                    .map(error -> new ApiResponse.ErrorDetail(
                            error.field(),
                            "第" + error.rowNo() + "行: " + error.reason(),
                            false))
                    .toList();
            ApiResponse<PortfolioImportService.ImportResult> body = new ApiResponse<>(
                    IMPORT_VALIDATION_CODE,
                    IMPORT_VALIDATION_MESSAGE,
                    result, traceId, null, request.getRequestURI(), details);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
        }
        return ResponseEntity.ok(ApiResponse.ok(result, traceId, request.getRequestURI()));
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
