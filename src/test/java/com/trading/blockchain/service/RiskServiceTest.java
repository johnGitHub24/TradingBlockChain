package com.trading.blockchain.service;

import com.trading.blockchain.config.TradingProperties;
import com.trading.blockchain.domain.AccountStatus;
import com.trading.blockchain.domain.OrderSide;
import com.trading.blockchain.domain.TradingAccount;
import com.trading.blockchain.domain.Wallet;
import com.trading.blockchain.repository.TradingAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

/**
 * Case RISK-001：餘額與名目風控。
 */
@ExtendWith(MockitoExtension.class)
class RiskServiceTest {

    @Mock
    TradingAccountRepository tradingAccountRepository;
    @Mock
    WalletService walletService;

    RiskService riskService;

    @BeforeEach
    void setUp() {
        TradingProperties props = new TradingProperties(
                new TradingProperties.Risk(new BigDecimal("1000000"), new BigDecimal("0.0001")),
                new TradingProperties.Matching("BTC-USDT", "USDT"));
        riskService = new RiskService(props, tradingAccountRepository, walletService);
    }

    @Test
    @DisplayName("RISK-001 buy freezes quote notional")
    void buyFreezeSpec() {
        TradingAccount acc = new TradingAccount(9L);
        acc.setId(1L);
        acc.setStatus(AccountStatus.ACTIVE);
        when(tradingAccountRepository.findById(1L)).thenReturn(Optional.of(acc));
        Wallet usdt = new Wallet(1L, "USDT");
        usdt.deposit(new BigDecimal("10000"));
        when(walletService.getOrCreate(1L, "USDT")).thenReturn(usdt);

        var spec = riskService.validateAndFreezeSpec(
                1L, "BTC-USDT", OrderSide.BUY, new BigDecimal("50000"), new BigDecimal("0.1"));
        assertThat(spec.asset()).isEqualTo("USDT");
        assertThat(spec.amount()).isEqualByComparingTo("5000.00000000");
    }

    @Test
    @DisplayName("RISK-001 rejects insufficient balance")
    void insufficient() {
        TradingAccount acc = new TradingAccount(9L);
        acc.setId(1L);
        when(tradingAccountRepository.findById(1L)).thenReturn(Optional.of(acc));
        Wallet usdt = new Wallet(1L, "USDT");
        usdt.deposit(new BigDecimal("1"));
        when(walletService.getOrCreate(1L, "USDT")).thenReturn(usdt);

        assertThatThrownBy(() -> riskService.validateAndFreezeSpec(
                1L, "BTC-USDT", OrderSide.BUY, new BigDecimal("50000"), new BigDecimal("0.1")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("insufficient");
    }
}
