package com.jxrisk.app.platform.auth;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.jxrisk.ext.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Authentication endpoints: captcha, login, refresh, logout and password change.
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final CaptchaService captchaService;
    private final AuthService authService;

    public AuthController(CaptchaService captchaService, AuthService authService) {
        this.captchaService = captchaService;
        this.authService = authService;
    }

    @GetMapping("/captcha")
    public ApiResponse<CaptchaService.CaptchaResult> captcha(HttpServletRequest request) {
        return ApiResponse.ok(captchaService.generate(), traceId(request), request.getRequestURI());
    }

    @PostMapping("/login")
    public ApiResponse<AuthService.TokenResponse> login(
            @RequestBody(required = false) LoginRequest body, HttpServletRequest request) {
        LoginRequest req = body == null ? new LoginRequest(null, null, null, null) : body;
        AuthService.TokenResponse tokens = authService.login(req.username(), req.password(),
                req.captchaId(), req.captchaCode(), clientIp(request));
        return ApiResponse.ok(tokens, traceId(request), request.getRequestURI());
    }

    @PostMapping("/refresh")
    public ApiResponse<AuthService.TokenResponse> refresh(
            @RequestBody(required = false) RefreshRequest body, HttpServletRequest request) {
        RefreshRequest req = body == null ? new RefreshRequest(null) : body;
        return ApiResponse.ok(authService.refresh(req.refreshToken()),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/logout")
    public ApiResponse<Map<String, Object>> logout(HttpServletRequest request) {
        authService.logout(CurrentUserContext.require());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("loggedOut", true);
        return ApiResponse.ok(result, traceId(request), request.getRequestURI());
    }

    @PostMapping("/password")
    public ApiResponse<Map<String, Object>> changePassword(
            @RequestBody(required = false) ChangePasswordRequest body, HttpServletRequest request) {
        ChangePasswordRequest req = body == null ? new ChangePasswordRequest(null, null) : body;
        authService.changePassword(CurrentUserContext.require(), req.oldPassword(), req.newPassword());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("changed", true);
        return ApiResponse.ok(result, traceId(request), request.getRequestURI());
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }

    private static String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record LoginRequest(String username, String password, String captchaId, String captchaCode) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RefreshRequest(String refreshToken) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ChangePasswordRequest(String oldPassword, String newPassword) {
    }
}
