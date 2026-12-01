package com.trading.blockchain.cache;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.trading.blockchain.dto.OrderBookResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;

/**
 * 【職責】Redis 訂單簿快取（trading.redis.enabled=true／docker profile）。
 */
@Component
@ConditionalOnProperty(name = "trading.redis.enabled", havingValue = "true")
public class RedisOrderBookCache implements OrderBookCache {

    private static final String KEY_PREFIX = "ob:";
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    public RedisOrderBookCache(StringRedisTemplate redis, ObjectMapper objectMapper) {
        this.redis = redis;
        this.objectMapper = objectMapper;
    }

    @Override
    public Optional<OrderBookResponse> get(String symbol) {
        String json = redis.opsForValue().get(KEY_PREFIX + symbol);
        if (json == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.readValue(json, OrderBookResponse.class));
        } catch (JsonProcessingException e) {
            return Optional.empty();
        }
    }

    @Override
    public void put(String symbol, OrderBookResponse book) {
        try {
            redis.opsForValue().set(KEY_PREFIX + symbol, objectMapper.writeValueAsString(book), Duration.ofSeconds(5));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("cannot cache order book", e);
        }
    }

    @Override
    public void evict(String symbol) {
        redis.delete(KEY_PREFIX + symbol);
    }
}
