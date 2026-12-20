package com.trading.blockchain.service;

import com.trading.blockchain.blockchain.BlockHashCalculator;
import com.trading.blockchain.domain.Block;
import com.trading.blockchain.domain.ChainWriteLock;
import com.trading.blockchain.dto.ChainVerifyResponse;
import com.trading.blockchain.repository.BlockRepository;
import com.trading.blockchain.repository.ChainWriteLockRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 【職責】Hash Chain 區塊產生與完整性驗證；並提供「鏈寫入鎖」讓會動錢的交易序列化。
 * <p>【技巧】追加區塊前先對 {@link ChainWriteLock} 那一列 {@code SELECT ... FOR UPDATE}，鎖到交易結束；
 * 之後讀到的鏈尾一定是最新已提交的，不會兩個交易算出同一個 block index（修前：併發下單／入金／轉帳
 * 撞 {@code blocks.block_index} 唯一索引 → 500，整筆回滾）。驗證則重算每塊 hash 與 previous 連結。
 * <p>【概念】教學鏈：竄改 transactionData 或 previousHash 會使 valid=false。
 * 鎖順序固定「先鏈鎖、後錢包」：下單／取消／入金／轉帳在交易一開始就呼叫 {@link #lockChain()}，
 * 避免「A 鎖錢包等鏈鎖、B 拿鏈鎖等 A 的錢包」的死結。
 */
@Service
public class BlockchainLedgerService {

    private final BlockRepository blockRepository;
    private final ChainWriteLockRepository chainWriteLockRepository;

    public BlockchainLedgerService(BlockRepository blockRepository,
                                   ChainWriteLockRepository chainWriteLockRepository) {
        this.blockRepository = blockRepository;
        this.chainWriteLockRepository = chainWriteLockRepository;
    }

    /**
     * 取得鏈寫入鎖，持有到目前交易 commit／rollback。
     * <p>【技巧】{@code MANDATORY}：沒有外層交易就拋例外——不在交易內上鎖，鎖會在這一句結束時就被釋放，等於沒鎖。
     * 同一交易重複呼叫沒有副作用（已持有的列鎖再鎖一次立即返回）。
     *
     * @throws IllegalStateException 鎖列不存在（{@link ChainWriteLockInitializer} 未執行）
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void lockChain() {
        chainWriteLockRepository.lockById(ChainWriteLock.SINGLETON_ID)
                .orElseThrow(() -> new IllegalStateException("chain write lock row missing"));
    }

    /**
     * 追加一筆交易區塊。
     *
     * @param transactionData 交易摘要字串
     * @return 新區塊
     */
    @Transactional
    public Block appendBlock(String transactionData) {
        // 1) 先拿鏈寫入鎖：之後的「讀鏈尾 → 算 hash → 寫入」整段只有一個交易在做
        lockChain();
        // 2) 讀最新已提交的鏈尾，算下一塊
        var tip = blockRepository.findTopByOrderByBlockIndexDesc();
        long nextIndex = tip.map(b -> b.getBlockIndex() + 1).orElse(1L);
        String previousHash = tip.map(Block::getCurrentHash).orElse(Block.GENESIS_HASH);
        long timestamp = System.currentTimeMillis();
        String currentHash = BlockHashCalculator.calculateHash(nextIndex, previousHash, transactionData, timestamp);
        // 3) 寫入；block_index 唯一索引仍是最後一道防線
        return blockRepository.save(new Block(nextIndex, previousHash, currentHash, transactionData, timestamp));
    }

    /**
     * 驗證整條鏈。
     */
    @Transactional(readOnly = true)
    public ChainVerifyResponse verify() {
        List<Block> blocks = blockRepository.findAllByOrderByBlockIndexAsc();
        if (blocks.isEmpty()) {
            return new ChainVerifyResponse(true, 0, "empty chain");
        }
        String expectedPrev = Block.GENESIS_HASH;
        long expectedIndex = 1;
        for (Block block : blocks) {
            if (block.getBlockIndex() != expectedIndex) {
                return new ChainVerifyResponse(false, blocks.size(),
                        "index gap at expected " + expectedIndex);
            }
            if (!expectedPrev.equals(block.getPreviousHash())) {
                return new ChainVerifyResponse(false, blocks.size(),
                        "previousHash mismatch at block " + block.getBlockIndex());
            }
            String recalculated = BlockHashCalculator.calculateHash(
                    block.getBlockIndex(),
                    block.getPreviousHash(),
                    block.getTransactionData(),
                    block.getTimestamp());
            if (!recalculated.equals(block.getCurrentHash())) {
                return new ChainVerifyResponse(false, blocks.size(),
                        "hash mismatch at block " + block.getBlockIndex());
            }
            expectedPrev = block.getCurrentHash();
            expectedIndex++;
        }
        return new ChainVerifyResponse(true, blocks.size(), "chain intact");
    }
}
