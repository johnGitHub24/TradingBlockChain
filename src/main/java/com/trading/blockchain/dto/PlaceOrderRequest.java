package com.trading.blockchain.dto;

import com.trading.blockchain.domain.OrderSide;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * 【職責】建立限價委託請求。
 */
public record PlaceOrderRequest(
        @NotNull Long accountId,
        @NotBlank String symbol,
        @NotNull OrderSide side,
        @NotNull @DecimalMin("0.00000001") BigDecimal price,
        @NotNull @DecimalMin("0.00000001") BigDecimal quantity
) {
}
