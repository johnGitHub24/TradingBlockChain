package com.trading.blockchain.dto;

import java.math.BigDecimal;

/**
 * 【職責】訂單簿單一價位。
 */
public record OrderBookLevel(BigDecimal price, BigDecimal quantity) {
}
