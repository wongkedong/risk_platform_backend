package com.jxrisk.ext.api;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Authentication extension point. Phase 1 only defines the contract; implementation is deferred.
 */
public interface AuthProviderExt {

    String providerId();

    default int order() {
        return 0;
    }

    AuthenticatedUser authenticate(AuthCredentials credentials);

    record AuthCredentials(String token, Map<String, String> headers) {
        public AuthCredentials {
            headers = headers == null ? Map.of() : Map.copyOf(headers);
        }
    }

    record AuthenticatedUser(
            String userId,
            String tenantId,
            List<String> roles,
            List<String> permissions) {

        public AuthenticatedUser {
            if (userId == null || userId.isBlank()) {
                throw new IllegalArgumentException("userId must not be blank");
            }
            roles = roles == null ? List.of() : List.copyOf(roles);
            permissions = permissions == null ? List.of() : List.copyOf(permissions);
        }
    }

    default Optional<AuthenticatedUser> tryAuthenticate(AuthCredentials credentials) {
        try {
            return Optional.ofNullable(authenticate(credentials));
        } catch (RuntimeException ex) {
            return Optional.empty();
        }
    }
}
