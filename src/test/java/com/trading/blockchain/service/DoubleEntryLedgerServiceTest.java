package com.trading.blockchain.service;

import com.trading.blockchain.domain.LedgerEntry;
import com.trading.blockchain.repository.LedgerEntryRepository;
import com.trading.blockchain.service.DoubleEntryLedgerService.LedgerLineDraft;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Case LEDGER-001／LEDGER-002：雙式記帳依資產分組平衡。
 *
 * <p>【職責】驗證 {@link DoubleEntryLedgerService#post} 的平衡規則：每種資產各自加總必須為 0。
 * <p>【技巧】用 Mockito 替身取代資料庫與 Hash Chain，只測「允許或拒絕過帳」這個判斷；
 * 被拒絕時同時驗證沒有任何分錄寫入、沒有新增區塊（交易才會回滾）。
 * <p>【概念】LEDGER-001 是正常路徑（單一資產、成交形態的多資產）；LEDGER-002 是防線（跨資產巧合、不平衡、缺欄位）。
 */
@ExtendWith(MockitoExtension.class)
class DoubleEntryLedgerServiceTest {

    @Mock
    LedgerEntryRepository ledgerEntryRepository;
    @Mock
    BlockchainLedgerService blockchainLedgerService;
    @InjectMocks
    DoubleEntryLedgerService ledgerService;

    @Test
    @DisplayName("LEDGER-001 single-asset deposit pair balances and is posted")
    void balancedSingleAssetPosts() {
        when(ledgerEntryRepository.save(any(LedgerEntry.class))).thenAnswer(inv -> inv.getArgument(0));

        List<LedgerEntry> saved = ledgerService.post(List.of(
                new LedgerLineDraft(1L, "USDT", new BigDecimal("10000"), "deposit credit"),
                new LedgerLineDraft(0L, "USDT", new BigDecimal("-10000"), "treasury debit")),
                "ref-1", "DEPOSIT 10000 USDT");

        assertThat(saved).hasSize(2);
        verify(blockchainLedgerService).appendBlock("DEPOSIT 10000 USDT");
    }

    @Test
    @DisplayName("LEDGER-001 trade-shaped four lines balance per asset (USDT and BTC each net to 0)")
    void balancedTradeFourLinesPosts() {
        when(ledgerEntryRepository.save(any(LedgerEntry.class))).thenAnswer(inv -> inv.getArgument(0));

        List<LedgerEntry> saved = ledgerService.post(List.of(
                new LedgerLineDraft(1L, "USDT", new BigDecimal("-5000"), "buy pay quote"),
                new LedgerLineDraft(1L, "BTC", new BigDecimal("0.1"), "buy receive base"),
                new LedgerLineDraft(2L, "BTC", new BigDecimal("-0.1"), "sell pay base"),
                new LedgerLineDraft(2L, "USDT", new BigDecimal("5000"), "sell receive quote")),
                "trade-1", "TRADE 0.1 BTC @ 50000");

        assertThat(saved).hasSize(4);
        verify(blockchainLedgerService).appendBlock("TRADE 0.1 BTC @ 50000");
    }

    @Test
    @DisplayName("LEDGER-002 cross-asset coincidence (USDT -5000 + BTC +5000 sums to 0) is rejected")
    void crossAssetCoincidenceRejected() {
        assertThatThrownBy(() -> ledgerService.post(List.of(
                new LedgerLineDraft(1L, "USDT", new BigDecimal("-5000"), "wrong"),
                new LedgerLineDraft(1L, "BTC", new BigDecimal("5000"), "wrong")),
                "bad-1", "BAD"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ledger not balanced for USDT");

        verify(ledgerEntryRepository, never()).save(any());
        verify(blockchainLedgerService, never()).appendBlock(any());
    }

    @Test
    @DisplayName("LEDGER-002 one unbalanced asset rejects the whole posting even if another asset balances")
    void oneUnbalancedAssetRejectsAll() {
        assertThatThrownBy(() -> ledgerService.post(List.of(
                new LedgerLineDraft(1L, "BTC", new BigDecimal("0.1"), "a"),
                new LedgerLineDraft(2L, "BTC", new BigDecimal("-0.1"), "b"),
                new LedgerLineDraft(1L, "USDT", new BigDecimal("-5000"), "c"),
                new LedgerLineDraft(2L, "USDT", new BigDecimal("4900"), "d")),
                "bad-2", "BAD"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ledger not balanced for USDT");

        verify(ledgerEntryRepository, never()).save(any());
    }

    @Test
    @DisplayName("LEDGER-002 fewer than two lines is rejected")
    void tooFewLinesRejected() {
        assertThatThrownBy(() -> ledgerService.post(List.of(
                new LedgerLineDraft(1L, "USDT", BigDecimal.ZERO, "only")),
                "bad-3", "BAD"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("LEDGER-002 line without asset is rejected before any write")
    void missingAssetRejected() {
        assertThatThrownBy(() -> ledgerService.post(List.of(
                new LedgerLineDraft(1L, null, new BigDecimal("1"), "x"),
                new LedgerLineDraft(2L, "USDT", new BigDecimal("-1"), "y")),
                "bad-4", "BAD"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("asset");

        verify(ledgerEntryRepository, never()).save(any());
    }
}
