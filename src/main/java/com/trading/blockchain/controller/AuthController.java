package com.trading.blockchain.controller;

import com.trading.blockchain.domain.TradingAccount;
import com.trading.blockchain.domain.UserAccount;
import com.trading.blockchain.dto.LoginRequest;
import com.trading.blockchain.dto.TokenResponse;
import com.trading.blockchain.repository.TradingAccountRepository;
import com.trading.blockchain.repository.UserAccountRepository;
import com.trading.blockchain.security.JwtTokenProvider;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * 【職責】登入簽發 JWT。
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserAccountRepository userAccountRepository;
    private final TradingAccountRepository tradingAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    public AuthController(UserAccountRepository userAccountRepository,
                          TradingAccountRepository tradingAccountRepository,
                          PasswordEncoder passwordEncoder,
                          JwtTokenProvider jwtTokenProvider) {
        this.userAccountRepository = userAccountRepository;
        this.tradingAccountRepository = tradingAccountRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    /**
     * POST /api/auth/login
     */
    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        UserAccount user = userAccountRepository.findByUsername(request.username())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "bad credentials"));
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "bad credentials");
        }
        Long accountId = tradingAccountRepository.findByUserId(user.getId())
                .map(TradingAccount::getId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "account missing"));
        String token = jwtTokenProvider.generateToken(user.getUsername(), List.of("ROLE_USER"));
        return TokenResponse.bearer(token, user.getUsername(), accountId);
    }
}
