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

    /** 對齊 {@code audit_logs.detail} 欄寬。 */
    static final int DETAIL_MAX_LENGTH = 512;

    /**
     * 記錄稽核。
     * <p>【技巧】detail 超過欄寬就截斷：失敗路徑常把例外訊息（含整句 SQL）塞進 detail，
     * 修前會在寫稽核時再拋「Value too long」，把原本的業務錯誤蓋成 500。
     */
    @Transactional
    public void record(Long actorId, String action, String detail) {
        auditLogRepository.save(new AuditLog(actorId, action, truncate(detail)));
    }

    static String truncate(String detail) {
        if (detail == null || detail.length() <= DETAIL_MAX_LENGTH) {
            return detail;
        }
        return detail.substring(0, DETAIL_MAX_LENGTH - 3) + "...";
    }
}
