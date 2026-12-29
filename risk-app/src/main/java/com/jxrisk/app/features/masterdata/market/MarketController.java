package com.jxrisk.app.features.masterdata.market;

import com.jxrisk.app.platform.auth.CurrentUserContext;
import com.jxrisk.app.platform.event.DomainEventPublisher;
import com.jxrisk.ext.api.ApiResponse;
import com.jxrisk.ext.api.DomainEvent;
import com.jxrisk.ext.api.PageResult;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Market data endpoints (curves and foreign derivatives) under {@code /api/v1/md}.
 * <p>{@code tag_international_business} and {@code ptl_portfolio_authority} are skipped in
 * Phase 3A because their DDL is absent from the MySQL/ClickHouse baselines
 * [待核实表归属]; no endpoints or SQL are generated for them.</p>
 */
@RestController
@RequestMapping("/api/v1/md")
public class MarketController {

    public static final String EVENT_CURVE_CHANGED = "MARKET_CURVE_CHANGED";

    private static final String TENANT_ID = "default";
    private static final List<String> CURVE_TABLES = List.of("dwd_mkt_curve", "dwd_mkt_curve_quote");
    private static final List<String> DERIVATIVE_TABLES = List.of("tag_foreign_derivative");

    private final CurveRepository curveRepository;
    private final ForeignDerivativeRepository foreignDerivativeRepository;
    private final DomainEventPublisher domainEventPublisher;

    public MarketController(CurveRepository curveRepository,
                            ForeignDerivativeRepository foreignDerivativeRepository,
                            DomainEventPublisher domainEventPublisher) {
        this.curveRepository = curveRepository;
        this.foreignDerivativeRepository = foreignDerivativeRepository;
        this.domainEventPublisher = domainEventPublisher;
    }

    @GetMapping("/curves")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:curve:view')")
    public ApiResponse<List<CurveRepository.CurveRow>> curves(
            @RequestParam(value = "keyword", required = false) String keyword,
            HttpServletRequest request) {
        return ApiResponse.ok(curveRepository.listCurves(keyword),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/curves/{curveId}/quotes")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:curve:view')")
    public ApiResponse<List<CurveRepository.CurveQuoteRow>> curveQuotes(
            @PathVariable("curveId") String curveId,
            @RequestParam(value = "startDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            HttpServletRequest request) {
        return ApiResponse.ok(curveRepository.listQuotes(curveId, startDate, endDate),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/curves")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:curve:write')")
    @Transactional
    public ApiResponse<CurveRepository.CurveRow> saveCurve(@RequestBody CurveRepository.CurveRow body,
                                                           HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        curveRepository.upsertCurve(body, operator);
        publishCurveChanged(operator, "CURVE_UPSERT", body == null ? null : body.curveId(), CURVE_TABLES);
        return ApiResponse.ok(body, traceId(request), request.getRequestURI());
    }

    @PostMapping("/curves/{curveId}/quotes")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:curve:write')")
    @Transactional
    public ApiResponse<CurveRepository.CurveQuoteRow> saveCurveQuote(
            @PathVariable("curveId") String curveId,
            @RequestBody CurveRepository.CurveQuoteRow body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        CurveRepository.CurveQuoteRow row = new CurveRepository.CurveQuoteRow(
                curveId, body.kPoint(), body.validDate(), body.invalidDate(), body.yield(),
                body.nPoint(), body.effectFlag(), body.remark(), body.inputType(),
                body.datasourceType(), body.intCurveType(), body.createUser(), body.createTime(),
                body.updateUser(), body.updateTime());
        curveRepository.upsertQuote(row, operator);
        publishCurveChanged(operator, "CURVE_QUOTE_UPSERT", curveId, CURVE_TABLES);
        return ApiResponse.ok(row, traceId(request), request.getRequestURI());
    }

    @GetMapping("/foreign-derivatives")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:derivative:view')")
    public ApiResponse<PageResult<ForeignDerivativeRepository.ForeignDerivativeRow>> foreignDerivatives(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "pageNo", required = false) Integer pageNo,
            @RequestParam(value = "pageSize", defaultValue = "20") int pageSize,
            HttpServletRequest request) {
        int safePageNo = Math.max(1, pageNo == null ? page : pageNo);
        int safePageSize = Math.max(1, Math.min(200, pageSize));
        long total = foreignDerivativeRepository.count(keyword);
        List<ForeignDerivativeRepository.ForeignDerivativeRow> rows =
                foreignDerivativeRepository.findPage(keyword, (safePageNo - 1) * safePageSize, safePageSize);
        return ApiResponse.ok(PageResult.of(rows, total, safePageNo, safePageSize),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/foreign-derivatives/{id}")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:derivative:view')")
    public ApiResponse<ForeignDerivativeRepository.ForeignDerivativeRow> foreignDerivative(
            @PathVariable("id") Integer id,
            HttpServletRequest request) {
        return ApiResponse.ok(foreignDerivativeRepository.findById(id),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/foreign-derivatives")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:derivative:write')")
    @Transactional
    public ApiResponse<ForeignDerivativeRepository.ForeignDerivativeRow> saveForeignDerivative(
            @RequestBody ForeignDerivativeRepository.ForeignDerivativeRow body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        ForeignDerivativeRepository.ForeignDerivativeRow saved =
                foreignDerivativeRepository.upsert(body, operator);
        publishCurveChanged(operator, "FOREIGN_DERIVATIVE_UPSERT", String.valueOf(saved.id()),
                DERIVATIVE_TABLES);
        return ApiResponse.ok(saved, traceId(request), request.getRequestURI());
    }

    private void publishCurveChanged(String operator, String operation, String key, List<String> tables) {
        String date = LocalDate.now().toString();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("operation", operation);
        payload.put("key", key);
        payload.put("operatorId", operator);
        payload.put("affectedResources", tables);
        payload.put("affectedBizDates", List.of(date));
        domainEventPublisher.publishAfterCommit(new DomainEvent(
                UUID.randomUUID().toString().replace("-", ""),
                EVENT_CURVE_CHANGED,
                "MASTERDATA",
                DomainEvent.STATE_SUCCEEDED,
                TENANT_ID,
                date,
                tables,
                tables,
                tables,
                Instant.now(),
                payload));
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
