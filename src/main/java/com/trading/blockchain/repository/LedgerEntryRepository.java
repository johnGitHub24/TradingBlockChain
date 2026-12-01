package com.trading.blockchain.repository;

import com.trading.blockchain.domain.LedgerEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** 【職責】LedgerEntry 持久化。 */
public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {
    List<LedgerEntry> findByAccountIdOrderByCreatedAtAsc(Long accountId);

    List<LedgerEntry> findByReferenceId(String referenceId);
}
