package com.jxrisk.app.platform.auth;

import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Single server-side source of the authenticated identity, replacing legacy self-reported
 * {@code curUser} request parameters. Identity always comes from the verified JWT stored
 * in the Spring {@link SecurityContextHolder}.
 */
public final class CurrentUserContext {

    public static final String ROLE_ADMIN = "ROLE_ADMIN";

    private CurrentUserContext() {
    }

    public record CurrentUser(
            String userId,
            String orgId,
            String adminFlag,
            String jti,
            Instant expiresAt,
            List<String> permissions) {

        public CurrentUser {
            permissions = permissions == null ? List.of() : List.copyOf(permissions);
        }

        public boolean isAdmin() {
            return "padmin".equals(userId) || "S".equalsIgnoreCase(adminFlag);
        }
    }

    public static Optional<CurrentUser> current() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return Optional.empty();
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof CurrentUser user) {
            return Optional.of(user);
        }
        return Optional.empty();
    }

    public static CurrentUser require() {
        return current().orElseThrow(() -> new PlatformException(
                ErrorCode.UNAUTHENTICATED, "未登录或登录已过期"));
    }

    public static String currentUserId() {
        return require().userId();
    }

    public static Authentication toAuthentication(CurrentUser user) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        for (String permission : user.permissions()) {
            if (permission != null && !permission.isBlank()) {
                authorities.add(new SimpleGrantedAuthority(permission));
            }
        }
        if (user.isAdmin() && authorities.stream().noneMatch(a -> ROLE_ADMIN.equals(a.getAuthority()))) {
            authorities.add(new SimpleGrantedAuthority(ROLE_ADMIN));
        }
        return new UsernamePasswordAuthenticationToken(user, null, authorities);
    }
}
