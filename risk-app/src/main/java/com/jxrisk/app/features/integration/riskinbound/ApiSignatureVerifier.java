package com.jxrisk.app.features.integration.riskinbound;

import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

/**
 * API signature verifier for {@code /interf/risk/**} inbound requests.
 *
 * <p>Requires {@code X-Api-Key}, {@code X-Timestamp} and {@code X-Signature}. The signature
 * is HMAC-SHA256 over {@code timestamp + "." + rawBody}; timestamps are epoch seconds or
 * milliseconds and must be within a ±5 minute replay window. Any failure is reported as
 * {@code UNAUTHENTICATED} (70001 / HTTP 401).</p>
 */
@Component
@ConditionalOnProperty(name = "features.integration.enabled", havingValue = "true", matchIfMissing = true)
public class ApiSignatureVerifier {

    public static final Duration DEFAULT_REPLAY_WINDOW = Duration.ofMinutes(5);
    public static final List<String> SECRET_PROPERTY_KEYS = List.of(
            "features.integration.risk-inbound.api-secret",
            "features.integration.risk-inbound.secret",
            "features.integration.riskinbound.api-secret",
            "features.integration.riskinbound.secret",
            "risk.inbound.api-secret",
            "risk.inbound.secret",
            "platform.risk-inbound.api-secret",
            "platform.risk-inbound.secret",
            "acl.callback.hmac-secret");
    private static final List<String> API_KEY_PROPERTY_KEYS = List.of(
            "features.integration.risk-inbound.api-key",
            "features.integration.riskinbound.api-key",
            "risk.inbound.api-key");

    private final String secret;
    private final String expectedApiKey;
    private final Duration replayWindow;

    @Autowired
    public ApiSignatureVerifier(Environment environment) {
        this(resolveSecret(environment), resolveApiKey(environment), resolveWindow(environment));
    }

    public ApiSignatureVerifier(String secret) {
        this(secret, null, DEFAULT_REPLAY_WINDOW);
    }

    public ApiSignatureVerifier(String secret, String expectedApiKey, Duration replayWindow) {
        this.secret = secret == null ? "" : secret;
        this.expectedApiKey = expectedApiKey == null ? "" : expectedApiKey;
        this.replayWindow = replayWindow == null || replayWindow.isNegative()
                ? DEFAULT_REPLAY_WINDOW : replayWindow;
    }

    public void verify(String apiKey, String timestampHeader, String signatureHeader, String rawBody) {
        if (apiKey == null || apiKey.isBlank()) {
            throw unauthorized("缺少 API Key");
        }
        if (!expectedApiKey.isBlank() && !expectedApiKey.equals(apiKey.trim())) {
            throw unauthorized("API Key 无效");
        }
        if (timestampHeader == null || timestampHeader.isBlank()
                || signatureHeader == null || signatureHeader.isBlank()) {
            throw unauthorized("缺少签名或时间戳");
        }
        if (secret.isBlank()) {
            throw unauthorized("入站签名密钥未配置");
        }
        Instant timestamp;
        try {
            long value = Long.parseLong(timestampHeader.trim());
            timestamp = value > 10_000_000_000L
                    ? Instant.ofEpochMilli(value) : Instant.ofEpochSecond(value);
        } catch (NumberFormatException ex) {
            throw unauthorized("时间戳非法");
        }
        Duration skew = Duration.between(timestamp, Instant.now()).abs();
        if (skew.compareTo(replayWindow) > 0) {
            throw unauthorized("请求时间戳超出允许范围");
        }
        String body = rawBody == null ? "" : rawBody;
        String expected = hmacSha256Hex(secret, timestampHeader.trim() + "." + body);
        String provided = signatureHeader.trim();
        if (provided.toLowerCase(Locale.ROOT).startsWith("sha256=")) {
            provided = provided.substring("sha256=".length());
        }
        provided = provided.trim().toLowerCase(Locale.ROOT);
        if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                provided.getBytes(StandardCharsets.UTF_8))) {
            throw unauthorized("签名校验失败");
        }
    }

    public boolean isValid(String apiKey, String timestampHeader, String signatureHeader, String rawBody) {
        try {
            verify(apiKey, timestampHeader, signatureHeader, rawBody);
            return true;
        } catch (PlatformException ex) {
            return false;
        }
    }

    public String secret() {
        return secret;
    }

    private static PlatformException unauthorized(String message) {
        return new PlatformException(ErrorCode.UNAUTHENTICATED, message);
    }

    private static String resolveSecret(Environment environment) {
        if (environment == null) {
            return "";
        }
        for (String key : SECRET_PROPERTY_KEYS) {
            String value = environment.getProperty(key);
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return "";
    }

    private static String resolveApiKey(Environment environment) {
        if (environment == null) {
            return "";
        }
        for (String key : API_KEY_PROPERTY_KEYS) {
            String value = environment.getProperty(key);
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return "";
    }

    private static Duration resolveWindow(Environment environment) {
        if (environment == null) {
            return DEFAULT_REPLAY_WINDOW;
        }
        String raw = environment.getProperty("features.integration.risk-inbound.replay-window");
        if (raw == null || raw.isBlank()) {
            return DEFAULT_REPLAY_WINDOW;
        }
        try {
            String text = raw.trim().toLowerCase(Locale.ROOT);
            if (text.startsWith("pt")) {
                return Duration.ofMinutes(Long.parseLong(text.substring(2)));
            }
            if (text.endsWith("m")) {
                text = text.substring(0, text.length() - 1);
            }
            return Duration.ofMinutes(Long.parseLong(text));
        } catch (RuntimeException ex) {
            return DEFAULT_REPLAY_WINDOW;
        }
    }

    private static String hmacSha256Hex(String secret, String message) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] bytes = mac.doFinal(message.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                hex.append(Character.forDigit((b >> 4) & 0xF, 16));
                hex.append(Character.forDigit(b & 0xF, 16));
            }
            return hex.toString();
        } catch (Exception ex) {
            throw new IllegalStateException("HMAC-SHA256 unavailable", ex);
        }
    }
}
