package com.trading.blockchain.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Case WALLET-001：凍結／解凍／消耗。
 */
class WalletTest {

    @Test
    @DisplayName("WALLET-001 freeze reduces available")
    void freezeReducesAvailable() {
        Wallet w = new Wallet(1L, "USDT");
        w.deposit(new BigDecimal("100"));
        w.freeze(new BigDecimal("40"));
        assertThat(w.available()).isEqualByComparingTo("60");
        assertThat(w.getFrozenBalance()).isEqualByComparingTo("40");
    }

    @Test
    @DisplayName("WALLET-001 cannot freeze more than available")
    void cannotOverFreeze() {
        Wallet w = new Wallet(1L, "USDT");
        w.deposit(new BigDecimal("10"));
        assertThatThrownBy(() -> w.freeze(new BigDecimal("11")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
