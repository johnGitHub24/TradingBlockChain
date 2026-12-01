package com.trading.blockchain.controller;

import com.trading.blockchain.dto.DepositRequest;
import com.trading.blockchain.dto.WalletResponse;
import com.trading.blockchain.security.AccountOwnershipGuard;
import com.trading.blockchain.service.DepositService;
import com.trading.blockchain.service.IdempotencyService;
import com.trading.blockchain.service.WalletService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 【職責】錢包 API：入金與餘額查詢。
 */
@RestController
@RequestMapping("/api/wallets")
public class WalletController {

    private final DepositService depositService;
    private final WalletService walletService;
    private final IdempotencyService idempotencyService;
    private final AccountOwnershipGuard ownershipGuard;

    public WalletController(DepositService depositService,
                            WalletService walletService,
                            IdempotencyService idempotencyService,
                            AccountOwnershipGuard ownershipGuard) {
        this.depositService = depositService;
        this.walletService = walletService;
        this.idempotencyService = idempotencyService;
        this.ownershipGuard = ownershipGuard;
    }

    /**
     * POST /api/wallets/deposit — 模擬入金（支援 Idempotency-Key）。
     */
    @PostMapping("/deposit")
    public ResponseEntity<WalletResponse> deposit(
            @Valid @RequestBody DepositRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        var existing = idempotencyService.find(idempotencyKey);
        if (existing.isPresent()) {
            WalletResponse body = idempotencyService.readBody(existing.get(), WalletResponse.class);
            return ResponseEntity.status(existing.get().getResponseStatus()).body(body);
        }
        WalletResponse body = depositService.deposit(request);
        idempotencyService.save(idempotencyKey, HttpStatus.OK.value(), body);
        return ResponseEntity.ok(body);
    }

    /**
     * GET /api/wallets/{id} — 查餘額。
     */
    @GetMapping("/{id}")
    public WalletResponse get(@PathVariable Long id) {
        WalletResponse wallet = walletService.getWallet(id);
        ownershipGuard.requireOwnsAccount(wallet.accountId());
        return wallet;
    }
}
