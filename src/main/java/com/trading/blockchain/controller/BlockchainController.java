package com.trading.blockchain.controller;

import com.trading.blockchain.dto.ChainVerifyResponse;
import com.trading.blockchain.service.BlockchainLedgerService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 【職責】Hash Chain 驗證 API。
 */
@RestController
@RequestMapping("/api/blockchain")
public class BlockchainController {

    private final BlockchainLedgerService blockchainLedgerService;

    public BlockchainController(BlockchainLedgerService blockchainLedgerService) {
        this.blockchainLedgerService = blockchainLedgerService;
    }

    /**
     * GET /api/blockchain/verify
     */
    @GetMapping("/verify")
    public ChainVerifyResponse verify() {
        return blockchainLedgerService.verify();
    }
}
