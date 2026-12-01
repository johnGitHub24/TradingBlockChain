package com.trading.blockchain.service;

import com.trading.blockchain.domain.TradingAccount;
import com.trading.blockchain.domain.UserAccount;
import com.trading.blockchain.dto.AccountResponse;
import com.trading.blockchain.dto.CreateAccountRequest;
import com.trading.blockchain.repository.TradingAccountRepository;
import com.trading.blockchain.repository.UserAccountRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 【職責】建立使用者與交易帳戶，並初始化 quote／base 錢包。
 */
@Service
public class AccountService {

    private final UserAccountRepository userAccountRepository;
    private final TradingAccountRepository tradingAccountRepository;
    private final WalletService walletService;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;
    private final BlockchainLedgerService blockchainLedgerService;

    public AccountService(UserAccountRepository userAccountRepository,
                          TradingAccountRepository tradingAccountRepository,
                          WalletService walletService,
                          PasswordEncoder passwordEncoder,
                          AuditService auditService,
                          BlockchainLedgerService blockchainLedgerService) {
        this.userAccountRepository = userAccountRepository;
        this.tradingAccountRepository = tradingAccountRepository;
        this.walletService = walletService;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
        this.blockchainLedgerService = blockchainLedgerService;
    }

    /**
     * 註冊並開戶。
     */
    @Transactional
    public AccountResponse create(CreateAccountRequest request) {
        if (userAccountRepository.findByUsername(request.username()).isPresent()) {
            throw new IllegalArgumentException("username already exists");
        }
        UserAccount user = userAccountRepository.save(
                new UserAccount(request.username(), passwordEncoder.encode(request.password())));
        TradingAccount account = tradingAccountRepository.save(new TradingAccount(user.getId()));
        walletService.getOrCreate(account.getId(), "USDT");
        walletService.getOrCreate(account.getId(), "BTC");
        blockchainLedgerService.appendBlock("OPEN_ACCOUNT accountId=" + account.getId()
                + " user=" + user.getUsername());
        auditService.record(user.getId(), "ACCOUNT_CREATE", "accountId=" + account.getId());
        return new AccountResponse(account.getId(), user.getId(), user.getUsername(), account.getStatus());
    }
}
