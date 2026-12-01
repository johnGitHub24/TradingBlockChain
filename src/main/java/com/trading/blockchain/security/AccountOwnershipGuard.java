package com.trading.blockchain.security;

import com.trading.blockchain.domain.TradingAccount;
import com.trading.blockchain.domain.UserAccount;
import com.trading.blockchain.repository.TradingAccountRepository;
import com.trading.blockchain.repository.UserAccountRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * 【職責】BOLA 防護：登入者只能操作自己的 accountId。
 * <p>【概念】防止水平越權（改 path／body 的 accountId 存取他人資產）。
 */
@Component
public class AccountOwnershipGuard {

    private final UserAccountRepository userAccountRepository;
    private final TradingAccountRepository tradingAccountRepository;

    public AccountOwnershipGuard(UserAccountRepository userAccountRepository,
                                 TradingAccountRepository tradingAccountRepository) {
        this.userAccountRepository = userAccountRepository;
        this.tradingAccountRepository = tradingAccountRepository;
    }

    /**
     * 確認目前 principal 擁有指定帳戶，否則 403。
     */
    public void requireOwnsAccount(Long accountId) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "authentication required");
        }
        String username = auth.getName();
        UserAccount user = userAccountRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "user not found"));
        TradingAccount account = tradingAccountRepository.findById(accountId)
                .orElseThrow(() -> new IllegalArgumentException("account not found"));
        if (!account.getUserId().equals(user.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "account ownership mismatch");
        }
    }

    /**
     * 依 username 查自己的帳戶 ID。
     */
    public Long requireOwnAccountId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "authentication required");
        }
        UserAccount user = userAccountRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "user not found"));
        return tradingAccountRepository.findByUserId(user.getId())
                .map(TradingAccount::getId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "account not found"));
    }
}
