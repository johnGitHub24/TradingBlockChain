package com.trading.blockchain.service;

import com.trading.blockchain.domain.AuditLog;
import com.trading.blockchain.repository.AuditLogRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

/**
 * Case AUDIT-001：稽核 detail 超過欄寬時截斷，不讓「寫稽核」本身失敗。
 *
 * <p>【職責】失敗路徑（如鏈上轉帳失敗）會把例外訊息塞進 detail；訊息可能含整句 SQL、遠超 512 字。
 * <p>【技巧】直接攔截存進 repository 的實體，檢查長度與前綴；短字串原樣保留。
 * <p>【概念】修前 CONC-003 的症狀：原本的業務錯誤被「Value too long for column DETAIL」蓋掉，回 500。
 */
@ExtendWith(MockitoExtension.class)
class AuditServiceTest {

    @Mock
    AuditLogRepository auditLogRepository;
    @InjectMocks
    AuditService auditService;

    @Test
    @DisplayName("AUDIT-001 detail longer than column width is truncated to 512 chars; short detail kept as-is")
    void truncatesLongDetail() {
        String longDetail = "TX-1 " + "x".repeat(1000);

        auditService.record(1L, "CHAIN_TRANSFER_FAILED", longDetail);

        ArgumentCaptor<AuditLog> saved = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogRepository).save(saved.capture());
        assertThat(saved.getValue().getDetail()).hasSize(AuditService.DETAIL_MAX_LENGTH).startsWith("TX-1 ").endsWith("...");
        assertThat(AuditService.truncate("short")).isEqualTo("short");
    }
}
