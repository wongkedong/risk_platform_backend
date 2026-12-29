package com.jxrisk.app.features.masterdata.asset;

import com.jxrisk.app.platform.auth.CurrentUserContext;
import com.jxrisk.ext.api.ApiResponse;
import com.jxrisk.ext.api.PageResult;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.format.annotation.DateTimeFormat;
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

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Asset master-data endpoints under {@code /api/v1/md/assets}.
 */
@RestController
@RequestMapping("/api/v1/md/assets")
public class AssetController {

    private final AssetService assetService;

    public AssetController(AssetService assetService) {
        this.assetService = assetService;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:asset:view')")
    public ApiResponse<PageResult<AssetService.AssetView>> list(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "pageNo", required = false) Integer pageNo,
            @RequestParam(value = "pageSize", defaultValue = "20") int pageSize,
            HttpServletRequest request) {
        int effectivePage = pageNo == null ? page : pageNo;
        return ApiResponse.ok(assetService.pageAssets(keyword, effectivePage, pageSize),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/{secId}")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:asset:view')")
    public ApiResponse<AssetService.AssetView> detail(
            @PathVariable("secId") String secId,
            @RequestParam(value = "bizDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate bizDate,
            HttpServletRequest request) {
        return ApiResponse.ok(assetService.getAsset(secId, bizDate),
                traceId(request), request.getRequestURI());
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:asset:write')")
    public ApiResponse<AssetService.AssetView> create(@RequestBody AssetService.AssetRequest body,
                                                      HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(assetService.createAsset(body, operator),
                traceId(request), request.getRequestURI());
    }

    @PutMapping("/{secId}")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:asset:write')")
    public ApiResponse<AssetService.AssetView> update(@PathVariable("secId") String secId,
                                                      @RequestBody AssetService.AssetRequest body,
                                                      HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(assetService.updateAsset(secId, body, operator),
                traceId(request), request.getRequestURI());
    }

    @DeleteMapping("/{secId}")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:asset:write')")
    public ApiResponse<Map<String, Object>> delete(
            @PathVariable("secId") String secId,
            @RequestParam(value = "bizDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate bizDate,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(assetService.deleteAsset(secId, bizDate, operator),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/{secId}/redemptions")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:asset:view')")
    public ApiResponse<List<AssetRedemptionRepository.RedemptionRow>> redemptions(
            @PathVariable("secId") String secId,
            HttpServletRequest request) {
        return ApiResponse.ok(assetService.listRedemptions(secId),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/{secId}/redemptions")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:asset:write')")
    public ApiResponse<List<AssetRedemptionRepository.RedemptionRow>> addRedemption(
            @PathVariable("secId") String secId,
            @RequestBody AssetService.RedemptionRequest body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(assetService.addRedemption(secId, body, operator),
                traceId(request), request.getRequestURI());
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
