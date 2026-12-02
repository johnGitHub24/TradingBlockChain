package com.trading.blockchain.controller;

import com.trading.blockchain.dto.ChainDepositRequest;
import com.trading.blockchain.dto.TransferRequest;
import com.trading.blockchain.dto.TransferResponse;
import com.trading.blockchain.service.OnChainTransferService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 【職責】鏈上轉帳／入金 HTTP：Backend × Smart Contract 整合入口。
 * <p>【概念】對應 SPEC「金融交易 × 智能合約 × 鏈上帳本」六步流程之 API 層。
 */
@RestController
@RequestMapping("/api")
@Tag(name = "On-chain Transfer")
public class TransferController {

    private final OnChainTransferService transferService;

    public TransferController(OnChainTransferService transferService) {
        this.transferService = transferService;
    }

    /**
     * 發起鏈上轉帳。
     */
    @PostMapping("/transfers")
    @Operation(summary = "鏈上轉帳（授權帳戶 → 合約 → 帳本／Hash Chain）")
    public TransferResponse transfer(@Valid @RequestBody TransferRequest request) {
        return transferService.transfer(request);
    }

    /**
     * 查轉帳狀態。
     */
    @GetMapping("/transfers/{transferId}")
    @Operation(summary = "查鏈上轉帳單")
    public TransferResponse get(@PathVariable String transferId) {
        return transferService.get(transferId);
    }

    /**
     * 教學：鏈上入金（mock／合約 deposit）。
     */
    @PostMapping("/chain/deposit")
    @Operation(summary = "鏈上入金（教學，對應 SimpleWallet.deposit）")
    public TransferResponse chainDeposit(@Valid @RequestBody ChainDepositRequest request) {
        return transferService.chainDeposit(request);
    }
}
