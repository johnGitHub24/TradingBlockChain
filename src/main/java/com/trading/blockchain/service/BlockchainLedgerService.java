package com.trading.blockchain.service;

import com.trading.blockchain.blockchain.BlockHashCalculator;
import com.trading.blockchain.domain.Block;
import com.trading.blockchain.dto.ChainVerifyResponse;
import com.trading.blockchain.repository.BlockRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 【職責】Hash Chain 區塊產生與完整性驗證。
 * <p>【技巧】追加區塊時鎖鏈尾（同一交易內讀最新 index）；驗證重算每塊 hash 與 previous 連結。
 * <p>【概念】教學鏈：竄改 transactionData 或 previousHash 會使 valid=false。
 */
@Service
public class BlockchainLedgerService {

    private final BlockRepository blockRepository;

    public BlockchainLedgerService(BlockRepository blockRepository) {
        this.blockRepository = blockRepository;
    }

    /**
     * 追加一筆交易區塊。
     *
     * @param transactionData 交易摘要字串
     * @return 新區塊
     */
    @Transactional
    public Block appendBlock(String transactionData) {
        var tip = blockRepository.findTopByOrderByBlockIndexDesc();
        long nextIndex = tip.map(b -> b.getBlockIndex() + 1).orElse(1L);
        String previousHash = tip.map(Block::getCurrentHash).orElse(Block.GENESIS_HASH);
        long timestamp = System.currentTimeMillis();
        String currentHash = BlockHashCalculator.calculateHash(nextIndex, previousHash, transactionData, timestamp);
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
