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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * TRANSFER-001／002：鏈上入金＋轉帳 → 帳本／鏈驗證（mock mode）。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Tag("integration")
class OnChainTransferIntegrationTest {

    @Autowired
    MockMvc mockMvc;
    @Autowired
    ObjectMapper objectMapper;

    @Test
    @DisplayName("TRANSFER-001 chain deposit + transfer + ledger + verify")
    void transferFlow() throws Exception {
        String alice = "alice_" + UUID.randomUUID().toString().substring(0, 6);
        String bob = "bob_" + UUID.randomUUID().toString().substring(0, 6);
        long aliceAcc = createAccount(alice);
        long bobAcc = createAccount(bob);

        mockMvc.perform(post("/api/chain/deposit")
                        .with(httpBasic(alice, "secret12"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accountId":%d,"amount":100}
                                """.formatted(aliceAcc)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.chainMode").value("mock"));

        MvcResult transfer = mockMvc.perform(post("/api/transfers")
                        .with(httpBasic(alice, "secret12"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fromAccountId":%d,"toAccountId":%d,"amount":40}
                                """.formatted(aliceAcc, bobAcc)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.txHash").isString())
                .andReturn();

        JsonNode body = objectMapper.readTree(transfer.getResponse().getContentAsString());
        String transferId = body.get("transferId").asText();
        assertThat(transferId).startsWith("TX-");

        mockMvc.perform(get("/api/transfers/" + transferId)
                        .with(httpBasic(alice, "secret12")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        mockMvc.perform(get("/api/ledger/" + bobAcc)
                        .with(httpBasic(bob, "secret12")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.amount == 40)]").isNotEmpty());

        mockMvc.perform(get("/api/blockchain/verify"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true));
    }

    @Test
    @DisplayName("TRANSFER-002 BOLA: cannot transfer from others account")
    void bolaFromAccount() throws Exception {
        String alice = "a2_" + UUID.randomUUID().toString().substring(0, 6);
        String bob = "b2_" + UUID.randomUUID().toString().substring(0, 6);
        long aliceAcc = createAccount(alice);
        long bobAcc = createAccount(bob);

        mockMvc.perform(post("/api/transfers")
                        .with(httpBasic(bob, "secret12"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fromAccountId":%d,"toAccountId":%d,"amount":1}
                                """.formatted(aliceAcc, bobAcc)))
                .andExpect(status().isForbidden());
    }

    private long createAccount(String username) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"secret12"}
                                """.formatted(username)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("accountId").asLong();
    }
}
