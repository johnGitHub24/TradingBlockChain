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

/**
 * 【職責】Hash Chain 區塊：串接 previousHash → currentHash。
 * <p>【概念】教學用鏈，非公鏈共識；竄改任一區塊會使後續驗證失敗。
 */
@Entity
@Table(name = "blocks")
@Getter
@Setter
@NoArgsConstructor(access = lombok.AccessLevel.PROTECTED)
public class Block {

    public static final String GENESIS_HASH = "0000000000000000";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "block_index", nullable = false, unique = true)
    private long blockIndex;

    @Column(name = "previous_hash", nullable = false, length = 64)
    private String previousHash;

    @Column(name = "current_hash", nullable = false, length = 64)
    private String currentHash;

    @Column(name = "transaction_data", nullable = false, length = 1024)
    private String transactionData;

    @Column(nullable = false)
    private long timestamp;

    /**
     * 建立區塊（currentHash 由呼叫端計算後寫入）。
     */
    public Block(long blockIndex, String previousHash, String currentHash, String transactionData, long timestamp) {
        this.blockIndex = blockIndex;
        this.previousHash = previousHash;
        this.currentHash = currentHash;
        this.transactionData = transactionData;
        this.timestamp = timestamp;
    }
}
