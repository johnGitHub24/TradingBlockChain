package com.trading.blockchain.dto;

import com.trading.blockchain.domain.OnChainTransfer;
import com.trading.blockchain.domain.OnChainTransferStatus;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * 【職責】鏈上轉帳 API 回應。
 */
public record TransferResponse(
        String transferId,
        OnChainTransferStatus status,
        String txHash,
        Long fromAccountId,
        Long toAccountId,
        String fromAddress,
        String toAddress,
        BigDecimal amount,
        String asset,
        String chainMode,
        Instant createdAt,
        Instant confirmedAt,
        String failureReason
) {
    /**
     * 由實體組裝。
     */
    public static TransferResponse from(OnChainTransfer t, String chainMode) {
        return new TransferResponse(
                t.getTransferId(),
                t.getStatus(),
                t.getTxHash(),
                t.getFromAccountId(),
                t.getToAccountId(),
                t.getFromAddress(),
                t.getToAddress(),
                t.getAmount(),
                t.getAsset(),
                chainMode,
                t.getCreatedAt(),
                t.getConfirmedAt(),
                t.getFailureReason());
    }
}
