package com.trading.blockchain.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 【職責】登入請求。
 */
public record LoginRequest(@NotBlank String username, @NotBlank String password) {
}
