package com.trading.blockchain.chain;

/**
 * 【職責】教學用 accountId → 鏈上地址對照（非真實 ENS／HD 錢包）。
 * <p>【概念】正式系統應在開戶綁定經簽章驗證的地址，且 API 不得任意指定 from。
 */
public final class DemoAddressBook {

    private DemoAddressBook() {
    }

    /**
     * 由帳戶 ID 產生穩定 Demo 地址。
     */
    public static String addressOf(long accountId) {
        if (accountId <= 0) {
            throw new IllegalArgumentException("accountId required");
        }
        return String.format("0x%040x", accountId);
    }
}
