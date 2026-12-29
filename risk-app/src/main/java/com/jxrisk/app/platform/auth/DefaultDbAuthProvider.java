package com.jxrisk.app.platform.auth;

import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.AuthProviderExt;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Default {@link AuthProviderExt} implementation verifying credentials with BCrypt against
 * {@code sys_users.PASSWORD}. Customer extension packages can register a {@code @Primary}
 * {@link AuthProviderExt} bean to take over authentication (e.g. bank SSO/IAM).
 */
@Component
public class DefaultDbAuthProvider implements AuthProviderExt {

    public static final String HEADER_PASSWORD = "password";

    private final AuthRepository repository;
    private final PasswordEncoder passwordEncoder;

    public DefaultDbAuthProvider(AuthRepository repository, PasswordEncoder passwordEncoder) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public String providerId() {
        return "default-db";
    }

    @Override
    public AuthenticatedUser authenticate(AuthCredentials credentials) {
        String username = credentials == null ? null : credentials.token();
        String password = credentials == null ? null : credentials.headers().get(HEADER_PASSWORD);
        if (username == null || username.isBlank() || password == null || password.isEmpty()) {
            throw new PlatformException(ErrorCode.UNAUTHENTICATED, "用户名或密码错误");
        }
        AuthRepository.UserRow user = repository.findUser(username.trim())
                .orElseThrow(() -> new PlatformException(ErrorCode.UNAUTHENTICATED, "用户名或密码错误"));
        if (!"E".equals(user.effectFlag())) {
            throw new PlatformException(ErrorCode.UNAUTHENTICATED, "用户名或密码错误");
        }
        if (user.status() == null || user.status() != 1) {
            throw new PlatformException(ErrorCode.UNAUTHENTICATED, "账号已禁用");
        }
        String hash = user.password();
        if (hash == null || hash.isBlank() || !passwordEncoder.matches(password, hash)) {
            throw new PlatformException(ErrorCode.UNAUTHENTICATED, "用户名或密码错误");
        }
        return new AuthenticatedUser(user.userId(), user.orgId(), List.of(), List.of());
    }
}
