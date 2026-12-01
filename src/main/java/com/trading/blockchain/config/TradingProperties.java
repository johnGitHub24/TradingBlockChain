package com.trading.blockchain.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

/**
 * 【職責】交易／風控設定綁定。
 */
@ConfigurationProperties(prefix = "trading")
public record TradingProperties(Risk risk, Matching matching) {

    /**
     * 風控上限。
     */
    public record Risk(BigDecimal maxOrderNotional, BigDecimal minOrderQuantity) {
    }

    /**
     * 撮合預設。
     */
    public record Matching(String defaultSymbol, String quoteAsset) {
    }
}
