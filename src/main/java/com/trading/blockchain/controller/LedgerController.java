package com.trading.blockchain.controller;

import com.trading.blockchain.dto.LedgerEntryResponse;
import com.trading.blockchain.security.AccountOwnershipGuard;
import com.trading.blockchain.service.DoubleEntryLedgerService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 【職責】帳本查詢 API。
 */
@RestController
@RequestMapping("/api/ledger")
public class LedgerController {

    private final DoubleEntryLedgerService ledgerService;
    private final AccountOwnershipGuard ownershipGuard;

    public LedgerController(DoubleEntryLedgerService ledgerService,
                            AccountOwnershipGuard ownershipGuard) {
        this.ledgerService = ledgerService;
        this.ownershipGuard = ownershipGuard;
    }

    /**
     * GET /api/ledger/{accountId}
     */
    @GetMapping("/{accountId}")
    public List<LedgerEntryResponse> list(@PathVariable Long accountId) {
        ownershipGuard.requireOwnsAccount(accountId);
        return ledgerService.listByAccount(accountId).stream()
                .map(e -> new LedgerEntryResponse(
                        e.getId(), e.getAccountId(), e.getAsset(), e.getAmount(),
                        e.getReferenceId(), e.getMemo(), e.getCreatedAt()))
                .toList();
    }
}
