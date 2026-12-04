package com.trading.blockchain.service;

import com.trading.blockchain.domain.LedgerEntry;
import com.trading.blockchain.repository.LedgerEntryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
     * <p>【技巧】平衡檢查依資產分組：每種資產各自加總必須為 0。不分組時，「USDT −5,000 ＋ BTC +5,000」
     * 加總為 0 會被誤判為平衡，但其實是用 USDT 換了數量不對的 BTC。
     * <p>【概念】同一個交易內，任一資產不平衡即整筆拒絕（交易回滾，沒有任何分錄留下）。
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
        // 依資產分組加總：USDT 與 BTC 單位不同，不能混在一起相加；每種資產各自必須為 0
        Map<String, BigDecimal> sumByAsset = new LinkedHashMap<>();
        for (LedgerLineDraft line : lines) {
            if (line.asset() == null || line.asset().isBlank()) {
                throw new IllegalArgumentException("ledger line requires asset");
            }
            if (line.amount() == null) {
                throw new IllegalArgumentException("ledger line requires amount");
            }
            sumByAsset.merge(line.asset(), line.amount(), BigDecimal::add);
        }
        sumByAsset.forEach((asset, sum) -> {
            if (sum.signum() != 0) {
                throw new IllegalStateException("ledger not balanced for " + asset + ": sum=" + sum);
            }
        });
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
