package com.trading.blockchain.blockchain;

/**
 * 【職責】依區塊欄位計算 currentHash（純函式，便於單元測試）。
 * <p>【概念】payload = index + previousHash + transactionData + timestamp。
 */
public final class BlockHashCalculator {

    private BlockHashCalculator() {
    }

    /**
     * 計算區塊雜湊。
     */
    public static String calculateHash(long index, String previousHash, String transactionData, long timestamp) {
        String data = index + previousHash + transactionData + timestamp;
        return HashUtil.sha256(data);
    }
}
