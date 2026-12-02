package com.trading.blockchain.chain;

import com.trading.blockchain.config.ChainProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * CHAIN-MOCK-001：SimpleWallet 規則在 mock gateway 對齊。
 */
class MockChainGatewayTest {

    private MockChainGateway gateway;

    @BeforeEach
    void setUp() {
        gateway = new MockChainGateway(new ChainProperties(
                "mock", "http://127.0.0.1:8545", "", "", 1, "ETH"));
    }

    @Test
    @DisplayName("CHAIN-MOCK-001 deposit then transfer updates balances")
    void depositAndTransfer() {
        String alice = DemoAddressBook.addressOf(1);
        String bob = DemoAddressBook.addressOf(2);
        gateway.deposit(alice, new BigDecimal("100"));
        ChainTransferReceipt receipt = gateway.transfer(alice, bob, new BigDecimal("40"));
        assertThat(receipt.txHash()).startsWith("0xmock");
        assertThat(receipt.confirmed()).isTrue();
        assertThat(gateway.balanceOf(alice)).isEqualByComparingTo("60");
        assertThat(gateway.balanceOf(bob)).isEqualByComparingTo("40");
    }

    @Test
    @DisplayName("CHAIN-MOCK-002 insufficient balance rejected")
    void insufficient() {
        String alice = DemoAddressBook.addressOf(1);
        String bob = DemoAddressBook.addressOf(2);
        gateway.deposit(alice, new BigDecimal("10"));
        assertThatThrownBy(() -> gateway.transfer(alice, bob, new BigDecimal("11")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Insufficient");
    }
}
