package com.trading.blockchain.chain;

import com.trading.blockchain.config.ChainProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * 【職責】Web3 JSON-RPC 橋接骨架：mode=web3 時啟用；未配齊節點設定則失敗並提示改 mock。
 * <p>【技巧】完整 ABI 編碼／簽章建議接 Web3j 產生 wrapper；本骨架先驗證設定與 eth_chainId 連線。
 * <p>【概念】實務必須用託管／KMS 簽章，禁止把正式私鑰寫進設定檔。
 */
@Component
@ConditionalOnProperty(name = "trading.chain.mode", havingValue = "web3")
public class Web3ChainGateway implements ChainGateway {

    private final ChainProperties properties;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build();

    public Web3ChainGateway(ChainProperties properties) {
        this.properties = properties;
        if (isBlank(properties.rpcUrl()) || isBlank(properties.contractAddress())) {
            throw new IllegalStateException(
                    "trading.chain.mode=web3 requires rpc-url and contract-address (see contracts/README.md)");
        }
    }

    @Override
    public ChainTransferReceipt transfer(String fromAddress, String toAddress, BigDecimal amount) {
        pingChain();
        // 教學骨架：連線成功後仍委派說明——完整合約呼叫請接 Web3j／產碼後實作 eth_sendRawTransaction
        throw new UnsupportedOperationException(
                "Web3 transfer wiring: deploy SimpleWallet then integrate Web3j wrapper; "
                        + "for Demo/check use trading.chain.mode=mock. chainId probe OK at "
                        + properties.rpcUrl());
    }

    @Override
    public ChainTransferReceipt deposit(String address, BigDecimal amount) {
        pingChain();
        throw new UnsupportedOperationException(
                "Web3 deposit not wired yet; use mock mode or complete Web3j integration");
    }

    @Override
    public BigDecimal balanceOf(String address) {
        pingChain();
        return BigDecimal.ZERO;
    }

    @Override
    public String mode() {
        return "web3";
    }

    private void pingChain() {
        try {
            String body = "{\"jsonrpc\":\"2.0\",\"method\":\"eth_chainId\",\"params\":[],\"id\":1}";
            HttpRequest request = HttpRequest.newBuilder(URI.create(properties.rpcUrl()))
                    .timeout(Duration.ofSeconds(5))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 400) {
                throw new IllegalStateException("RPC HTTP " + response.statusCode());
            }
            if (response.body() == null || !response.body().contains("result")) {
                throw new IllegalStateException("RPC bad body: " + response.body());
            }
        } catch (UnsupportedOperationException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("Cannot reach Ethereum RPC at " + properties.rpcUrl()
                    + ": " + ex.getMessage(), ex);
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
