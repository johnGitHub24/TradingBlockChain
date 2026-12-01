package com.trading.blockchain.dto;

import com.trading.blockchain.domain.AccountStatus;

/**
 * 【職責】帳戶建立／查詢回應。
 */
public record AccountResponse(Long accountId, Long userId, String username, AccountStatus status) {
}
