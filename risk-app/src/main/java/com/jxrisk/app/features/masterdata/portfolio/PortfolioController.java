package com.jxrisk.app.features.masterdata.portfolio;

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
 * Portfolio master-data endpoints under {@code /api/v1/md/portfolios}.
 */
@RestController
@RequestMapping("/api/v1/md/portfolios")
public class PortfolioController {

    private final PortfolioService portfolioService;

    public PortfolioController(PortfolioService portfolioService) {
        this.portfolioService = portfolioService;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:portfolio:view')")
    public ApiResponse<PageResult<PortfolioService.PortfolioView>> list(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "bizDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate bizDate,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "pageNo", required = false) Integer pageNo,
            @RequestParam(value = "pageSize", defaultValue = "20") int pageSize,
            HttpServletRequest request) {
        int effectivePage = pageNo == null ? page : pageNo;
        return ApiResponse.ok(portfolioService.pagePortfolios(keyword, bizDate, effectivePage, pageSize),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/options")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:portfolio:view')")
    public ApiResponse<List<PortfolioRepository.PortfolioOption>> options(HttpServletRequest request) {
        return ApiResponse.ok(portfolioService.listOptions(), traceId(request), request.getRequestURI());
    }

    @GetMapping("/{portId}")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:portfolio:view')")
    public ApiResponse<PortfolioService.PortfolioView> detail(
            @PathVariable("portId") String portId,
            @RequestParam(value = "bizDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate bizDate,
            HttpServletRequest request) {
        return ApiResponse.ok(portfolioService.getPortfolio(portId, bizDate),
                traceId(request), request.getRequestURI());
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:portfolio:write')")
    public ApiResponse<PortfolioService.PortfolioView> create(
            @RequestBody PortfolioService.PortfolioRequest body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(portfolioService.createPortfolio(body, operator),
                traceId(request), request.getRequestURI());
    }

    @PutMapping("/{portId}")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:portfolio:write')")
    public ApiResponse<PortfolioService.PortfolioView> update(
            @PathVariable("portId") String portId,
            @RequestBody PortfolioService.PortfolioRequest body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(portfolioService.updatePortfolio(portId, body, operator),
                traceId(request), request.getRequestURI());
    }

    @DeleteMapping("/{portId}")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:portfolio:write')")
    public ApiResponse<Map<String, Object>> delete(
            @PathVariable("portId") String portId,
            @RequestParam(value = "bizDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate bizDate,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(portfolioService.deletePortfolio(portId, bizDate, operator),
                traceId(request), request.getRequestURI());
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
