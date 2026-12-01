package com.trading.blockchain.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * 【職責】雙式記帳分錄列：借方或貸方金額（其一為零）。
 * <p>【概念】歷史分錄不可任意修改；更正只能追加反向分錄。
 * <p>【技巧】amount &gt; 0 為借、&lt; 0 為貸（教學簡化）；同一 reference 的借貸絕對值須相等。
 */
@Entity
@Table(name = "ledger_entries")
@Getter
@Setter
@NoArgsConstructor(access = lombok.AccessLevel.PROTECTED)
public class LedgerEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "account_id", nullable = false)
    private Long accountId;

    @Column(nullable = false, length = 16)
    private String asset;

    /** 正＝借（增加）、負＝貸（減少）。 */
    @Column(nullable = false, precision = 24, scale = 8)
    private BigDecimal amount;

    @Column(name = "reference_id", nullable = false, length = 64)
    private String referenceId;

    @Column(nullable = false, length = 64)
    private String memo;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    /**
     * 建立分錄。
     */
    public LedgerEntry(Long accountId, String asset, BigDecimal amount, String referenceId, String memo) {
        this.accountId = accountId;
        this.asset = asset;
        this.amount = amount;
        this.referenceId = referenceId;
        this.memo = memo;
    }
}
