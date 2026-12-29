package com.jxrisk.app.platform.auth;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lightweight in-memory blacklist of revoked JWT ids ({@code jti}) kept until the token expires.
 */
@Component
public class TokenBlacklistService {

    private final Map<String, Instant> revoked = new ConcurrentHashMap<>();

    public void revoke(String jti, Instant expiresAt) {
        if (jti == null || jti.isBlank()) {
            return;
        }
        Instant expiration = expiresAt == null ? Instant.now().plusSeconds(60) : expiresAt;
        purgeExpired(Instant.now());
        revoked.put(jti, expiration);
    }

    public boolean isRevoked(String jti) {
        if (jti == null || jti.isBlank()) {
            return false;
        }
        Instant expiration = revoked.get(jti);
        if (expiration == null) {
            return false;
        }
        if (!expiration.isAfter(Instant.now())) {
            revoked.remove(jti);
            return false;
        }
        return true;
    }

    private void purgeExpired(Instant now) {
        Iterator<Map.Entry<String, Instant>> iterator = revoked.entrySet().iterator();
        while (iterator.hasNext()) {
            if (!iterator.next().getValue().isAfter(now)) {
                iterator.remove();
            }
        }
    }
}
