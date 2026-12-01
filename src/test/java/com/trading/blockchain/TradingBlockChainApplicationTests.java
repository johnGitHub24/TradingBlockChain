package com.trading.blockchain;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * 應用情境載入（整合標籤）。
 */
@SpringBootTest
@ActiveProfiles("test")
@Tag("integration")
class TradingBlockChainApplicationTests {

    @Test
    void contextLoads() {
    }
}
