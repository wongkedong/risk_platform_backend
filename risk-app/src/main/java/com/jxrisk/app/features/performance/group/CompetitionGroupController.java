package com.jxrisk.app.features.performance.group;

import com.jxrisk.ext.api.ApiResponse;
import com.jxrisk.ext.api.PageResult;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Read-only competition group endpoints under {@code /api/v1/performance/competition-groups}.
 */
@RestController
@RequestMapping("/api/v1/performance")
@ConditionalOnProperty(name = "features.performance.enabled", havingValue = "true", matchIfMissing = true)
public class CompetitionGroupController {

    private final CompetitionGroupService competitionGroupService;

    public CompetitionGroupController(CompetitionGroupService competitionGroupService) {
        this.competitionGroupService = competitionGroupService;
    }

    @GetMapping("/competition-groups")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<PageResult<Map<String, Object>>> groups(
            @RequestParam(value = "groupId", required = false) String groupId,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "validDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate validDate,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "pageNo", required = false) Integer pageNo,
            @RequestParam(value = "pageSize", defaultValue = "20") int pageSize,
            HttpServletRequest request) {
        int effectivePage = pageNo == null ? page : pageNo;
        return ApiResponse.ok(
                competitionGroupService.listGroups(groupId, keyword, validDate, effectivePage, pageSize),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/competition-groups/{groupId}/funds")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<List<Map<String, Object>>> funds(
            @PathVariable("groupId") String groupId,
            @RequestParam(value = "validDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate validDate,
            HttpServletRequest request) {
        return ApiResponse.ok(competitionGroupService.listFunds(groupId, validDate),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/competition-groups/ranks")
    @PreAuthorize("isAuthenticated()")
    public ApiResponse<PageResult<Map<String, Object>>> ranks(
            @RequestParam(value = "portId", required = false) String portId,
            @RequestParam(value = "startDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "pageNo", required = false) Integer pageNo,
            @RequestParam(value = "pageSize", defaultValue = "20") int pageSize,
            HttpServletRequest request) {
        int effectivePage = pageNo == null ? page : pageNo;
        return ApiResponse.ok(
                competitionGroupService.listRanks(portId, startDate, endDate, effectivePage, pageSize),
                traceId(request), request.getRequestURI());
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
