package com.jxrisk.app.features.masterdata.config;

import com.jxrisk.app.platform.auth.CurrentUserContext;
import com.jxrisk.ext.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Benchmark scheme endpoints under {@code /api/v1/md/benchmarks}.
 */
@RestController
@RequestMapping("/api/v1/md/benchmarks")
public class BenchmarkController {

    private final BenchmarkService benchmarkService;

    public BenchmarkController(BenchmarkService benchmarkService) {
        this.benchmarkService = benchmarkService;
    }

    @GetMapping("/schemes")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:benchmark:view')")
    public ApiResponse<List<BenchmarkService.SchemeView>> schemes(
            @RequestParam(value = "keyword", required = false) String keyword,
            HttpServletRequest request) {
        return ApiResponse.ok(benchmarkService.listSchemes(keyword),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/schemes/{seqno}")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:benchmark:view')")
    public ApiResponse<BenchmarkService.SchemeView> scheme(
            @PathVariable("seqno") String seqno,
            HttpServletRequest request) {
        return ApiResponse.ok(benchmarkService.getScheme(seqno),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/schemes")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:benchmark:write')")
    public ApiResponse<BenchmarkService.SchemeView> createScheme(
            @RequestBody BenchmarkService.SchemeRequest body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(benchmarkService.createScheme(body, operator),
                traceId(request), request.getRequestURI());
    }

    @PutMapping("/schemes/{seqno}")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:benchmark:write')")
    public ApiResponse<BenchmarkService.SchemeView> updateScheme(
            @PathVariable("seqno") String seqno,
            @RequestBody BenchmarkService.SchemeRequest body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(benchmarkService.updateScheme(seqno, body, operator),
                traceId(request), request.getRequestURI());
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
