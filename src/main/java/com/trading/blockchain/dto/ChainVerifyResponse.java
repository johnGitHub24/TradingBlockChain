package com.trading.blockchain.dto;

/**
 * 【職責】區塊鏈完整性驗證結果。
 */
public record ChainVerifyResponse(boolean valid, long blockCount, String message) {
}
