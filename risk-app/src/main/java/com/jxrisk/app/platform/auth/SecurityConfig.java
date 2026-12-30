package com.jxrisk.app.platform.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.authorization.AuthorizationDecision;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Stateless Spring Security 6 filter chain. Only the auth whitelist, actuator health,
 * Phase 1 legacy fin compatibility paths and the HMAC-protected batch callback bypass JWT.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
public class SecurityConfig {

    public static final String[] PUBLIC_PATHS = {
            "/api/v1/auth/captcha",
            "/api/v1/auth/login",
            "/api/v1/auth/refresh",
            "/actuator/health",
            "/actuator/health/**",
            "/dataModel/**",
            "/port/**",
            "/export/**",
            "/internal/acl/batch-callback",
            "/error"
    };

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   JwtAuthenticationFilter jwtAuthenticationFilter,
                                                   WorkspaceIsolationFilter workspaceIsolationFilter,
                                                   ObjectMapper objectMapper) throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(PUBLIC_PATHS).permitAll()
                        // /interf/risk/** is never a public whitelist: requests must carry the
                        // three API signature headers and are cryptographically verified by
                        // ApiSignatureVerifier before any business handling.
                        .requestMatchers("/interf/risk/**").access((authentication, context) ->
                                new AuthorizationDecision(hasRiskSignatureHeaders(context.getRequest())))
                        .anyRequest().authenticated())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, ex1) ->
                                SecurityJsonWriter.write(response, objectMapper, HttpStatus.UNAUTHORIZED,
                                        ErrorCode.UNAUTHENTICATED, "未登录或登录已过期", request))
                        .accessDeniedHandler((request, response, ex1) ->
                                SecurityJsonWriter.write(response, objectMapper, HttpStatus.FORBIDDEN,
                                        ErrorCode.FORBIDDEN, "无权限访问该资源", request)))
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(workspaceIsolationFilter, JwtAuthenticationFilter.class);
        return http.build();
    }

    private static boolean hasRiskSignatureHeaders(HttpServletRequest request) {
        if (request == null) {
            return false;
        }
        return notBlank(request.getHeader("X-Api-Key"))
                && notBlank(request.getHeader("X-Timestamp"))
                && notBlank(request.getHeader("X-Signature"));
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}
