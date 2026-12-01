package com.trading.blockchain.service;

import com.trading.blockchain.domain.LedgerEntry;
import com.trading.blockchain.repository.LedgerEntryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 【職責】雙式記帳：每筆異動寫成借貸成對分錄，並驗證合計為零。
 * <p>【概念】不允許直接修改歷史；更正只能追加反向分錄。
 */
@Service
public class DoubleEntryLedgerService {

    private final LedgerEntryRepository ledgerEntryRepository;
    private final BlockchainLedgerService blockchainLedgerService;

    public DoubleEntryLedgerService(LedgerEntryRepository ledgerEntryRepository,
                                    BlockchainLedgerService blockchainLedgerService) {
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.blockchainLedgerService = blockchainLedgerService;
    }

    /**
     * 過帳一組分錄並上鏈。
     *
     * @param lines           借貸列（amount 正借負貸）
     * @param referenceId     業務參考鍵
     * @param chainSummary    區塊摘要
     * @return 寫入後的分錄
     */
    @Transactional
    public List<LedgerEntry> post(List<LedgerLineDraft> lines, String referenceId, String chainSummary) {
        if (lines == null || lines.size() < 2) {
            throw new IllegalArgumentException("double-entry requires at least two lines");
        }
        BigDecimal sum = lines.stream()
                .map(LedgerLineDraft::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (sum.compareTo(BigDecimal.ZERO) != 0) {
            throw new IllegalStateException("ledger not balanced: sum=" + sum);
        }
        List<LedgerEntry> saved = new ArrayList<>();
        for (LedgerLineDraft line : lines) {
            saved.add(ledgerEntryRepository.save(new LedgerEntry(
                    line.accountId(), line.asset(), line.amount(), referenceId, line.memo())));
        }
        blockchainLedgerService.appendBlock(chainSummary);
        return saved;
    }

    /**
     * 查帳戶分錄。
     */
    @Transactional(readOnly = true)
    public List<LedgerEntry> listByAccount(Long accountId) {
        return ledgerEntryRepository.findByAccountIdOrderByCreatedAtAsc(accountId);
    }

    /**
     * 分錄草稿。
     */
    public record LedgerLineDraft(Long accountId, String asset, BigDecimal amount, String memo) {
    }
}
