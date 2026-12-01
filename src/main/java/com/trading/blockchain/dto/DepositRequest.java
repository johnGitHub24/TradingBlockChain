package com.trading.blockchain.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * 【職責】模擬入金請求。
 */
public record DepositRequest(
        @NotNull Long accountId,
        @NotBlank String asset,
        @NotNull @DecimalMin("0.00000001") BigDecimal amount
) {
}
