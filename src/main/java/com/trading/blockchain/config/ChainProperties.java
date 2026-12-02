package com.trading.blockchain.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 【職責】鏈上橋接設定：mock（預設，進 check）／web3（本機 Anvil／Hardhat）。
 * <p>【概念】正式環境私鑰不得進 git；本 Demo 僅本機教學。
 */
@ConfigurationProperties(prefix = "trading.chain")
public record ChainProperties(
        String mode,
        String rpcUrl,
        String contractAddress,
        String privateKey,
        int confirmations,
        String assetSymbol
) {
    /**
     * 預設值。
     */
    public ChainProperties {
        if (mode == null || mode.isBlank()) {
            mode = "mock";
        }
        if (confirmations <= 0) {
            confirmations = 1;
        }
        if (assetSymbol == null || assetSymbol.isBlank()) {
            assetSymbol = "ETH";
        }
    }

    /**
     * 是否走 Web3j 真節點。
     */
    public boolean web3Enabled() {
        return "web3".equalsIgnoreCase(mode);
    }
}
