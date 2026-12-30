package com.cust.ext;

import com.jxrisk.ext.api.DomainEvent;
import com.jxrisk.ext.api.ExternalRiskPushExt;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;

/**
 * Customer sample outbound push extension: after a five-level classification change
 * commits, posts the event payload to the configured {@code zgrisk} webhook.
 *
 * <p>Configuration keys:</p>
 * <ul>
 *     <li>{@code ext.zgrisk.webhook-url} - target webhook URL (blank disables delivery)</li>
 *     <li>{@code ext.zgrisk.timeout-ms} - HTTP timeout, default 3000</li>
 *     <li>{@code ext.zgrisk.enabled} - extension switch, default true</li>
 * </ul>
 */
public class CustomerZgriskPushListener implements ExternalRiskPushExt {

    public static final String PROVIDER_ID = "zgrisk";
    private static final Logger log = LoggerFactory.getLogger(CustomerZgriskPushListener.class);

    private final String webhookUrl;
    private final String apiKey;
    private final boolean enabled;
    private final long timeoutMs;
    private final HttpClient httpClient;

    public CustomerZgriskPushListener(Environment environment) {
        this(environment == null ? null : environment.getProperty("ext.zgrisk.webhook-url"),
                environment == null ? null : environment.getProperty("ext.zgrisk.api-key"),
                environment == null || environment.getProperty("ext.zgrisk.enabled", Boolean.class, true),
                environment == null ? 3000L : environment.getProperty("ext.zgrisk.timeout-ms", Long.class, 3000L));
    }

    public CustomerZgriskPushListener(String webhookUrl, String apiKey, boolean enabled, long timeoutMs) {
        this.webhookUrl = webhookUrl == null ? "" : webhookUrl.trim();
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.enabled = enabled;
        this.timeoutMs = timeoutMs > 0 ? timeoutMs : 3000L;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(this.timeoutMs))
                .build();
    }

    @Override
    public String providerId() {
        return PROVIDER_ID;
    }

    @Override
    public int order() {
        return 20;
    }

    @Override
    public boolean enabled() {
        return enabled;
    }

    @Override
    public boolean supports(DomainEvent event) {
        return event != null && DomainEvent.EVENT_FIVELEVEL_CHANGED.equals(event.eventType());
    }

    @Override
    public void onRiskEvent(DomainEvent event) {
        if (!supports(event) || webhookUrl.isEmpty()) {
            return;
        }
        try {
            String body = toJson(event);
            HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(webhookUrl))
                    .timeout(Duration.ofMillis(timeoutMs))
                    .header("Content-Type", "application/json; charset=UTF-8")
                    .header("X-Ext-Provider", PROVIDER_ID)
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
            if (!apiKey.isEmpty()) {
                builder.header("X-Api-Key", apiKey);
            }
            HttpResponse<String> response = httpClient.send(builder.build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                log.warn("zgrisk webhook returned HTTP {} for event {}", response.statusCode(), event.eventId());
            }
        } catch (Exception ex) {
            if (ex instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            log.warn("zgrisk webhook push failed for event {}: {}", event.eventId(), ex.getMessage());
        }
    }

    private static String toJson(DomainEvent event) {
        StringBuilder sb = new StringBuilder();
        sb.append('{');
        appendField(sb, "eventId", event.eventId(), true);
        appendField(sb, "eventType", event.eventType(), false);
        appendField(sb, "source", event.source(), false);
        appendField(sb, "state", event.state(), false);
        appendField(sb, "tenantId", event.tenantId(), false);
        appendField(sb, "bizDate", event.bizDate(), false);
        sb.append(",\"tags\":[");
        boolean first = true;
        for (String tag : event.tags()) {
            if (!first) {
                sb.append(',');
            }
            first = false;
            sb.append(quote(tag));
        }
        sb.append(']');
        sb.append(",\"payload\":{");
        first = true;
        for (Map.Entry<String, Object> entry : event.payload().entrySet()) {
            if (!first) {
                sb.append(',');
            }
            first = false;
            sb.append(quote(entry.getKey())).append(':').append(valueJson(entry.getValue()));
        }
        sb.append("}}");
        return sb.toString();
    }

    private static void appendField(StringBuilder sb, String name, String value, boolean first) {
        if (!first) {
            sb.append(',');
        }
        sb.append(quote(name)).append(':').append(value == null ? "null" : quote(value));
    }

    private static String valueJson(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof Number || value instanceof Boolean) {
            return String.valueOf(value);
        }
        if (value instanceof Map<?, ?> map) {
            StringBuilder sb = new StringBuilder("{");
            boolean first = true;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (!first) {
                    sb.append(',');
                }
                first = false;
                sb.append(quote(String.valueOf(entry.getKey()))).append(':').append(valueJson(entry.getValue()));
            }
            return sb.append('}').toString();
        }
        if (value instanceof Iterable<?> iterable) {
            StringBuilder sb = new StringBuilder("[");
            boolean first = true;
            for (Object item : iterable) {
                if (!first) {
                    sb.append(',');
                }
                first = false;
                sb.append(valueJson(item));
            }
            return sb.append(']').toString();
        }
        return quote(String.valueOf(value));
    }

    private static String quote(String text) {
        if (text == null) {
            return "null";
        }
        StringBuilder sb = new StringBuilder(text.length() + 2);
        sb.append('"');
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            switch (ch) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (ch < 0x20) {
                        sb.append(String.format("\\u%04x", (int) ch));
                    } else {
                        sb.append(ch);
                    }
                }
            }
        }
        return sb.append('"').toString();
    }
}
