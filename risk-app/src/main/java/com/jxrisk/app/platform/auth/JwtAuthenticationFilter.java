package com.jxrisk.app.platform.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxrisk.ext.api.ErrorCode;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Stateless JWT authentication filter. Identity is derived exclusively from a verified
 * Bearer token; missing tokens are left to the entry point (70001), invalid/expired tokens
 * are rejected immediately with 70002.
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String HEADER_AUTHORIZATION = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";

    private static final List<String> PUBLIC_EXACT_PATHS = List.of(
            "/api/v1/auth/captcha",
            "/api/v1/auth/login",
            "/api/v1/auth/refresh",
            "/internal/acl/batch-callback",
            "/error");

    private static final List<String> PUBLIC_PATH_PREFIXES = List.of(
            "/actuator/health/",
            "/actuator/health",
            "/dataModel/",
            "/port/",
            "/export/");

    private final JwtTokenProvider tokenProvider;
    private final TokenBlacklistService blacklistService;
    private final ObjectMapper objectMapper;

    public JwtAuthenticationFilter(JwtTokenProvider tokenProvider, TokenBlacklistService blacklistService,
                                   ObjectMapper objectMapper) {
        this.tokenProvider = tokenProvider;
        this.blacklistService = blacklistService;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        if (PUBLIC_EXACT_PATHS.contains(path)) {
            return true;
        }
        for (String prefix : PUBLIC_PATH_PREFIXES) {
            if (path.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader(HEADER_AUTHORIZATION);
        if (header == null || header.isBlank() || !header.startsWith(BEARER_PREFIX)) {
            filterChain.doFilter(request, response);
            return;
        }
        String token = header.substring(BEARER_PREFIX.length()).trim();
        if (token.isEmpty()) {
            filterChain.doFilter(request, response);
            return;
        }
        try {
            JwtTokenProvider.ParsedToken parsed = tokenProvider.parse(token);
            if (!JwtTokenProvider.TYPE_ACCESS.equals(parsed.type())) {
                throw new JwtException("not an access token");
            }
            if (blacklistService.isRevoked(parsed.jti())) {
                throw new JwtException("token revoked");
            }
            CurrentUserContext.CurrentUser currentUser = new CurrentUserContext.CurrentUser(
                    parsed.userId(), parsed.orgId(), parsed.adminFlag(), parsed.jti(),
                    parsed.expiresAt(), parsed.permissions());
            SecurityContextHolder.getContext().setAuthentication(
                    CurrentUserContext.toAuthentication(currentUser));
            filterChain.doFilter(request, response);
        } catch (ExpiredJwtException ex) {
            SecurityContextHolder.clearContext();
            SecurityJsonWriter.write(response, objectMapper, HttpStatus.UNAUTHORIZED,
                    ErrorCode.TOKEN_INVALID, "访问令牌已过期", request);
        } catch (JwtException | IllegalArgumentException ex) {
            SecurityContextHolder.clearContext();
            SecurityJsonWriter.write(response, objectMapper, HttpStatus.UNAUTHORIZED,
                    ErrorCode.TOKEN_INVALID, "访问令牌无效", request);
        }
    }
}
