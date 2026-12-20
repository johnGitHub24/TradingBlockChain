package com.trading.blockchain.repository;

import com.trading.blockchain.domain.ChainWriteLock;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

/**
 * 【職責】ChainWriteLock 持久化與悲觀鎖查詢。
 * <p>【技巧】{@code PESSIMISTIC_WRITE}＝{@code SELECT ... FOR UPDATE}；lock timeout 10 秒避免無限等待
 * （H2 另以 JDBC URL 的 {@code LOCK_TIMEOUT} 設定，H2 不吃逐句 timeout）。
 */
public interface ChainWriteLockRepository extends JpaRepository<ChainWriteLock, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "10000"))
    @Query("select l from ChainWriteLock l where l.id = :id")
    Optional<ChainWriteLock> lockById(@Param("id") Long id);
}
