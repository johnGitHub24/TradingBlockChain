package com.trading.blockchain.dto;

/**
 * 【職責】JWT 登入回應。
 */
public record TokenResponse(String accessToken, String tokenType, String username, Long accountId) {

    /**
     * Bearer 便利工廠。
     */
    public static TokenResponse bearer(String token, String username, Long accountId) {
        return new TokenResponse(token, "Bearer", username, accountId);
    }
}
