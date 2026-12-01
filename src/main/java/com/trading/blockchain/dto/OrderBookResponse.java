package com.trading.blockchain.dto;

import java.util.List;

/**
 * 【職責】訂單簿快照。
 */
public record OrderBookResponse(String symbol, List<OrderBookLevel> bids, List<OrderBookLevel> asks) {
}
