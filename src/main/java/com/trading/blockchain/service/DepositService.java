package com.trading.blockchain.service;

import com.trading.blockchain.domain.Wallet;
import com.trading.blockchain.dto.DepositRequest;
import com.trading.blockchain.dto.WalletResponse;
import com.trading.blockchain.repository.TradingAccountRepository;
import com.trading.blockchain.repository.WalletRepository;
import com.trading.blockchain.outbox.OutboxService;
import com.trading.blockchain.security.AccountOwnershipGuard;
import com.trading.blockchain.service.DoubleEntryLedgerService.LedgerLineDraft;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * 【職責】模擬入金：更新錢包＋雙式記帳＋上鏈。
 * <p>【技巧】系統金庫帳戶用 accountId=0 表示外部資金來源（教學用）。
 */
@Service
public class DepositService {

    public static final long SYSTEM_TREASURY_ACCOUNT_ID = 0L;

    private final TradingAccountRepository tradingAccountRepository;
    private final WalletRepository walletRepository;
    private final WalletService walletService;
    private final DoubleEntryLedgerService ledgerService;
    private final AuditService auditService;
    private final AccountOwnershipGuard ownershipGuard;
    private final OutboxService outboxService;
    private final BlockchainLedgerService blockchainLedgerService;

    public DepositService(TradingAccountRepository tradingAccountRepository,
                          WalletRepository walletRepository,
                          WalletService walletService,
                          DoubleEntryLedgerService ledgerService,
                          AuditService auditService,
                          AccountOwnershipGuard ownershipGuard,
                          OutboxService outboxService,
                          BlockchainLedgerService blockchainLedgerService) {
        this.blockchainLedgerService = blockchainLedgerService;
        this.tradingAccountRepository = tradingAccountRepository;
        this.walletRepository = walletRepository;
        this.walletService = walletService;
        this.ledgerService = ledgerService;
        this.auditService = auditService;
        this.ownershipGuard = ownershipGuard;
        this.outboxService = outboxService;
    }

    /**
     * 入金。
     * <p>【技巧】先取鏈寫入鎖再讀錢包（鎖順序：鏈鎖 → 錢包），與下單併發時讀到的是最新 balance，不會樂觀鎖衝突。
     */
    @Transactional
    public WalletResponse deposit(DepositRequest request) {
        ownershipGuard.requireOwnsAccount(request.accountId());
        blockchainLedgerService.lockChain();
        tradingAccountRepository.findById(request.accountId())
                .orElseThrow(() -> new IllegalArgumentException("account not found"));
        Wallet wallet = walletService.getOrCreate(request.accountId(), request.asset().toUpperCase());
        wallet.deposit(request.amount());
        walletRepository.save(wallet);

        String ref = "DEP-" + UUID.randomUUID();
        BigDecimal amt = request.amount();
        ledgerService.post(List.of(
                new LedgerLineDraft(request.accountId(), wallet.getAsset(), amt, "deposit credit"),
                new LedgerLineDraft(SYSTEM_TREASURY_ACCOUNT_ID, wallet.getAsset(), amt.negate(), "treasury debit")
        ), ref, "DEPOSIT " + amt + " " + wallet.getAsset() + " account=" + request.accountId());

        auditService.record(request.accountId(), "DEPOSIT", ref + " " + amt + " " + wallet.getAsset());
        outboxService.enqueue("deposits", ref, "DEPOSIT " + amt + " " + wallet.getAsset()
                + " account=" + request.accountId());
        return walletService.toResponse(wallet);
    }
}
