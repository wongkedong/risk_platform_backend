package com.jxrisk.app.platform.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxdatamid.spi.infra.ResultCacheSpi;
import com.jxrisk.ext.api.DomainEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Broadcasts cache invalidation messages over Redis Pub/Sub when
 * {@code platform.cache.provider=redis}, and applies received messages to the local
 * {@link ResultCacheSpi} so every node clears the exact eight-segment keys.
 */
public class CacheInvalidationBroadcaster implements MessageListener {

    private static final Logger log = LoggerFactory.getLogger(CacheInvalidationBroadcaster.class);
    public static final String CHANNEL = "platform:cache:invalidation";

    private final StringRedisTemplate redisTemplate;
    private final ResultCacheSpi cache;
    private final ObjectMapper objectMapper;

    public CacheInvalidationBroadcaster(StringRedisTemplate redisTemplate, ResultCacheSpi cache) {
        this(redisTemplate, cache, new ObjectMapper());
    }

    public CacheInvalidationBroadcaster(StringRedisTemplate redisTemplate,
                                        ResultCacheSpi cache,
                                        ObjectMapper objectMapper) {
        if (redisTemplate == null) {
            throw new IllegalArgumentException("redisTemplate must not be null");
        }
        if (cache == null) {
            throw new IllegalArgumentException("cache must not be null");
        }
        this.redisTemplate = redisTemplate;
        this.cache = cache;
        this.objectMapper = objectMapper == null ? new ObjectMapper() : objectMapper.copy();
    }

    public String broadcast(DomainEvent event) {
        return broadcast(event, List.of(), List.of(), List.of());
    }

    public String broadcast(DomainEvent event,
                            Collection<String> extraTags,
                            Collection<String> extraTables,
                            Collection<String> extraBizDates) {
        if (event == null) {
            return null;
        }
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("eventId", event.eventId());
        message.put("eventType", event.eventType());
        message.put("namespace", namespaceOf(event));
        message.put("tags", collectTags(event, extraTags, extraTables));
        message.put("bizDates", collectDates(event, extraBizDates));
        message.put("wildcard", isWildcard(event));
        try {
            String payload = objectMapper.writeValueAsString(message);
            redisTemplate.convertAndSend(CHANNEL, payload);
            return payload;
        } catch (Exception ex) {
            log.warn("Failed to broadcast cache invalidation event {}: {}", event.eventId(), ex.getMessage(), ex);
            return null;
        }
    }

    public void publish(DomainEvent event) {
        broadcast(event);
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        if (message == null || message.getBody() == null) {
            return;
        }
        onMessage(new String(message.getBody(), StandardCharsets.UTF_8));
    }

    @SuppressWarnings("unchecked")
    public void onMessage(String payload) {
        if (payload == null || payload.isBlank()) {
            return;
        }
        try {
            Map<String, Object> message = objectMapper.readValue(payload, Map.class);
            String namespace = stringValue(message.get("namespace"));
            boolean wildcard = Boolean.TRUE.equals(message.get("wildcard"))
                    || "true".equalsIgnoreCase(String.valueOf(message.get("wildcard")));
            if (wildcard) {
                cache.incrementEpoch(namespace == null ? "default" : namespace);
                return;
            }
            List<String> tags = stringList(message.get("tags"));
            List<String> bizDates = stringList(message.get("bizDates"));
            if (tags.isEmpty() && bizDates.isEmpty()) {
                cache.evictByNamespace(namespace == null ? "default" : namespace);
            } else {
                cache.evictByTags(tags, bizDates);
            }
        } catch (Exception ex) {
            log.warn("Failed to apply cache invalidation message: {}", ex.getMessage());
        }
    }

    private static List<String> collectTags(DomainEvent event,
                                            Collection<String> extraTags,
                                            Collection<String> extraTables) {
        Set<String> tags = new LinkedHashSet<>();
        addAll(tags, event.tags());
        addAll(tags, event.affectedTables());
        addAll(tags, event.affectedModels());
        addAll(tags, extraTags);
        addAll(tags, extraTables);
        List<String> payloadTags = stringList(event.payload().get("affectedResources"));
        addAll(tags, payloadTags);
        return List.copyOf(tags);
    }

    private static List<String> collectDates(DomainEvent event, Collection<String> extraBizDates) {
        Set<String> dates = new LinkedHashSet<>();
        if (event.bizDate() != null && !event.bizDate().isBlank()) {
            dates.add(event.bizDate().trim());
        }
        addAll(dates, extraBizDates);
        for (String key : List.of("affectedBizDates", "affectedBusinessDates", "bizDates")) {
            Object value = event.payload().get(key);
            if (value instanceof Collection<?> collection) {
                for (Object item : collection) {
                    if (item != null && !String.valueOf(item).isBlank()) {
                        dates.add(String.valueOf(item).trim());
                    }
                }
            } else if (value instanceof String csv && !csv.isBlank()) {
                for (String part : csv.split(",")) {
                    if (!part.isBlank()) {
                        dates.add(part.trim());
                    }
                }
            }
        }
        return List.copyOf(dates);
    }

    private static boolean isWildcard(DomainEvent event) {
        return event.affectedTables().stream().anyMatch("*"::equals);
    }

    private static void addAll(Set<String> target, Collection<String> source) {
        if (source == null) {
            return;
        }
        for (String value : source) {
            if (value != null && !value.isBlank()) {
                target.add(value.trim());
            }
        }
    }

    private static String namespaceOf(DomainEvent event) {
        return event.tenantId() == null || event.tenantId().isBlank() ? "default" : event.tenantId();
    }

    private static String stringValue(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static List<String> stringList(Object value) {
        List<String> result = new ArrayList<>();
        if (value instanceof Collection<?> collection) {
            for (Object item : collection) {
                if (item != null && !String.valueOf(item).isBlank()) {
                    result.add(String.valueOf(item));
                }
            }
        } else if (value instanceof String text && !text.isBlank()) {
            for (String part : text.split(",")) {
                if (!part.isBlank()) {
                    result.add(part.trim());
                }
            }
        }
        return List.copyOf(result);
    }
}
