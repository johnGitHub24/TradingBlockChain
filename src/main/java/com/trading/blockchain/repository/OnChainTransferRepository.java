package com.trading.blockchain.repository;

import com.trading.blockchain.domain.OnChainTransfer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * 【職責】鏈上轉帳單持久化。
 */
public interface OnChainTransferRepository extends JpaRepository<OnChainTransfer, Long> {

    /**
     * 依業務 transferId 查詢。
     */
    Optional<OnChainTransfer> findByTransferId(String transferId);

    /**
     * 依 txHash 查詢。
     */
    Optional<OnChainTransfer> findByTxHash(String txHash);
}
