package com.jxrisk.app.platform.rbac;

import com.jxrisk.app.platform.auth.CurrentUserContext;
import com.jxrisk.ext.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Returns the current user's profile with merged RBAC menus and button permission codes.
 */
@RestController
@RequestMapping("/api/v1/platform")
public class ProfileController {

    private final RbacMenuService rbacMenuService;

    public ProfileController(RbacMenuService rbacMenuService) {
        this.rbacMenuService = rbacMenuService;
    }

    @GetMapping("/profile")
    public ApiResponse<RbacMenuService.ProfileResponse> profile(HttpServletRequest request) {
        CurrentUserContext.CurrentUser currentUser = CurrentUserContext.require();
        RbacMenuService.ProfileResponse profile = rbacMenuService.buildProfile(currentUser);
        return ApiResponse.ok(profile, traceId(request), request.getRequestURI());
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
