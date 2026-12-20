package com.trading.blockchain.service;

import com.trading.blockchain.domain.Block;
import com.trading.blockchain.domain.ChainWriteLock;
import com.trading.blockchain.repository.BlockRepository;
import com.trading.blockchain.repository.ChainWriteLockRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.when;

/**
 * Case CHAIN-002：Hash Chain 追加必須先拿鏈寫入鎖，再讀鏈尾。
 *
 * <p>【職責】鎖定 {@link BlockchainLedgerService#appendBlock} 的步驟順序：lock → 讀 tip → 寫新塊；
 * 鎖列不存在時明確失敗，而不是默默不鎖。
 * <p>【技巧】Mockito {@link InOrder}：順序錯（先讀 tip 再鎖）就是 CONC-001～003 修前的區塊分叉 bug。
 * <p>【概念】真正的互斥效果（第二個交易等第一個 commit）只在真 DB 成立，由整合層
 * {@code TradingConcurrencyIntegrationTest}（CONC-001～003 斷言 verify().valid()）負責。
 */
@ExtendWith(MockitoExtension.class)
class BlockchainLedgerServiceTest {

    @Mock
    BlockRepository blockRepository;
    @Mock
    ChainWriteLockRepository chainWriteLockRepository;
    @InjectMocks
    BlockchainLedgerService service;

    @Test
    @DisplayName("CHAIN-002 appendBlock locks the chain before reading the tip, then links to the tip hash")
    void locksBeforeReadingTip() {
        when(chainWriteLockRepository.lockById(ChainWriteLock.SINGLETON_ID))
                .thenReturn(Optional.of(ChainWriteLock.singleton()));
        Block tip = new Block(7, "prev", "tiphash", "x", 1L);
        when(blockRepository.findTopByOrderByBlockIndexDesc()).thenReturn(Optional.of(tip));
        when(blockRepository.save(any(Block.class))).thenAnswer(inv -> inv.getArgument(0));

        Block next = service.appendBlock("ORDER 1");

        InOrder order = inOrder(chainWriteLockRepository, blockRepository);
        order.verify(chainWriteLockRepository).lockById(ChainWriteLock.SINGLETON_ID);
        order.verify(blockRepository).findTopByOrderByBlockIndexDesc();
        order.verify(blockRepository).save(any(Block.class));
        assertThat(next.getBlockIndex()).isEqualTo(8);
        assertThat(next.getPreviousHash()).isEqualTo("tiphash");
    }

    @Test
    @DisplayName("CHAIN-002 missing lock row → IllegalStateException, no block written")
    void missingLockRowFails() {
        when(chainWriteLockRepository.lockById(ChainWriteLock.SINGLETON_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.appendBlock("ORDER 1"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("chain write lock");
    }
}
