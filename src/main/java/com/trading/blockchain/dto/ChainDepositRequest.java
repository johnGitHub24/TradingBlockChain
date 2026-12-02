package com.trading.blockchain.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * 【職責】教學鏈上入金（對應 SimpleWallet.deposit）。
 */
public record ChainDepositRequest(
        @NotNull Long accountId,
        @NotNull @DecimalMin(value = "0.000000000000000001", inclusive = true) BigDecimal amount
) {
}
