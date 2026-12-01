package com.trading.blockchain.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 成對整合：ACCOUNT／WALLET／ORDER／MATCH／CHAIN。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Tag("integration")
class TradingFlowIntegrationTest {

    @Autowired
    MockMvc mockMvc;
    @Autowired
    ObjectMapper objectMapper;

    @Test
    @DisplayName("ACCOUNT-001 create account")
    void createAccount() throws Exception {
        String user = "u_" + UUID.randomUUID().toString().substring(0, 8);
        mockMvc.perform(post("/api/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"secret12"}
                                """.formatted(user)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accountId").isNumber())
                .andExpect(jsonPath("$.username").value(user));
    }

    @Test
    @DisplayName("ORDER-001 match buy/sell and chain verifies")
    void matchAndVerifyChain() throws Exception {
        String buyer = "buyer_" + UUID.randomUUID().toString().substring(0, 6);
        String seller = "seller_" + UUID.randomUUID().toString().substring(0, 6);
        long buyAcc = createAccount(buyer);
        long sellAcc = createAccount(seller);

        mockMvc.perform(post("/api/wallets/deposit")
                        .with(httpBasic(buyer, "secret12"))
                        .header("Idempotency-Key", "dep-buy-" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accountId":%d,"asset":"USDT","amount":100000}
                                """.formatted(buyAcc)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/wallets/deposit")
                        .with(httpBasic(seller, "secret12"))
                        .header("Idempotency-Key", "dep-sell-" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accountId":%d,"asset":"BTC","amount":1}
                                """.formatted(sellAcc)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/orders")
                        .with(httpBasic(seller, "secret12"))
                        .header("Idempotency-Key", "ord-s-" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accountId":%d,"symbol":"BTC-USDT","side":"SELL","price":50000,"quantity":0.5}
                                """.formatted(sellAcc)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"));

        mockMvc.perform(post("/api/orders")
                        .with(httpBasic(buyer, "secret12"))
                        .header("Idempotency-Key", "ord-b-" + UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accountId":%d,"symbol":"BTC-USDT","side":"BUY","price":50000,"quantity":0.5}
                                """.formatted(buyAcc)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("FILLED"));

        mockMvc.perform(get("/api/trades/BTC-USDT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].quantity").value(0.5));

        mockMvc.perform(get("/api/blockchain/verify"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.blockCount").value(org.hamcrest.Matchers.greaterThan(0)));
    }

    @Test
    @DisplayName("ORDER-002 cancel releases freeze; IDEMPOTENCY replay")
    void cancelAndIdempotency() throws Exception {
        String user = "c_" + UUID.randomUUID().toString().substring(0, 6);
        long acc = createAccount(user);
        String depKey = "dep-" + UUID.randomUUID();

        MvcResult first = mockMvc.perform(post("/api/wallets/deposit")
                        .with(httpBasic(user, "secret12"))
                        .header("Idempotency-Key", depKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accountId":%d,"asset":"USDT","amount":1000}
                                """.formatted(acc)))
                .andExpect(status().isOk())
                .andReturn();

        MvcResult second = mockMvc.perform(post("/api/wallets/deposit")
                        .with(httpBasic(user, "secret12"))
                        .header("Idempotency-Key", depKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accountId":%d,"asset":"USDT","amount":1000}
                                """.formatted(acc)))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(second.getResponse().getContentAsString())
                .isEqualTo(first.getResponse().getContentAsString());

        MvcResult order = mockMvc.perform(post("/api/orders")
                        .with(httpBasic(user, "secret12"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accountId":%d,"symbol":"BTC-USDT","side":"BUY","price":10,"quantity":1}
                                """.formatted(acc)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andReturn();
        long orderId = objectMapper.readTree(order.getResponse().getContentAsString()).get("orderId").asLong();

        mockMvc.perform(delete("/api/orders/" + orderId).with(httpBasic(user, "secret12")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    private long createAccount(String username) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"secret12"}
                                """.formatted(username)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get("accountId").asLong();
    }
}
