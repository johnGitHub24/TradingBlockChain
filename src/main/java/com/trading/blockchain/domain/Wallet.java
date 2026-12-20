package com.trading.blockchain.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * 【職責】資產錢包：可用餘額＋凍結餘額。
 * <p>【技巧】改餘額的交易先取鏈寫入鎖（{@code BlockchainLedgerService#lockChain}）再讀錢包，併發請求依序看到最新餘額；
 * 樂觀鎖 {@code @Version} 是第二道防線，擋任何繞過鏈鎖的超賣／超扣；禁止直接改歷史 ledger。
 * <p>【概念】買單凍結 quote（USDT）；賣單凍結 base（BTC）；成交後解凍並轉帳。
 */
@Entity
@Table(name = "wallets", uniqueConstraints = @UniqueConstraint(columnNames = {"account_id", "asset"}))
@Getter
@Setter
@NoArgsConstructor(access = lombok.AccessLevel.PROTECTED)
public class Wallet {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "account_id", nullable = false)
    private Long accountId;

    @Column(nullable = false, length = 16)
    private String asset;

    @Column(nullable = false, precision = 24, scale = 8)
    private BigDecimal balance = BigDecimal.ZERO;

    @Column(name = "frozen_balance", nullable = false, precision = 24, scale = 8)
    private BigDecimal frozenBalance = BigDecimal.ZERO;

    @Version
    private Long version;

    /**
     * 建立零餘額錢包。
     *
     * @param accountId 帳戶
     * @param asset     資產代碼
     */
    public Wallet(Long accountId, String asset) {
        this.accountId = accountId;
        this.asset = asset;
    }

    /**
     * 可用餘額（未凍結）。
     */
    public BigDecimal available() {
        return balance.subtract(frozenBalance);
    }

    /**
     * 入金：增加可用餘額。
     */
    public void deposit(BigDecimal amount) {
        requirePositive(amount);
        this.balance = this.balance.add(amount);
    }

    /**
     * 凍結資產（掛單）。
     */
    public void freeze(BigDecimal amount) {
        requirePositive(amount);
        if (available().compareTo(amount) < 0) {
            throw new IllegalArgumentException("insufficient available balance for " + asset);
        }
        this.frozenBalance = this.frozenBalance.add(amount);
    }

    /**
     * 解凍（取消／剩餘）。
     */
    public void unfreeze(BigDecimal amount) {
        requirePositive(amount);
        if (frozenBalance.compareTo(amount) < 0) {
            throw new IllegalStateException("cannot unfreeze more than frozen for " + asset);
        }
        this.frozenBalance = this.frozenBalance.subtract(amount);
    }

    /**
     * 自凍結扣減並移出錢包（成交付出）。
     */
    public void consumeFrozen(BigDecimal amount) {
        requirePositive(amount);
        if (frozenBalance.compareTo(amount) < 0 || balance.compareTo(amount) < 0) {
            throw new IllegalStateException("cannot consume frozen for " + asset);
        }
        this.frozenBalance = this.frozenBalance.subtract(amount);
        this.balance = this.balance.subtract(amount);
    }

    /**
     * 直接增加可用（成交收到）。
     */
    public void credit(BigDecimal amount) {
        requirePositive(amount);
        this.balance = this.balance.add(amount);
    }

    private static void requirePositive(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
    }
}
