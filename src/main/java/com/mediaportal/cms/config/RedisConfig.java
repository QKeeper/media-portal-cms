package com.mediaportal.cms.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.mediaportal.cms.article.dto.ArticleResponse;
import com.mediaportal.cms.common.CacheNames;
import com.mediaportal.cms.podcast.dto.PodcastResponse;
import com.mediaportal.cms.video.dto.VideoResponse;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.Jackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.time.Clock;
import java.time.Duration;
import java.util.Map;

@Configuration
@EnableCaching
public class RedisConfig {

    private static final Duration DEFAULT_TTL = Duration.ofMinutes(10);

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public RedisCacheManager cacheManager(RedisConnectionFactory connectionFactory) {
        ObjectMapper objectMapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        RedisCacheConfiguration defaultConfig = RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(DEFAULT_TTL)
                .disableCachingNullValues()
                .serializeKeysWith(RedisSerializationContext.SerializationPair.fromSerializer(new StringRedisSerializer()));

        Map<String, RedisCacheConfiguration> cacheConfigurations = Map.of(
                CacheNames.ARTICLES, jsonCacheConfig(defaultConfig, objectMapper, ArticleResponse.class),
                CacheNames.VIDEOS, jsonCacheConfig(defaultConfig, objectMapper, VideoResponse.class),
                CacheNames.PODCASTS, jsonCacheConfig(defaultConfig, objectMapper, PodcastResponse.class)
        );

        return RedisCacheManager.builder(connectionFactory)
                .cacheDefaults(defaultConfig)
                .withInitialCacheConfigurations(cacheConfigurations)
                .build();
    }

    private <T> RedisCacheConfiguration jsonCacheConfig(
            RedisCacheConfiguration baseConfig,
            ObjectMapper objectMapper,
            Class<T> type
    ) {
        Jackson2JsonRedisSerializer<T> serializer = new Jackson2JsonRedisSerializer<>(objectMapper, type);
        return baseConfig.serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(serializer));
    }
}
