package com.trading.blockchain.service;

import com.trading.blockchain.domain.AuditLog;
import com.trading.blockchain.repository.AuditLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 【職責】寫入操作稽核列。
 */
@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    /**
     * 記錄稽核。
     */
    @Transactional
    public void record(Long actorId, String action, String detail) {
        auditLogRepository.save(new AuditLog(actorId, action, detail));
    }
}
