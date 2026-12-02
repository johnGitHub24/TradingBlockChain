package com.trading.blockchain.domain;

/**
 * 【職責】鏈上轉帳生命週期狀態。
 */
public enum OnChainTransferStatus {
    PENDING,
    SUBMITTED,
    CONFIRMED,
    FAILED
}
