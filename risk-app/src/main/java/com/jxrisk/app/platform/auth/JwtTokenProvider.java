package com.jxrisk.app.platform.auth;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * Issues and verifies stateless JWT access / refresh tokens using HMAC-SHA256.
 */
@Component
public class JwtTokenProvider {

    public static final String TYPE_ACCESS = "access";
    public static final String TYPE_REFRESH = "refresh";

    private static final String CLAIM_TYPE = "type";
    private static final String CLAIM_ORG_ID = "orgId";
    private static final String CLAIM_ADMIN_FLAG = "adminFlag";
    private static final String CLAIM_PERMISSIONS = "perms";

    private final PlatformSecurityProperties properties;
    private final SecretKey key;

    public JwtTokenProvider(PlatformSecurityProperties properties) {
        this.properties = properties;
        this.key = Keys.hmacShaKeyFor(sha256(properties.getJwt().getSecret()));
    }

    public String generateAccessToken(String userId, String orgId, String adminFlag, List<String> permissions) {
        return buildToken(userId, orgId, adminFlag, permissions, TYPE_ACCESS,
                properties.getJwt().getAccessTokenTtl());
    }

    public String generateRefreshToken(String userId, String orgId, String adminFlag, List<String> permissions) {
        return buildToken(userId, orgId, adminFlag, permissions, TYPE_REFRESH,
                properties.getJwt().getRefreshTokenTtl());
    }

    private String buildToken(String userId, String orgId, String adminFlag, List<String> permissions,
                              String type, java.time.Duration ttl) {
        Instant now = Instant.now();
        Instant expiration = now.plus(ttl);
        return Jwts.builder()
                .id(UUID.randomUUID().toString().replace("-", ""))
                .subject(userId)
                .issuer(properties.getJwt().getIssuer())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiration))
                .claim(CLAIM_TYPE, type)
                .claim(CLAIM_ORG_ID, orgId == null ? "" : orgId)
                .claim(CLAIM_ADMIN_FLAG, adminFlag == null ? "N" : adminFlag)
                .claim(CLAIM_PERMISSIONS, permissions == null ? List.of() : List.copyOf(permissions))
                .signWith(key)
                .compact();
    }

    public ParsedToken parse(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .requireIssuer(properties.getJwt().getIssuer())
                .build()
                .parseSignedClaims(token)
                .getPayload();
        List<String> permissions = new ArrayList<>();
        Object rawPerms = claims.get(CLAIM_PERMISSIONS);
        if (rawPerms instanceof List<?> list) {
            for (Object item : list) {
                if (item != null && !String.valueOf(item).isBlank()) {
                    permissions.add(String.valueOf(item));
                }
            }
        }
        Date exp = claims.getExpiration();
        Date iat = claims.getIssuedAt();
        return new ParsedToken(
                claims.getSubject(),
                claims.get(CLAIM_ORG_ID, String.class),
                claims.get(CLAIM_ADMIN_FLAG, String.class),
                claims.getId(),
                claims.get(CLAIM_TYPE, String.class),
                List.copyOf(permissions),
                iat == null ? null : iat.toInstant(),
                exp == null ? null : exp.toInstant());
    }

    public long accessTokenExpiresInSeconds() {
        return properties.getJwt().getAccessTokenTtl().toSeconds();
    }

    public long refreshTokenExpiresInSeconds() {
        return properties.getJwt().getRefreshTokenTtl().toSeconds();
    }

    private static byte[] sha256(String secret) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return digest.digest((secret == null ? "" : secret).getBytes(StandardCharsets.UTF_8));
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-256 not available", ex);
        }
    }

    public record ParsedToken(String userId, String orgId, String adminFlag, String jti, String type,
                              List<String> permissions, Instant issuedAt, Instant expiresAt) {
    }
}
