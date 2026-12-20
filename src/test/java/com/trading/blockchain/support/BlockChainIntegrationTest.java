package com.trading.blockchain.support;

import org.junit.jupiter.api.Tag;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 【職責】風險情境整合測試的組合註解：真 H2＋MockMvc＋{@code test} profile＋{@code integration} tag。
 * <p>【技巧】設定與既有 {@code TradingFlowIntegrationTest} 等類別完全相同，TestContext 快取可共用同一個 context，
 * 不會每個類別各起一次 Spring。
 * <p>【概念】EOS {@code testing.md} §風險情境測試：四類情境都是整合層變形，跑真 DB 才看得到鎖與唯一索引。
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Tag("integration")
public @interface BlockChainIntegrationTest {
}
