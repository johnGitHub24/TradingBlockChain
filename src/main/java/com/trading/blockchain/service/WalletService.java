package com.trading.blockchain.service;

import com.trading.blockchain.domain.Wallet;
import com.trading.blockchain.dto.WalletResponse;
import com.trading.blockchain.repository.WalletRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * 【職責】錢包餘額查詢與取得／建立。
 */
@Service
public class WalletService {

    private final WalletRepository walletRepository;

    public WalletService(WalletRepository walletRepository) {
        this.walletRepository = walletRepository;
    }

    /**
     * 取得或建立錢包。
     */
    @Transactional
    public Wallet getOrCreate(Long accountId, String asset) {
        return walletRepository.findByAccountIdAndAsset(accountId, asset)
                .orElseGet(() -> walletRepository.save(new Wallet(accountId, asset)));
    }

    /**
     * 查單一錢包。
     */
    @Transactional(readOnly = true)
    public WalletResponse getWallet(Long walletId) {
        Wallet w = walletRepository.findById(walletId)
                .orElseThrow(() -> new IllegalArgumentException("wallet not found"));
        return toResponse(w);
    }

    /**
     * 帳戶下所有錢包。
     */
    @Transactional(readOnly = true)
    public List<WalletResponse> listByAccount(Long accountId) {
        return walletRepository.findByAccountId(accountId).stream().map(this::toResponse).toList();
    }

    /**
     * 凍結。
     */
    @Transactional
    public void freeze(Long accountId, String asset, BigDecimal amount) {
        Wallet w = getOrCreate(accountId, asset);
        w.freeze(amount);
        walletRepository.save(w);
    }

    /**
     * 解凍。
     */
    @Transactional
    public void unfreeze(Long accountId, String asset, BigDecimal amount) {
        Wallet w = getOrCreate(accountId, asset);
        w.unfreeze(amount);
        walletRepository.save(w);
    }

    WalletResponse toResponse(Wallet w) {
        return new WalletResponse(
                w.getId(), w.getAccountId(), w.getAsset(),
                w.getBalance(), w.getFrozenBalance(), w.available());
    }
}
