package com.trading.blockchain.integration;

import com.trading.blockchain.domain.OrderStatus;
import com.trading.blockchain.repository.TradeOrderRepository;
import com.trading.blockchain.support.BlockChainFlows;
import com.trading.blockchain.support.BlockChainIntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 【職責】Security 情境（EOS {@code testing.md} §風險情境測試）補齊既有 AUTH-001／AUTH-002／TRANSFER-002 沒涵蓋的邊界：
 * 未認證／壞憑證 → 401（SEC-001）；讀寫他人訂單、錢包、帳本 → 403（SEC-002 BOLA）。
 * <p>【技巧】BOLA 一律用「兩個真的使用者」；越權取消後再查 DB 確認訂單仍是 OPEN，證明拒絕發生在異動之前。
 * <p>【概念】本專案只有單一角色（USER），沒有「角色不足」的端點；水平越權由 {@code AccountOwnershipGuard} 擋。
 * <p>【成對】integration-only：401 由 Security Filter Chain 決定、403 依賴真實登入者與 DB 擁有權，單元層無對應契約。
 */
@BlockChainIntegrationTest
@DisplayName("Security boundary integration (SEC)")
class SecurityBoundaryIntegrationTest {

    private static final String ORDER_BODY = """
            {"accountId":%d,"symbol":"SECA-USDT","side":"BUY","price":10,"quantity":1}
            """;

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private TradeOrderRepository tradeOrderRepository;

    @Test
    @DisplayName("SEC-001: no credentials / wrong password / forged Bearer → 401 on write API")
    void unauthenticated_returns401() throws Exception {
        String user = BlockChainFlows.uniqueUser("sec1");
        long acc = BlockChainFlows.createAccount(mockMvc, objectMapper, user);

        // 無任何憑證
        mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ORDER_BODY.formatted(acc)))
                .andExpect(status().isUnauthorized());

        // HTTP Basic 密碼錯誤
        mockMvc.perform(post("/api/orders")
                        .with(httpBasic(user, "wrong-password"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ORDER_BODY.formatted(acc)))
                .andExpect(status().isUnauthorized());

        // 偽造／簽章不對的 Bearer JWT
        mockMvc.perform(post("/api/wallets/deposit")
                        .header("Authorization", "Bearer forged.token.value")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accountId":%d,"asset":"USDT","amount":10}
                                """.formatted(acc)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("SEC-002 BOLA: B cannot cancel A's order, read A's wallet or A's ledger → 403, order stays OPEN")
    void foreignResource_returns403() throws Exception {
        String a = BlockChainFlows.uniqueUser("sec2a");
        String b = BlockChainFlows.uniqueUser("sec2b");
        long accA = BlockChainFlows.createAccount(mockMvc, objectMapper, a);
        BlockChainFlows.createAccount(mockMvc, objectMapper, b);

        MockHttpServletResponse dep = BlockChainFlows.deposit(mockMvc, a, accA, "USDT", new BigDecimal("100"), null);
        assertThat(dep.getStatus()).isEqualTo(200);
        long walletA = objectMapper.readTree(dep.getContentAsString()).get("walletId").asLong();
        MockHttpServletResponse placed = BlockChainFlows.placeOrder(mockMvc, a, accA, "SECA-USDT", "BUY",
                BigDecimal.TEN, BigDecimal.ONE, null);
        assertThat(placed.getStatus()).isEqualTo(201);
        long orderA = objectMapper.readTree(placed.getContentAsString()).get("orderId").asLong();

        mockMvc.perform(delete("/api/orders/" + orderA).with(httpBasic(b, BlockChainFlows.PASSWORD)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/wallets/" + walletA).with(httpBasic(b, BlockChainFlows.PASSWORD)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/ledger/" + accA).with(httpBasic(b, BlockChainFlows.PASSWORD)))
                .andExpect(status().isForbidden());

        // 拒絕發生在異動之前：訂單仍 OPEN；本人仍可讀自己的錢包
        assertThat(tradeOrderRepository.findById(orderA).orElseThrow().getStatus()).isEqualTo(OrderStatus.OPEN);
        mockMvc.perform(get("/api/wallets/" + walletA).with(httpBasic(a, BlockChainFlows.PASSWORD)))
                .andExpect(status().isOk());
    }
}
