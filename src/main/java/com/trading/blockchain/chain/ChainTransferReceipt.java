package com.trading.blockchain.chain;

/**
 * 【職責】鏈上送出結果：txHash＋是否已視為確認（mock 立即確認）。
 */
public record ChainTransferReceipt(String txHash, boolean confirmed, String mode) {
}
