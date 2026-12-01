package com.trading.blockchain.dto;

import java.math.BigDecimal;

/**
 * 【職責】錢包餘額回應。
 */
public record WalletResponse(
        Long walletId,
        Long accountId,
        String asset,
        BigDecimal balance,
        BigDecimal frozenBalance,
        BigDecimal available
) {
}
