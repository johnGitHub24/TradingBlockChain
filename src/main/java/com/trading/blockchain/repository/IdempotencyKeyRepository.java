package com.trading.blockchain.repository;

import com.trading.blockchain.domain.IdempotencyKey;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** 【職責】IdempotencyKey 持久化。 */
public interface IdempotencyKeyRepository extends JpaRepository<IdempotencyKey, Long> {
    Optional<IdempotencyKey> findByRequestKey(String requestKey);
}
