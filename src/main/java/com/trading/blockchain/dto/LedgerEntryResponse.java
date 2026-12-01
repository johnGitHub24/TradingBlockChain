package com.trading.blockchain.dto;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * 【職責】帳本分錄回應。
 */
public record LedgerEntryResponse(
        Long id,
        Long accountId,
        String asset,
        BigDecimal amount,
        String referenceId,
        String memo,
        Instant createdAt
) {
}
