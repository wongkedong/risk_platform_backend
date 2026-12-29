package com.jxrisk.app.platform.auth;

import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.AuthProviderExt;
import com.jxrisk.ext.api.ErrorCode;
import io.jsonwebtoken.JwtException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Authentication orchestration: captcha -> lock check -> AuthProviderExt -> token issuing,
 * plus refresh, logout and password change with history reuse prevention.
 */
@Service
public class AuthService {

    private static final Pattern PASSWORD_PATTERN = Pattern.compile("^(?=.*[A-Za-z])(?=.*\\d).{8,64}$");
    private static final int PASSWORD_HISTORY_WINDOW = 3;

    private final AuthRepository repository;
    private final CaptchaService captchaService;
    private final AccountLockService accountLockService;
    private final AuthProviderExt authProvider;
    private final JwtTokenProvider tokenProvider;
    private final TokenBlacklistService blacklistService;
    private final PasswordEncoder passwordEncoder;
    private final AuthorityProvider authorityProvider;

    public AuthService(AuthRepository repository, CaptchaService captchaService,
                       AccountLockService accountLockService, AuthProviderExt authProvider,
                       JwtTokenProvider tokenProvider, TokenBlacklistService blacklistService,
                       PasswordEncoder passwordEncoder, AuthorityProvider authorityProvider) {
        this.repository = repository;
        this.captchaService = captchaService;
        this.accountLockService = accountLockService;
        this.authProvider = authProvider;
        this.tokenProvider = tokenProvider;
        this.blacklistService = blacklistService;
        this.passwordEncoder = passwordEncoder;
        this.authorityProvider = authorityProvider;
    }

    public TokenResponse login(String username, String password, String captchaId, String captchaCode,
                               String ipAddress) {
        captchaService.verify(captchaId, captchaCode);
        String loginId = username == null ? "" : username.trim();
        accountLockService.assertNotLocked(loginId);

        AuthProviderExt.AuthenticatedUser authenticated;
        try {
            Map<String, String> headers = password == null ? Map.of() : Map.of(DefaultDbAuthProvider.HEADER_PASSWORD, password);
            AuthProviderExt.AuthCredentials credentials = new AuthProviderExt.AuthCredentials(loginId, headers);
            authenticated = authProvider.authenticate(credentials);
            if (authenticated == null || authenticated.userId() == null || authenticated.userId().isBlank()) {
                throw new PlatformException(ErrorCode.UNAUTHENTICATED, "用户名或密码错误");
            }
        } catch (RuntimeException ex) {
            boolean locked = accountLockService.recordFailure(loginId, ipAddress);
            if (locked) {
                throw new PlatformException(ErrorCode.ACCOUNT_LOCKED, "账号已锁定，请稍后再试");
            }
            throw new PlatformException(ErrorCode.UNAUTHENTICATED, "用户名或密码错误");
        }

        String userId = authenticated.userId();
        accountLockService.recordSuccess(userId);
        if (!userId.equals(loginId)) {
            accountLockService.recordSuccess(loginId);
        }

        Optional<AuthRepository.UserRow> userRow = repository.findUser(userId);
        if (userRow.isEmpty()) {
            userRow = repository.findUser(loginId);
        }
        String orgId = authenticated.tenantId();
        if (orgId == null || orgId.isBlank()) {
            orgId = userRow.map(AuthRepository.UserRow::orgId).orElse("");
        }
        String adminFlag = userRow.map(AuthRepository.UserRow::adminFlag).filter(v -> v != null && !v.isBlank())
                .orElse("N");
        List<String> permissions = resolvePermissions(userId, orgId, adminFlag,
                authenticated.permissions());
        return issueTokens(userId, orgId, adminFlag, permissions);
    }

    public TokenResponse refresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "刷新令牌不能为空");
        }
        JwtTokenProvider.ParsedToken parsed;
        try {
            parsed = tokenProvider.parse(refreshToken.trim());
        } catch (JwtException | IllegalArgumentException ex) {
            throw new PlatformException(ErrorCode.TOKEN_INVALID, "刷新令牌无效或已过期");
        }
        if (!JwtTokenProvider.TYPE_REFRESH.equals(parsed.type()) || blacklistService.isRevoked(parsed.jti())) {
            throw new PlatformException(ErrorCode.TOKEN_INVALID, "刷新令牌无效或已过期");
        }
        String userId = parsed.userId();
        Optional<AuthRepository.UserRow> userRow = repository.findUser(userId);
        String orgId = userRow.map(AuthRepository.UserRow::orgId)
                .filter(v -> v != null && !v.isBlank()).orElse(parsed.orgId());
        String adminFlag = userRow.map(AuthRepository.UserRow::adminFlag)
                .filter(v -> v != null && !v.isBlank()).orElse(parsed.adminFlag());
        List<String> permissions = resolvePermissions(userId, orgId, adminFlag, parsed.permissions());
        String accessToken = tokenProvider.generateAccessToken(userId, orgId, adminFlag, permissions);
        return new TokenResponse(accessToken, refreshToken, tokenProvider.accessTokenExpiresInSeconds());
    }

    public void logout(CurrentUserContext.CurrentUser currentUser) {
        blacklistService.revoke(currentUser.jti(), currentUser.expiresAt());
    }

    public void changePassword(CurrentUserContext.CurrentUser currentUser, String oldPassword,
                               String newPassword) {
        if (oldPassword == null || oldPassword.isBlank()
                || newPassword == null || newPassword.isBlank()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "原密码与新密码不能为空");
        }
        if (!PASSWORD_PATTERN.matcher(newPassword).matches()) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "密码必须为8-64位且同时包含字母和数字");
        }
        AuthRepository.UserRow user = repository.findUser(currentUser.userId())
                .orElseThrow(() -> new PlatformException(ErrorCode.UNAUTHENTICATED, "用户不存在"));
        if (user.password() == null || !passwordEncoder.matches(oldPassword, user.password())) {
            throw new PlatformException(ErrorCode.UNAUTHENTICATED, "原密码错误");
        }
        if (passwordEncoder.matches(newPassword, user.password())) {
            throw new PlatformException(ErrorCode.PASSWORD_REUSE, "新密码不能与最近使用过的密码相同");
        }
        List<AuthRepository.PasswordHistoryRow> history = repository.findPasswordHistory(user.userId());
        int maxTimes = 0;
        List<AuthRepository.PasswordHistoryRow> sorted = new ArrayList<>(history);
        sorted.sort(Comparator.comparingInt(row -> parseTimes(row.times())));
        for (AuthRepository.PasswordHistoryRow row : sorted) {
            maxTimes = Math.max(maxTimes, parseTimes(row.times()));
        }
        List<AuthRepository.PasswordHistoryRow> recent = sorted.size() <= PASSWORD_HISTORY_WINDOW
                ? sorted
                : sorted.subList(sorted.size() - PASSWORD_HISTORY_WINDOW, sorted.size());
        for (AuthRepository.PasswordHistoryRow row : recent) {
            if (row.password() != null && passwordEncoder.matches(newPassword, row.password())) {
                throw new PlatformException(ErrorCode.PASSWORD_REUSE, "新密码不能与最近使用过的密码相同");
            }
        }
        String newHash = passwordEncoder.encode(newPassword);
        repository.insertPasswordHistory(user.userId(), user.password(), String.valueOf(maxTimes + 1));
        repository.updatePassword(user.userId(), newHash, Instant.now());
    }

    private List<String> resolvePermissions(String userId, String orgId, String adminFlag,
                                            List<String> providerPermissions) {
        Set<String> merged = new LinkedHashSet<>();
        if (providerPermissions != null) {
            for (String permission : providerPermissions) {
                if (permission != null && !permission.isBlank()) {
                    merged.add(permission);
                }
            }
        }
        try {
            Set<String> fromRbac = authorityProvider.permissionsOf(userId, orgId, adminFlag);
            if (fromRbac != null) {
                merged.addAll(fromRbac);
            }
        } catch (RuntimeException ignored) {
            // RBAC tables may be absent in extension-only deployments; provider permissions still apply.
        }
        return List.copyOf(merged);
    }

    private TokenResponse issueTokens(String userId, String orgId, String adminFlag, List<String> permissions) {
        String accessToken = tokenProvider.generateAccessToken(userId, orgId, adminFlag, permissions);
        String refreshToken = tokenProvider.generateRefreshToken(userId, orgId, adminFlag, permissions);
        return new TokenResponse(accessToken, refreshToken, tokenProvider.accessTokenExpiresInSeconds());
    }

    private static int parseTimes(String times) {
        if (times == null || times.isBlank()) {
            return 0;
        }
        try {
            return Integer.parseInt(times.trim());
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    public record TokenResponse(String accessToken, String refreshToken, long expiresIn) {
    }
}
