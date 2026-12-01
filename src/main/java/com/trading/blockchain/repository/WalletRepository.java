package com.trading.blockchain.repository;

import com.trading.blockchain.domain.Wallet;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** 【職責】Wallet 持久化。 */
public interface WalletRepository extends JpaRepository<Wallet, Long> {
    Optional<Wallet> findByAccountIdAndAsset(Long accountId, String asset);

    List<Wallet> findByAccountId(Long accountId);
}
