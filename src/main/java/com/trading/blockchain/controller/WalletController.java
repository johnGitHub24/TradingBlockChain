package com.trading.blockchain.controller;

import com.trading.blockchain.dto.DepositRequest;
import com.trading.blockchain.dto.WalletResponse;
import com.trading.blockchain.security.AccountOwnershipGuard;
import com.trading.blockchain.service.DepositService;
import com.trading.blockchain.service.IdempotencyService;
import com.trading.blockchain.service.WalletService;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Optional;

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
     * <p>【技巧】與下單相同：先查回放 → {@link IdempotencyService#execute} 同交易先佔 key 再入金 →
     * 同 key 併發撞唯一索引者回放先到者的回應，錢只入一次。
     */
    @PostMapping("/deposit")
    public ResponseEntity<WalletResponse> deposit(
            @Valid @RequestBody DepositRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        var existing = replay(idempotencyKey);
        if (existing.isPresent()) {
            return existing.get();
        }
        try {
            WalletResponse body = idempotencyService.execute(
                    idempotencyKey, HttpStatus.OK.value(), () -> depositService.deposit(request));
            return ResponseEntity.ok(body);
        } catch (DataIntegrityViolationException duplicateKey) {
            return replay(idempotencyKey).orElseThrow(() -> duplicateKey);
        }
    }

    private Optional<ResponseEntity<WalletResponse>> replay(String idempotencyKey) {
        return idempotencyService.find(idempotencyKey)
                .map(k -> ResponseEntity.status(k.getResponseStatus())
                        .body(idempotencyService.readBody(k, WalletResponse.class)));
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
