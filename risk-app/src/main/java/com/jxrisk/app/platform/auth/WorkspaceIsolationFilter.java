package com.jxrisk.app.platform.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxrisk.ext.api.ErrorCode;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;
import java.util.Set;

/**
 * Phase 4C hard workspace boundary enforcement:
 * 1) management endpoints always reject pure business accounts unless an admin-domain
 *    menu permission is granted;
 * 2) when {@code security.strict-biz-admin-separation=true}, admin accounts are denied
 *    access to business endpoints.
 */
@Component
public class WorkspaceIsolationFilter extends OncePerRequestFilter {

    private final AuthorityProvider authorityProvider;
    private final WorkspaceSecurityProperties properties;
    private final ObjectMapper objectMapper;

    public WorkspaceIsolationFilter(AuthorityProvider authorityProvider,
                                    WorkspaceSecurityProperties properties,
                                    ObjectMapper objectMapper) {
        this.authorityProvider = authorityProvider;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        Optional<CurrentUserContext.CurrentUser> current = CurrentUserContext.current();
        if (current.isPresent()) {
            CurrentUserContext.CurrentUser user = current.get();
            String path = request.getRequestURI();
            if (Workspaces.isManagementPath(path) && !hasAdminWorkspace(user)) {
                SecurityJsonWriter.write(response, objectMapper, HttpStatus.FORBIDDEN,
                        ErrorCode.FORBIDDEN, "当前账号无权访问管理控制台接口", request);
                return;
            }
            if (properties.isStrictBizAdminSeparation()
                    && Workspaces.isBusinessPath(path)
                    && Workspaces.isAdminAccount(user)) {
                SecurityJsonWriter.write(response, objectMapper, HttpStatus.FORBIDDEN,
                        ErrorCode.FORBIDDEN, "严格业管分离模式下管理员不可访问业务接口", request);
                return;
            }
        }
        filterChain.doFilter(request, response);
    }

    private boolean hasAdminWorkspace(CurrentUserContext.CurrentUser user) {
        try {
            Set<String> workspaces = authorityProvider.workspacesOf(
                    user.userId(), user.orgId(), user.adminFlag());
            return workspaces != null && workspaces.contains(Workspaces.ADMIN);
        } catch (RuntimeException ex) {
            return user.isAdmin() || "Y".equalsIgnoreCase(user.adminFlag());
        }
    }
}
