package com.jxrisk.app.acl.fin;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;

/**
 * Minimal HTTP client for ACL outbound calls with unified error code normalization.
 * Never logs raw request bodies or credentials.
 */
@Component
public class FinHttpClient {

    private static final Logger log = LoggerFactory.getLogger(FinHttpClient.class);
    private static final Duration DEFAULT_CONNECT_TIMEOUT = Duration.ofSeconds(5);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final HttpClient httpClient;

    public FinHttpClient() {
        this(HttpClient.newBuilder().connectTimeout(DEFAULT_CONNECT_TIMEOUT).build());
    }

    public FinHttpClient(HttpClient httpClient) {
        this.httpClient = httpClient;
    }

    public HttpResult postJson(String baseUrl, String path, Object body, Duration timeout) {
        String json;
        try {
            json = body == null ? "{}" : MAPPER.writeValueAsString(body);
        } catch (Exception ex) {
            throw new PlatformException(ErrorCode.SYSTEM_ERROR, "请求序列化失败", ex);
        }
        HttpRequest.Builder builder = newRequest(baseUrl, path, timeout)
                .header("Content-Type", "application/json;charset=UTF-8")
                .header("Accept", "application/json")
                .header("X-Jx-Correlation-Id", UUID.randomUUID().toString())
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8));
        return send(builder.build(), path);
    }

    public HttpResult postEmpty(String baseUrl, String path, Duration timeout) {
        HttpRequest.Builder builder = newRequest(baseUrl, path, timeout)
                .header("Accept", "application/json")
                .header("X-Jx-Correlation-Id", UUID.randomUUID().toString())
                .POST(HttpRequest.BodyPublishers.noBody());
        return send(builder.build(), path);
    }

    public HttpResult get(String baseUrl, String path, Duration timeout) {
        HttpRequest.Builder builder = newRequest(baseUrl, path, timeout)
                .header("Accept", "application/json")
                .header("X-Jx-Correlation-Id", UUID.randomUUID().toString())
                .GET();
        return send(builder.build(), path);
    }

    private HttpRequest.Builder newRequest(String baseUrl, String path, Duration timeout) {
        String base = baseUrl == null ? "" : baseUrl.trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        String normalizedPath = path == null ? "" : path.trim();
        if (!normalizedPath.startsWith("/")) {
            normalizedPath = "/" + normalizedPath;
        }
        URI uri;
        try {
            uri = URI.create(base + normalizedPath);
        } catch (IllegalArgumentException ex) {
            throw new PlatformException(ErrorCode.FIN_UNREACHABLE, "上游地址非法", ex);
        }
        Duration effective = timeout == null || timeout.isNegative() || timeout.isZero()
                ? DEFAULT_CONNECT_TIMEOUT : timeout;
        return HttpRequest.newBuilder(uri).timeout(effective);
    }

    private HttpResult send(HttpRequest request, String path) {
        long startNanos = System.nanoTime();
        String safePath = safePath(path);
        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            int status = response.statusCode();
            long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
            log.debug("ACL HTTP call path={} status={} durationMs={}", safePath, status, elapsedMs);
            if (status == 408 || status == 504) {
                throw new PlatformException(ErrorCode.FIN_TIMEOUT, "上游调用超时: " + safePath);
            }
            if (status == 502 || status == 503) {
                throw new PlatformException(ErrorCode.FIN_UNREACHABLE, "上游服务不可用: " + safePath);
            }
            if (status >= 400) {
                throw new PlatformException(ErrorCode.FIN_EXECUTION_FAILED,
                        "上游返回失败状态: " + status + " path=" + safePath);
            }
            return new HttpResult(status, response.body());
        } catch (HttpTimeoutException ex) {
            throw new PlatformException(ErrorCode.FIN_TIMEOUT, "上游调用超时: " + safePath, ex);
        } catch (ConnectException ex) {
            throw new PlatformException(ErrorCode.FIN_UNREACHABLE, "上游连接失败: " + safePath, ex);
        } catch (IOException ex) {
            if (isTimeoutMessage(ex)) {
                throw new PlatformException(ErrorCode.FIN_TIMEOUT, "上游调用超时: " + safePath, ex);
            }
            throw new PlatformException(ErrorCode.FIN_UNREACHABLE, "上游连接失败: " + safePath, ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new PlatformException(ErrorCode.FIN_UNREACHABLE, "上游调用被中断: " + safePath, ex);
        }
    }

    private static boolean isTimeoutMessage(Throwable ex) {
        String message = ex.getMessage();
        return message != null && message.toLowerCase(java.util.Locale.ROOT).contains("timed out");
    }

    private static String safePath(String path) {
        if (path == null) {
            return "";
        }
        int query = path.indexOf('?');
        return query >= 0 ? path.substring(0, query) : path;
    }

    public record HttpResult(int statusCode, String body) {
        public Map<String, Object> asMap() {
            if (body == null || body.isBlank()) {
                return Map.of();
            }
            try {
                Map<?, ?> parsed = MAPPER.readValue(body, Map.class);
                if (parsed == null) {
                    return Map.of();
                }
                Map<String, Object> result = new java.util.LinkedHashMap<>();
                parsed.forEach((k, v) -> result.put(String.valueOf(k), v));
                return result;
            } catch (Exception ex) {
                return Map.of();
            }
        }
    }
}
