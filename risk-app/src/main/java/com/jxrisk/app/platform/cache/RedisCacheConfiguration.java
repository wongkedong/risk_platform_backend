package com.jxrisk.app.platform.cache;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jxdatamid.spi.infra.ResultCacheSpi;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

/**
 * Redis cache provider wiring active only when {@code platform.cache.provider=redis}.
 * Replaces the default {@link CaffeineResultCache} with {@link RedisResultCache} and
 * registers the Pub/Sub listener for cross-node {@code DomainEvent} cache invalidation.
 */
@Configuration("redisCacheConfiguration")
@ConditionalOnProperty(prefix = "platform.cache", name = "provider", havingValue = "redis")
public class RedisCacheConfiguration {

    @Bean
    @ConditionalOnMissingBean(ResultCacheSpi.class)
    public ResultCacheSpi redisResultCache(StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        return new RedisResultCache(redisTemplate, objectMapper);
    }

    @Bean
    public CacheInvalidationBroadcaster cacheInvalidationBroadcaster(StringRedisTemplate redisTemplate,
                                                                     ResultCacheSpi resultCache) {
        return new CacheInvalidationBroadcaster(redisTemplate, resultCache, new ObjectMapper());
    }

    @Bean
    public RedisMessageListenerContainer cacheInvalidationListenerContainer(
            RedisConnectionFactory connectionFactory,
            CacheInvalidationBroadcaster broadcaster) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);
        container.addMessageListener(broadcaster, new ChannelTopic(CacheInvalidationBroadcaster.CHANNEL));
        return container;
    }
}
