package com.jxrisk.app.features.monitoring.runtime;

import com.jxrisk.app.platform.export.StreamExportWriter;
import com.jxrisk.ext.api.ApiResponse;
import com.jxrisk.ext.api.PageResult;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * Risk analysis endpoints under {@code /api/v1/monitoring/runtime/analysis}. Results,
 * details and exports all read ClickHouse through {@link RiskAnalyzeRepository} only.
 */
@RestController
@RequestMapping("/api/v1/monitoring/runtime/analysis")
@ConditionalOnProperty(name = "features.monitoring.enabled", havingValue = "true", matchIfMissing = true)
public class RiskAnalyzeController {

    private static final int EXPORT_MAX_ROWS = 5000;

    private final RiskAnalyzeRepository riskAnalyzeRepository;

    public RiskAnalyzeController(RiskAnalyzeRepository riskAnalyzeRepository) {
        this.riskAnalyzeRepository = riskAnalyzeRepository;
    }

    @GetMapping("/results")
    public ApiResponse<PageResult<RiskAnalyzeRepository.PointRow>> results(
            @RequestParam(value = "portfolioId", required = false) String portfolioId,
            @RequestParam(value = "indId", required = false) String indId,
            @RequestParam(value = "supStat", required = false) String supStat,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "violationLevel", required = false) String violationLevel,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "startDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "pageNo", required = false) Integer pageNo,
            @RequestParam(value = "pageSize", defaultValue = "20") int pageSize,
            HttpServletRequest request) {
        RiskAnalyzeRepository.ResultFilter filter = buildFilter(portfolioId, indId,
                firstNonBlank(supStat, status, violationLevel), keyword, startDate, endDate);
        int effectivePage = pageNo == null ? page : pageNo;
        int safePage = Math.max(1, effectivePage);
        int safeSize = Math.max(1, Math.min(500, pageSize));
        long total = riskAnalyzeRepository.countResults(filter);
        List<RiskAnalyzeRepository.PointRow> items = riskAnalyzeRepository.findResults(
                filter, (safePage - 1) * safeSize, safeSize);
        return ApiResponse.ok(PageResult.of(items, total, safePage, safeSize),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/results/{indId}/details")
    public ApiResponse<List<RiskAnalyzeRepository.DetailRow>> details(
            @PathVariable("indId") String indId,
            @RequestParam(value = "portfolioId", required = false) String portfolioId,
            @RequestParam(value = "assetCode", required = false) String assetCode,
            @RequestParam(value = "supStat", required = false) String supStat,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "startDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            HttpServletRequest request) {
        RiskAnalyzeRepository.DetailFilter filter = new RiskAnalyzeRepository.DetailFilter(
                portfolioId, assetCode, firstNonBlank(supStat, status, null), startDate, endDate);
        return ApiResponse.ok(riskAnalyzeRepository.findDetails(indId, filter),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/results/export")
    public ResponseEntity<byte[]> export(
            @RequestParam(value = "portfolioId", required = false) String portfolioId,
            @RequestParam(value = "indId", required = false) String indId,
            @RequestParam(value = "supStat", required = false) String supStat,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "violationLevel", required = false) String violationLevel,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "startDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "format", defaultValue = "CSV") String format) {
        RiskAnalyzeRepository.ResultFilter filter = buildFilter(portfolioId, indId,
                firstNonBlank(supStat, status, violationLevel), keyword, startDate, endDate);
        List<RiskAnalyzeRepository.PointRow> rows =
                riskAnalyzeRepository.findResults(filter, 0, EXPORT_MAX_ROWS);
        List<String> headers = List.of(
                "portfolioId", "indId", "supDate", "supFrequency", "supVal", "supStat",
                "supUniteStat", "warnCond", "approveCond", "foulCond", "foulDays",
                "mathProcess", "conFoulDays");
        List<List<?>> data = new ArrayList<>();
        for (RiskAnalyzeRepository.PointRow row : rows) {
            data.add(List.of(
                    nullToEmpty(row.portfolioId()),
                    nullToEmpty(row.indId()),
                    row.supDate() == null ? "" : row.supDate().toString(),
                    nullToEmpty(row.supFrequency()),
                    nullToEmpty(row.supVal()),
                    nullToEmpty(row.supStat()),
                    nullToEmpty(row.supUniteStat()),
                    nullToEmpty(row.warnCond()),
                    nullToEmpty(row.approveCond()),
                    nullToEmpty(row.foulCond()),
                    row.foulDays() == null ? "" : row.foulDays(),
                    nullToEmpty(row.mathProcess()),
                    row.conFoulDays() == null ? "" : row.conFoulDays()));
        }
        boolean xlsx = "XLSX".equalsIgnoreCase(format) || "XLS".equalsIgnoreCase(format);
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            if (xlsx) {
                StreamExportWriter.writeXlsx(out, "监控风险分析", headers, data);
            } else {
                StreamExportWriter.writeCsv(out, headers, data, true);
            }
            String fileName = "monitoring-analysis-results." + (xlsx ? "xlsx" : "csv");
            HttpHeaders responseHeaders = new HttpHeaders();
            responseHeaders.setContentType(xlsx
                    ? MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                    : new MediaType("text", "csv", StandardCharsets.UTF_8));
            responseHeaders.setContentDisposition(ContentDisposition.attachment()
                    .filename(fileName, StandardCharsets.UTF_8).build());
            byte[] bytes = out.toByteArray();
            responseHeaders.setContentLength(bytes.length);
            return new ResponseEntity<>(bytes, responseHeaders, HttpStatus.OK);
        } catch (Exception ex) {
            throw new IllegalStateException("风险分析结果导出失败", ex);
        }
    }

    private static RiskAnalyzeRepository.ResultFilter buildFilter(String portfolioId, String indId,
                                                                  String statusText, String keyword,
                                                                  LocalDate startDate, LocalDate endDate) {
        List<String> statuses = new ArrayList<>();
        if (statusText != null && !statusText.isBlank()) {
            for (String part : Arrays.asList(statusText.split(","))) {
                if (!part.isBlank()) {
                    statuses.add(part.trim());
                }
            }
        }
        return new RiskAnalyzeRepository.ResultFilter(portfolioId, indId, statuses,
                keyword, startDate, endDate);
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
