package com.trading.blockchain.cache;

import com.trading.blockchain.dto.OrderBookResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 【職責】預設記憶體訂單簿快取（不必 Redis）。
 */
@Component
@ConditionalOnProperty(name = "trading.redis.enabled", havingValue = "false", matchIfMissing = true)
public class InMemoryOrderBookCache implements OrderBookCache {

    private final ConcurrentHashMap<String, OrderBookResponse> store = new ConcurrentHashMap<>();

    @Override
    public Optional<OrderBookResponse> get(String symbol) {
        return Optional.ofNullable(store.get(symbol));
    }

    @Override
    public void put(String symbol, OrderBookResponse book) {
        store.put(symbol, book);
    }

    @Override
    public void evict(String symbol) {
        store.remove(symbol);
    }
}
