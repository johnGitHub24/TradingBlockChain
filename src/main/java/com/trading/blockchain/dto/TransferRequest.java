package com.trading.blockchain.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * 【職責】鏈上轉帳 API 請求：以帳戶 ID 表達（from 由登入者擁有權決定，非盲信 0x 字串）。
 */
public record TransferRequest(
        @NotNull Long fromAccountId,
        @NotNull Long toAccountId,
        @NotNull @DecimalMin(value = "0.000000000000000001", inclusive = true) BigDecimal amount
) {
}
