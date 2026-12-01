package com.trading.blockchain.repository;

import com.trading.blockchain.domain.TradingAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** 【職責】TradingAccount 持久化。 */
public interface TradingAccountRepository extends JpaRepository<TradingAccount, Long> {
    Optional<TradingAccount> findByUserId(Long userId);
}
