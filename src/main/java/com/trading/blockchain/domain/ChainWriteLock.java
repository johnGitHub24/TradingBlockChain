package com.trading.blockchain.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 【職責】Hash Chain 寫入鎖：全表只有一列（id=1），任何會加區塊／動錢包的交易先對它 {@code SELECT ... FOR UPDATE}。
 * <p>【技巧】不能直接鎖「目前鏈尾那一列」：兩個交易都鎖到舊鏈尾，前者 commit 後後者拿到的仍是舊鏈尾，
 * 一樣算出相同的 next index（{@code ORDER BY ... LIMIT 1} 不會因為等鎖而重新評估）；空鏈時更沒有列可鎖。
 * 固定一列當互斥鎖，才能讓「讀鏈尾 → 算 hash → 寫新區塊」整段序列化。
 * <p>【概念】Hash Chain 本質上就是單一序列（每塊都指向上一塊），寫入只能一個接一個；
 * 鎖在 commit／rollback 時由資料庫自動釋放，多個應用程式實例共用同一個 DB 時也成立。
 */
@Entity
@Table(name = "chain_write_lock")
@Getter
@Setter
@NoArgsConstructor(access = lombok.AccessLevel.PROTECTED)
public class ChainWriteLock {

    /** 唯一那一列的主鍵。 */
    public static final long SINGLETON_ID = 1L;

    @Id
    private Long id;

    @Column(nullable = false, length = 32)
    private String name;

    /**
     * 建立唯一那一列。
     */
    public static ChainWriteLock singleton() {
        ChainWriteLock lock = new ChainWriteLock();
        lock.id = SINGLETON_ID;
        lock.name = "hash-chain";
        return lock;
    }
}
