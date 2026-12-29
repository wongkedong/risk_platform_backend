package com.jxrisk.app.features.monitoring.runtime;

import com.jxrisk.ext.api.ApiResponse;
import com.jxrisk.ext.api.PageResult;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Read-only monitoring log endpoints under {@code /api/v1/monitoring/runtime/logs}.
 */
@RestController
@RequestMapping("/api/v1/monitoring/runtime/logs")
@ConditionalOnProperty(name = "features.monitoring.enabled", havingValue = "true", matchIfMissing = true)
public class MonitorLogController {

    private final MonitorLogRepository monitorLogRepository;

    public MonitorLogController(MonitorLogRepository monitorLogRepository) {
        this.monitorLogRepository = monitorLogRepository;
    }

    @GetMapping
    public ApiResponse<PageResult<MonitorLogRepository.LogRow>> list(
            @RequestParam(value = "logDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate logDate,
            @RequestParam(value = "startDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "logLvl", required = false) String logLvl,
            @RequestParam(value = "level", required = false) String level,
            @RequestParam(value = "portfolioId", required = false) String portfolioId,
            @RequestParam(value = "indId", required = false) String indId,
            @RequestParam(value = "functionId", required = false) String functionId,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "pageNo", required = false) Integer pageNo,
            @RequestParam(value = "pageSize", defaultValue = "20") int pageSize,
            HttpServletRequest request) {
        String effectiveLevel = logLvl == null || logLvl.isBlank() ? level : logLvl;
        MonitorLogRepository.LogFilter filter = new MonitorLogRepository.LogFilter(
                logDate, startDate, endDate, effectiveLevel, portfolioId, indId, functionId, keyword);
        int effectivePage = pageNo == null ? page : pageNo;
        int safePage = Math.max(1, effectivePage);
        int safeSize = Math.max(1, Math.min(500, pageSize));
        long total = monitorLogRepository.count(filter);
        List<MonitorLogRepository.LogRow> items =
                monitorLogRepository.findPage(filter, (safePage - 1) * safeSize, safeSize);
        return ApiResponse.ok(PageResult.of(items, total, safePage, safeSize),
                traceId(request), request.getRequestURI());
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
