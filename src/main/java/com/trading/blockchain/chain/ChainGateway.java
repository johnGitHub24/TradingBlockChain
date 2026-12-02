package com.trading.blockchain.chain;

import java.math.BigDecimal;

/**
 * 【職責】Backend → Smart Contract 橋接抽象。
 * <p>【概念】mock 模擬 SimpleWallet；web3 走 JSON-RPC／Web3j。
 */
public interface ChainGateway {

    /**
     * 執行鏈上轉帳（from 必須為已授權／託管簽章帳戶，不可盲信 API）。
     *
     * @param fromAddress 簽章來源地址
     * @param toAddress   收款地址
     * @param amount      數量（wei 或教學整數單位）
     * @return 收據
     */
    ChainTransferReceipt transfer(String fromAddress, String toAddress, BigDecimal amount);

    /**
     * 教學入金（對應合約 deposit）。
     */
    ChainTransferReceipt deposit(String address, BigDecimal amount);

    /**
     * 查合約／模擬餘額。
     */
    BigDecimal balanceOf(String address);

    /**
     * 目前模式名稱。
     */
    String mode();
}
