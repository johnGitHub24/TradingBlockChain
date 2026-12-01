package com.trading.blockchain.repository;

import com.trading.blockchain.domain.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

/** 【職責】AuditLog 持久化。 */
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
}
