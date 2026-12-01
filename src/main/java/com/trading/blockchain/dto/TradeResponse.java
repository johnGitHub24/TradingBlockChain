package com.trading.blockchain.dto;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * 【職責】成交回應。
 */
public record TradeResponse(
        Long tradeId,
        String symbol,
        Long buyOrderId,
        Long sellOrderId,
        BigDecimal price,
        BigDecimal quantity,
        Instant createdAt
) {
}
