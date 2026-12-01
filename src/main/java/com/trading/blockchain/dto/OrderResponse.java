package com.trading.blockchain.dto;

import com.trading.blockchain.domain.OrderSide;
import com.trading.blockchain.domain.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * 【職責】委託回應。
 */
public record OrderResponse(
        Long orderId,
        Long accountId,
        String symbol,
        OrderSide side,
        BigDecimal price,
        BigDecimal quantity,
        BigDecimal filledQuantity,
        BigDecimal remaining,
        OrderStatus status,
        Instant createdAt
) {
}
