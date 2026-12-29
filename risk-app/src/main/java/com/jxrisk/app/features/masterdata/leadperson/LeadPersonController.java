package com.jxrisk.app.features.masterdata.leadperson;

import com.jxrisk.app.platform.auth.CurrentUserContext;
import com.jxrisk.ext.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Industry lead-person deployment endpoints under {@code /api/v1/md/lead-persons}.
 */
@RestController
@RequestMapping("/api/v1/md/lead-persons")
public class LeadPersonController {

    private final LeadPersonRepository leadPersonRepository;

    public LeadPersonController(LeadPersonRepository leadPersonRepository) {
        this.leadPersonRepository = leadPersonRepository;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:leadperson:view')")
    public ApiResponse<List<LeadPersonRepository.LeadPersonRow>> list(
            @RequestParam(value = "keyword", required = false) String keyword,
            HttpServletRequest request) {
        return ApiResponse.ok(leadPersonRepository.list(keyword),
                traceId(request), request.getRequestURI());
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:leadperson:write')")
    public ApiResponse<LeadPersonRepository.LeadPersonRow> create(
            @RequestBody LeadPersonRepository.LeadPersonRow body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(leadPersonRepository.save(body, operator),
                traceId(request), request.getRequestURI());
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
