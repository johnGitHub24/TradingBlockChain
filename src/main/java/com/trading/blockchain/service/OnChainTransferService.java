package com.trading.blockchain.service;

import com.trading.blockchain.chain.ChainGateway;
import com.trading.blockchain.chain.ChainTransferReceipt;
import com.trading.blockchain.chain.DemoAddressBook;
import com.trading.blockchain.config.ChainProperties;
import com.trading.blockchain.config.TradingProperties;
import com.trading.blockchain.domain.OnChainTransfer;
import com.trading.blockchain.dto.ChainDepositRequest;
import com.trading.blockchain.dto.TransferRequest;
import com.trading.blockchain.dto.TransferResponse;
import com.trading.blockchain.repository.OnChainTransferRepository;
import com.trading.blockchain.repository.TradingAccountRepository;
import com.trading.blockchain.security.AccountOwnershipGuard;
import com.trading.blockchain.service.DoubleEntryLedgerService.LedgerLineDraft;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * 【職責】鏈上轉帳編排：授權 → 風控 → Smart Contract → 確認 → 雙式帳本／Hash Chain／Audit。
 * <p>【技巧】from 地址由 fromAccountId 對照產生，禁止客戶端偽造付款方。
 * <p>【概念】對齊 SPEC 六步：API → 驗證 → 合約 → 確認 → Ledger → Hash Chain。
 */
@Service
public class OnChainTransferService {

    private final OnChainTransferRepository transferRepository;
    private final TradingAccountRepository tradingAccountRepository;
    private final ChainGateway chainGateway;
    private final ChainProperties chainProperties;
    private final TradingProperties tradingProperties;
    private final AccountOwnershipGuard ownershipGuard;
    private final DoubleEntryLedgerService ledgerService;
    private final AuditService auditService;
    private final BlockchainLedgerService blockchainLedgerService;

    public OnChainTransferService(OnChainTransferRepository transferRepository,
                                  TradingAccountRepository tradingAccountRepository,
                                  ChainGateway chainGateway,
                                  ChainProperties chainProperties,
                                  TradingProperties tradingProperties,
                                  AccountOwnershipGuard ownershipGuard,
                                  DoubleEntryLedgerService ledgerService,
                                  AuditService auditService,
                                  BlockchainLedgerService blockchainLedgerService) {
        this.blockchainLedgerService = blockchainLedgerService;
        this.transferRepository = transferRepository;
        this.tradingAccountRepository = tradingAccountRepository;
        this.chainGateway = chainGateway;
        this.chainProperties = chainProperties;
        this.tradingProperties = tradingProperties;
        this.ownershipGuard = ownershipGuard;
        this.ledgerService = ledgerService;
        this.auditService = auditService;
    }

    /**
     * 教學鏈上入金（合約 deposit）。
     */
    @Transactional
    public TransferResponse chainDeposit(ChainDepositRequest request) {
        ownershipGuard.requireOwnsAccount(request.accountId());
        blockchainLedgerService.lockChain();
        tradingAccountRepository.findById(request.accountId())
                .orElseThrow(() -> new IllegalArgumentException("account not found"));
        String address = DemoAddressBook.addressOf(request.accountId());
        ChainTransferReceipt receipt = chainGateway.deposit(address, request.amount());
        String transferId = "DEP-" + UUID.randomUUID();
        OnChainTransfer row = new OnChainTransfer(
                transferId, request.accountId(), request.accountId(),
                address, address, request.amount(), chainProperties.assetSymbol());
        row.markSubmitted(receipt.txHash());
        if (receipt.confirmed()) {
            row.markConfirmed();
            postDepositLedger(request.accountId(), request.amount(), transferId);
        }
        transferRepository.save(row);
        auditService.record(request.accountId(), "CHAIN_DEPOSIT",
                transferId + " address=" + address + " amount=" + request.amount()
                        + " mode=" + chainGateway.mode());
        return TransferResponse.from(row, chainGateway.mode());
    }

    /**
     * 發起鏈上轉帳。
     * <p>【技巧】先取鏈寫入鎖：同一付款方 N 筆併發轉帳依序經過「合約扣款 → 過帳 → 上鏈」，
     * 合約餘額與帳本不會因為某筆過帳撞索引回滾而分岔（修前：合約已扣款、DB 卻回滾）。
     */
    @Transactional
    public TransferResponse transfer(TransferRequest request) {
        ownershipGuard.requireOwnsAccount(request.fromAccountId());
        blockchainLedgerService.lockChain();
        if (request.fromAccountId().equals(request.toAccountId())) {
            throw new IllegalArgumentException("from and to must differ");
        }
        tradingAccountRepository.findById(request.fromAccountId())
                .orElseThrow(() -> new IllegalArgumentException("from account not found"));
        tradingAccountRepository.findById(request.toAccountId())
                .orElseThrow(() -> new IllegalArgumentException("to account not found"));

        BigDecimal max = tradingProperties.risk().maxOrderNotional();
        if (request.amount().compareTo(max) > 0) {
            throw new IllegalArgumentException("amount exceeds risk maxOrderNotional=" + max);
        }

        String from = DemoAddressBook.addressOf(request.fromAccountId());
        String to = DemoAddressBook.addressOf(request.toAccountId());
        String transferId = "TX-" + UUID.randomUUID();

        OnChainTransfer row = new OnChainTransfer(
                transferId, request.fromAccountId(), request.toAccountId(),
                from, to, request.amount(), chainProperties.assetSymbol());
        transferRepository.save(row);

        try {
            ChainTransferReceipt receipt = chainGateway.transfer(from, to, request.amount());
            row.markSubmitted(receipt.txHash());
            if (receipt.confirmed()) {
                confirmAndLedger(row);
            }
        } catch (RuntimeException ex) {
            row.markFailed(ex.getMessage());
            transferRepository.save(row);
            auditService.record(request.fromAccountId(), "CHAIN_TRANSFER_FAILED",
                    transferId + " " + ex.getMessage());
            throw ex;
        }

        transferRepository.save(row);
        auditService.record(request.fromAccountId(), "CHAIN_TRANSFER",
                transferId + " tx=" + row.getTxHash() + " status=" + row.getStatus()
                        + " mode=" + chainGateway.mode());
        return TransferResponse.from(row, chainGateway.mode());
    }

    /**
     * 查轉帳單。
     */
    @Transactional(readOnly = true)
    public TransferResponse get(String transferId) {
        OnChainTransfer row = transferRepository.findByTransferId(transferId)
                .orElseThrow(() -> new IllegalArgumentException("transfer not found"));
        ownershipGuard.requireOwnsAccount(row.getFromAccountId());
        return TransferResponse.from(row, chainGateway.mode());
    }

    private void confirmAndLedger(OnChainTransfer row) {
        row.markConfirmed();
        ledgerService.post(List.of(
                        new LedgerLineDraft(row.getFromAccountId(), row.getAsset(),
                                row.getAmount().negate(), "chain transfer out"),
                        new LedgerLineDraft(row.getToAccountId(), row.getAsset(),
                                row.getAmount(), "chain transfer in")),
                row.getTransferId(),
                "CHAIN_TRANSFER " + row.getTransferId() + " " + row.getTxHash());
    }

    private void postDepositLedger(Long accountId, BigDecimal amount, String transferId) {
        ledgerService.post(List.of(
                        new LedgerLineDraft(DepositService.SYSTEM_TREASURY_ACCOUNT_ID, chainProperties.assetSymbol(),
                                amount.negate(), "chain deposit source"),
                        new LedgerLineDraft(accountId, chainProperties.assetSymbol(),
                                amount, "chain deposit")),
                transferId,
                "CHAIN_DEPOSIT " + transferId);
    }
}
