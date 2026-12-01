package com.trading.blockchain.cache;

import com.trading.blockchain.dto.OrderBookResponse;

import java.util.Optional;

/**
 * 【職責】訂單簿快取埠（記憶體或 Redis）。
 */
public interface OrderBookCache {

    Optional<OrderBookResponse> get(String symbol);

    void put(String symbol, OrderBookResponse book);

    void evict(String symbol);
}
