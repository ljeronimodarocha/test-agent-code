package com.estudo.catalog.config;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.jsontype.impl.LaissezFaireSubTypeValidator;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.interceptor.KeyGenerator;
import org.springframework.cache.support.NoOpCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;

import java.time.Duration;

/**
 * Cache Redis para a leitura do catalogo (extra didatico da Fase 2 / Task 02).
 * TTL curto (60s) para manter o estudo simples. Serialization JSON com type
 * info (records nao sao Serializable, o padrao JDK falha com "Cannot serialize").
 *
 * Toggle para o load test (Fase 5 / Task 05): `catalog.cache.enabled=true`
 * (default) usa o RedisCacheManager; `=false` troca por NoOpCacheManager
 * (cache desligado) para comparar cache ativo vs inativo.
 */
@Configuration
@EnableCaching
public class CacheConfig {

    public static final String CACHE_PRODUCTS = "products";

    @Bean
    @ConditionalOnProperty(name = "catalog.cache.enabled", havingValue = "true", matchIfMissing = true)
    public RedisCacheManager cacheManager(RedisConnectionFactory connectionFactory) {
        ObjectMapper mapper = new ObjectMapper();
        // EVERYTHING (nao NON_FINAL): records sao finais e nao receberiam type id
        // na raiz -> deserializacao falha com "missing type id property '@class'".
        mapper.activateDefaultTyping(LaissezFaireSubTypeValidator.instance,
                ObjectMapper.DefaultTyping.EVERYTHING, JsonTypeInfo.As.PROPERTY);
        GenericJackson2JsonRedisSerializer serializer = new GenericJackson2JsonRedisSerializer(mapper);
        RedisCacheConfiguration config = RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(Duration.ofSeconds(60))
                .disableCachingNullValues()
                .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(serializer));
        return RedisCacheManager.builder(connectionFactory)
                .cacheDefaults(config)
                .build();
    }

    /** Cache desligado (NoOp) quando `catalog.cache.enabled=false` — usado no
     *  load test da Fase 5 / Task 05 para medir o catalogo sem cache. */
    @Bean
    @ConditionalOnProperty(name = "catalog.cache.enabled", havingValue = "false")
    public CacheManager noOpCacheManager() {
        return new NoOpCacheManager();
    }

    /** Chave de cache para a listagem paginada. */
    @Bean
    public KeyGenerator productListKeyGenerator() {
        return (target, method, params) -> {
            int page = params.length > 0 ? ((Number) params[0]).intValue() : 0;
            int size = params.length > 1 ? ((Number) params[1]).intValue() : 20;
            return "page:" + page + ":size:" + size;
        };
    }
}