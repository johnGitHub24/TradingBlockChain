package com.trading.blockchain.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * 【職責】鏈上轉帳單：對應 Smart Contract Transfer 與後端帳本 reference。
 * <p>【技巧】JPA Entity 用 class＋Lombok；勿 record／@Data。
 * <p>【概念】txHash 為鏈上收據；帳本借貸在 CONFIRMED 後寫入。
 */
@Entity
@Table(name = "on_chain_transfers")
@Getter
@Setter
@NoArgsConstructor(access = lombok.AccessLevel.PROTECTED)
public class OnChainTransfer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String transferId;

    @Column(nullable = false)
    private Long fromAccountId;

    @Column(nullable = false)
    private Long toAccountId;

    @Column(nullable = false, length = 80)
    private String fromAddress;

    @Column(nullable = false, length = 80)
    private String toAddress;

    @Column(nullable = false, precision = 36, scale = 18)
    private BigDecimal amount;

    @Column(nullable = false, length = 16)
    private String asset;

    @Column(length = 100)
    private String txHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private OnChainTransferStatus status;

    @Column(length = 512)
    private String failureReason;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant confirmedAt;

    @Version
    private Long version;

    /**
     * 建立 PENDING 轉帳。
     */
    public OnChainTransfer(String transferId, Long fromAccountId, Long toAccountId,
                           String fromAddress, String toAddress,
                           BigDecimal amount, String asset) {
        this.transferId = transferId;
        this.fromAccountId = fromAccountId;
        this.toAccountId = toAccountId;
        this.fromAddress = fromAddress;
        this.toAddress = toAddress;
        this.amount = amount;
        this.asset = asset;
        this.status = OnChainTransferStatus.PENDING;
        this.createdAt = Instant.now();
    }

    /**
     * 標記已送鏈。
     */
    public void markSubmitted(String hash) {
        this.txHash = hash;
        this.status = OnChainTransferStatus.SUBMITTED;
    }

    /**
     * 標記已確認。
     */
    public void markConfirmed() {
        this.status = OnChainTransferStatus.CONFIRMED;
        this.confirmedAt = Instant.now();
    }

    /**
     * 標記失敗。
     */
    public void markFailed(String reason) {
        this.status = OnChainTransferStatus.FAILED;
        this.failureReason = reason == null ? "unknown" : reason;
    }
}
