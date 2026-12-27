package com.opsmanager.configuration.cache;

import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CachingConfigurerSupport;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.*;
import org.springframework.data.redis.cache.*;
import org.springframework.data.redis.connection.jedis.JedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.*;

import javax.annotation.PostConstruct;
import java.time.Duration;

/**
 * Configuração do Redis Cache para M5 (Hardening e Entrega).
 * - Cache manager com serializers personalizados
 * - Chaves versionadas para invalidation fácil
 * - TTL configurado por tipo de dado
 */
@Configuration
@EnableCaching
public class RedisCacheConfig extends CachingConfigurerSupport {

    @Bean
    public JedisConnectionFactory jedisConnectionFactory() {
        JedisConnectionFactory factory = new JedisConnectionFactory();
        factory.setHostName("redis");
        factory.setPort(6379);
        factory.setUsePool(true);
        return factory;
    }

    @Bean
    public CacheManager cacheManager(JedisConnectionFactory jedisConnectionFactory) {
        RedisCacheConfiguration config = RedisCacheConfiguration
                .defaultCacheConfiguration()
                .entryTtl(Duration.ofMinutes(30)) // TTL padrão: 30 minutos
                .disableKeyPrefix() // Já usamos chaves versionadas manualmente
                .serializeKeysWith(RedisCacheConfiguration.StringRedisSerializer.serializer())
                .serializeValuesWith(RedisCacheConfiguration
                        .RedisSerializationContext
                        .SerializationBuilder
                        .stringRedisSerializer())
                .computePrefixBeforeSerialization();

        // Configura TTLs específicos por tipo de dado
        // Pendências: 2 min
        // SLA adherence: 5 min
        // Dashboard indicators: 1 min
        config = config.entryTtl(Duration.ofMinutes(30)); // default

        Map<String, RedisCacheConfiguration> specialCacheConfig = new HashMap<>();
        specialCacheConfig.put("pendencias", RedisCacheConfiguration
                .defaultCacheConfiguration()
                .entryTtl(Duration.ofMinutes(2))
                .serializeKeysWith(RedisCacheConfiguration.StringRedisSerializer.serializer())
                .serializeValuesWith(RedisCacheConfiguration
                        .RedisSerializationContext
                        .SerializationBuilder
                        .stringRedisSerializer()));
        specialCacheConfig.put("sla-adherence", RedisCacheConfiguration
                .defaultCacheConfiguration()
                .entryTtl(Duration.ofMinutes(5))
                .serializeKeysWith(RedisCacheConfiguration.StringRedisSerializer.serializer())
                .serializeValuesWith(RedisCacheConfiguration
                        .RedisSerializationContext
                        .SerializationBuilder
                        .stringRedisSerializer()));
        specialCacheConfig.put("dashboard-indicators", RedisCacheConfiguration
                .defaultCacheConfiguration()
                .entryTtl(Duration.ofMinutes(1))
                .serializeKeysWith(RedisCacheConfiguration.StringRedisSerializer.serializer())
                .serializeValuesWith(RedisCacheConfiguration
                        .RedisSerializationContext
                        .SerializationBuilder
                        .stringRedisSerializer()));

        for (Map.Entry<String, RedisCacheConfiguration> entry : specialCacheConfig.entrySet()) {
            config = config.withEntryTtl(entry.getKey(), entry.getValue().getEntryTtl());
        }

        return RedisCacheManager
                .RedisCacheManagerBuilder
                .fromConnectionFactory(jedisConnectionFactory)
                .cacheConfiguration("pendencias", specialCacheConfig.get("pendencias"))
                .cacheConfiguration("sla-adherence", specialCacheConfig.get("sla-adherence"))
                .cacheConfiguration("dashboard-indicators", specialCacheConfig.get("dashboard-indicators"))
                .build();
    }

    @Bean
    public RedisTemplate<String, Object> redisTemplate(JedisConnectionFactory jedisConnectionFactory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(jedisConnectionFactory);
        template.setKeySerializer(new StringRedisSerializer());
        template.setValueSerializer(new GenericJackson2RedisSerializer());
        template.afterPropertiesSet();
        return template;
    }
}