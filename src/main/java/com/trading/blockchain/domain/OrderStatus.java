package com.trading.blockchain.domain;

/**
 * 【職責】委託生命週期狀態。
 */
public enum OrderStatus {
    OPEN,
    PARTIALLY_FILLED,
    FILLED,
    CANCELLED
}
