package com.trading.blockchain.blockchain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Case CHAIN-001：Hash 計算穩定且與竄改可偵測。
 */
class BlockHashCalculatorTest {

    @Test
    @DisplayName("CHAIN-001 same payload yields same hash")
    void samePayloadSameHash() {
        String h1 = BlockHashCalculator.calculateHash(1, "0000000000000000", "DEPOSIT 100 USDT", 1000L);
        String h2 = BlockHashCalculator.calculateHash(1, "0000000000000000", "DEPOSIT 100 USDT", 1000L);
        assertThat(h1).isEqualTo(h2).hasSize(64);
    }

    @Test
    @DisplayName("CHAIN-001 tamper changes hash")
    void tamperChangesHash() {
        String h1 = BlockHashCalculator.calculateHash(1, "0000000000000000", "DEPOSIT 100 USDT", 1000L);
        String h2 = BlockHashCalculator.calculateHash(1, "0000000000000000", "DEPOSIT 999 USDT", 1000L);
        assertThat(h1).isNotEqualTo(h2);
    }
}
