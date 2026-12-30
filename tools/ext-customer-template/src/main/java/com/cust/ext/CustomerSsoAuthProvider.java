package com.cust.ext;

import com.jxrisk.ext.api.AuthProviderExt;
import org.springframework.core.env.Environment;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Customer sample inline SSO authentication extension supporting both signed headers and
 * signed bearer tokens. Both modes use HMAC-SHA256 verification against the bank's shared
 * secret and reject expired or tampered credentials.
 *
 * <p>Configuration keys:</p>
 * <ul>
 *     <li>{@code ext.sso.shared-secret} - HMAC shared secret</li>
 *     <li>{@code ext.sso.token-header} - default {@code X-SSO-Token}</li>
 *     <li>{@code ext.sso.user-header} - default {@code X-SSO-User}</li>
 *     <li>{@code ext.sso.timestamp-header} - default {@code X-SSO-Timestamp}</li>
 *     <li>{@code ext.sso.signature-header} - default {@code X-SSO-Signature}</li>
 *     <li>{@code ext.sso.roles-header} - default {@code X-SSO-Roles}</li>
 *     <li>{@code ext.sso.tenant-header} - default {@code X-SSO-Tenant}</li>
 *     <li>{@code ext.sso.default-tenant} - default {@code ORG-ROOT}</li>
 *     <li>{@code ext.sso.max-clock-skew-seconds} - default 300</li>
 * </ul>
 */
public class CustomerSsoAuthProvider implements AuthProviderExt {

    public static final String PROVIDER_ID = "customer-sso";

    private final String sharedSecret;
    private final String tokenHeader;
    private final String userHeader;
    private final String timestampHeader;
    private final String signatureHeader;
    private final String rolesHeader;
    private final String tenantHeader;
    private final String defaultTenant;
    private final long maxClockSkewSeconds;

    public CustomerSsoAuthProvider(Environment environment) {
        this(
                environment == null ? null : environment.getProperty("ext.sso.shared-secret"),
                environment == null ? "X-SSO-Token" : environment.getProperty("ext.sso.token-header", "X-SSO-Token"),
                environment == null ? "X-SSO-User" : environment.getProperty("ext.sso.user-header", "X-SSO-User"),
                environment == null ? "X-SSO-Timestamp" : environment.getProperty("ext.sso.timestamp-header", "X-SSO-Timestamp"),
                environment == null ? "X-SSO-Signature" : environment.getProperty("ext.sso.signature-header", "X-SSO-Signature"),
                environment == null ? "X-SSO-Roles" : environment.getProperty("ext.sso.roles-header", "X-SSO-Roles"),
                environment == null ? "X-SSO-Tenant" : environment.getProperty("ext.sso.tenant-header", "X-SSO-Tenant"),
                environment == null ? "ORG-ROOT" : environment.getProperty("ext.sso.default-tenant", "ORG-ROOT"),
                environment == null ? 300L : environment.getProperty("ext.sso.max-clock-skew-seconds", Long.class, 300L));
    }

    public CustomerSsoAuthProvider(String sharedSecret, String tokenHeader, String userHeader,
                                   String timestampHeader, String signatureHeader, String rolesHeader,
                                   String tenantHeader, String defaultTenant, long maxClockSkewSeconds) {
        this.sharedSecret = sharedSecret == null ? "" : sharedSecret.trim();
        this.tokenHeader = tokenHeader;
        this.userHeader = userHeader;
        this.timestampHeader = timestampHeader;
        this.signatureHeader = signatureHeader;
        this.rolesHeader = rolesHeader;
        this.tenantHeader = tenantHeader;
        this.defaultTenant = defaultTenant == null || defaultTenant.isBlank() ? "ORG-ROOT" : defaultTenant;
        this.maxClockSkewSeconds = maxClockSkewSeconds > 0 ? maxClockSkewSeconds : 300L;
    }

    @Override
    public String providerId() {
        return PROVIDER_ID;
    }

    @Override
    public int order() {
        return 10;
    }

    @Override
    public AuthenticatedUser authenticate(AuthCredentials credentials) {
        if (credentials == null) {
            throw new IllegalArgumentException("credentials must not be null");
        }
        if (sharedSecret.isEmpty()) {
            throw new IllegalStateException("ext.sso.shared-secret must be configured");
        }
        Map<String, String> headers = caseInsensitiveHeaders(credentials.headers());
        String token = credentials.token();
        if (token == null || token.isBlank()) {
            token = headers.get(tokenHeader.toLowerCase(Locale.ROOT));
        }
        if (token != null && !token.isBlank()) {
            return authenticateToken(token.trim(), headers);
        }
        return authenticateHeaders(headers);
    }

    private AuthenticatedUser authenticateToken(String token, Map<String, String> headers) {
        // Format: base64url(userId).expiresEpochSeconds.base64url(hmacSha256(userId + "." + expires))
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            throw new IllegalArgumentException("SSO token format invalid");
        }
        String userId = decodeBase64Url(parts[0]);
        long expires = parseLong(parts[1]);
        String expected = sign(userId + "." + parts[1]);
        if (!constantTimeEquals(expected, parts[2])) {
            throw new IllegalArgumentException("SSO token signature invalid");
        }
        long now = Instant.now().getEpochSecond();
        if (expires < now) {
            throw new IllegalArgumentException("SSO token expired");
        }
        return buildUser(userId, headers);
    }

    private AuthenticatedUser authenticateHeaders(Map<String, String> headers) {
        String userId = headers.get(userHeader.toLowerCase(Locale.ROOT));
        String timestamp = headers.get(timestampHeader.toLowerCase(Locale.ROOT));
        String signature = headers.get(signatureHeader.toLowerCase(Locale.ROOT));
        if (userId == null || userId.isBlank() || timestamp == null || timestamp.isBlank()
                || signature == null || signature.isBlank()) {
            throw new IllegalArgumentException("SSO headers missing");
        }
        long epochSeconds = parseLong(timestamp.trim());
        long now = Instant.now().getEpochSecond();
        if (Math.abs(now - epochSeconds) > maxClockSkewSeconds) {
            throw new IllegalArgumentException("SSO header timestamp expired");
        }
        String expected = sign(userId.trim() + ":" + timestamp.trim());
        if (!constantTimeEquals(expected, signature.trim())) {
            throw new IllegalArgumentException("SSO header signature invalid");
        }
        return buildUser(userId.trim(), headers);
    }

    private AuthenticatedUser buildUser(String userId, Map<String, String> headers) {
        String trimmedUserId = userId == null ? "" : userId.trim();
        if (trimmedUserId.isEmpty()) {
            throw new IllegalArgumentException("SSO userId empty");
        }
        String tenant = headers.get(tenantHeader.toLowerCase(Locale.ROOT));
        if (tenant == null || tenant.isBlank()) {
            tenant = defaultTenant;
        }
        List<String> roles = splitCsv(headers.get(rolesHeader.toLowerCase(Locale.ROOT)));
        List<String> permissions = new ArrayList<>();
        for (String role : roles) {
            permissions.add("sso:role:" + role);
        }
        return new AuthenticatedUser(trimmedUserId, tenant.trim(), roles, permissions);
    }

    private String sign(String content) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(sharedSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] raw = mac.doFinal(content.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        } catch (Exception ex) {
            throw new IllegalStateException("HMAC-SHA256 signing failed", ex);
        }
    }

    private static String decodeBase64Url(String value) {
        try {
            return new String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("SSO token user segment invalid");
        }
    }

    private static long parseLong(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("SSO timestamp invalid");
        }
    }

    private static boolean constantTimeEquals(String expected, String actual) {
        if (expected == null || actual == null) {
            return false;
        }
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                actual.getBytes(StandardCharsets.UTF_8));
    }

    private static List<String> splitCsv(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        for (String part : value.split(",")) {
            if (!part.isBlank()) {
                result.add(part.trim());
            }
        }
        return result;
    }

    private static Map<String, String> caseInsensitiveHeaders(Map<String, String> headers) {
        Map<String, String> result = new LinkedHashMap<>();
        if (headers != null) {
            headers.forEach((key, value) -> {
                if (key != null && value != null) {
                    result.put(key.toLowerCase(Locale.ROOT), value);
                }
            });
        }
        return result;
    }
}
