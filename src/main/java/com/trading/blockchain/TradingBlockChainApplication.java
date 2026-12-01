package com.trading.blockchain;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration;
import org.springframework.boot.autoconfigure.data.redis.RedisReactiveAutoConfiguration;
import org.springframework.boot.autoconfigure.data.redis.RedisRepositoriesAutoConfiguration;

/**
 * 【職責】TradingBlockChain 啟動入口：撮合引擎 × Hash Chain 帳本 × 風控 Demo。
 * <p>【概念】Modular Monolith；預設排除 Redis 自動設定（{@code trading.redis.enabled=true} 時由 {@code RedisConfig} 手動接）。
 * <p>【邊界】請用 Gradle {@code bootRun}，勿對本類綠箭頭直跑（見 scripts/intellij-run.properties）。
 */
@SpringBootApplication(exclude = {
        RedisAutoConfiguration.class,
        RedisRepositoriesAutoConfiguration.class,
        RedisReactiveAutoConfiguration.class
})
public class TradingBlockChainApplication {

    /**
     * 啟動 Spring Boot。
     *
     * @param args 命令列參數
     */
    public static void main(String[] args) {
        SpringApplication.run(TradingBlockChainApplication.class, args);
    }
}
