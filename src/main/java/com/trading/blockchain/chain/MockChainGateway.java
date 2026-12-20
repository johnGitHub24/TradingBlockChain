package com.trading.blockchain.chain;

import com.trading.blockchain.config.ChainProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 【職責】模擬 SimpleWallet：記憶體 balances＋假 txHash；預設供 check／無節點 Demo。
 * <p>【技巧】規則對齊 Solidity：餘額不足／零地址／零金額皆拒絕。
 * <p>【概念】正式接鏈改 {@code trading.chain.mode=web3}。
 */
@Component
@ConditionalOnProperty(name = "trading.chain.mode", havingValue = "mock", matchIfMissing = true)
public class MockChainGateway implements ChainGateway {

    private final Map<String, BigDecimal> balances = new ConcurrentHashMap<>();
    private final AtomicLong nonce = new AtomicLong(1);
    private final ChainProperties properties;

    public MockChainGateway(ChainProperties properties) {
        this.properties = properties;
    }

    /**
     * 轉帳。
     * <p>【技巧】{@code synchronized}：「讀餘額 → 檢查 → 扣款」必須是原子動作（真鏈上由區塊內交易序列保證）；
     * 只靠 ConcurrentHashMap 的單次 get／put 擋不住兩條執行緒同時讀到同一個餘額而超扣。
     */
    @Override
    public synchronized ChainTransferReceipt transfer(String fromAddress, String toAddress, BigDecimal amount) {
        requireAddress(fromAddress);
        requireAddress(toAddress);
        requirePositive(amount);
        String from = normalize(fromAddress);
        String to = normalize(toAddress);
        BigDecimal bal = balances.getOrDefault(from, BigDecimal.ZERO);
        if (bal.compareTo(amount) < 0) {
            throw new IllegalStateException("Insufficient balance");
        }
        balances.put(from, bal.subtract(amount));
        balances.merge(to, amount, BigDecimal::add);
        return new ChainTransferReceipt(nextHash(), true, mode());
    }

    @Override
    public synchronized ChainTransferReceipt deposit(String address, BigDecimal amount) {
        requireAddress(address);
        requirePositive(amount);
        String addr = normalize(address);
        balances.merge(addr, amount, BigDecimal::add);
        return new ChainTransferReceipt(nextHash(), true, mode());
    }

    @Override
    public BigDecimal balanceOf(String address) {
        return balances.getOrDefault(normalize(address), BigDecimal.ZERO);
    }

    @Override
    public String mode() {
        return "mock";
    }

    private String nextHash() {
        long n = nonce.getAndIncrement();
        return String.format("0xmock%058x", n);
    }

    private static String normalize(String address) {
        return address.trim().toLowerCase();
    }

    private static void requireAddress(String address) {
        if (address == null || address.isBlank()
                || "0x0000000000000000000000000000000000000000".equalsIgnoreCase(address.trim())) {
            throw new IllegalArgumentException("Invalid address");
        }
    }

    private static void requirePositive(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Invalid amount");
        }
    }
}
