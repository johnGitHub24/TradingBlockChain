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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * AUTH-001 JWT 登入；AUTH-002 BOLA 拒絕對他人帳戶入金。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Tag("integration")
class AuthBolaIntegrationTest {

    @Autowired
    MockMvc mockMvc;
    @Autowired
    ObjectMapper objectMapper;

    @Test
    @DisplayName("AUTH-001 login returns Bearer JWT")
    void loginJwt() throws Exception {
        String user = "jwt_" + UUID.randomUUID().toString().substring(0, 6);
        createAccount(user);
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"secret12"}
                                """.formatted(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isString())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.accountId").isNumber());
    }

    @Test
    @DisplayName("AUTH-002 BOLA: cannot deposit into another account")
    void bolaRejectsForeignDeposit() throws Exception {
        String a = "a_" + UUID.randomUUID().toString().substring(0, 6);
        String b = "b_" + UUID.randomUUID().toString().substring(0, 6);
        long accA = createAccount(a);
        long accB = createAccount(b);

        mockMvc.perform(post("/api/wallets/deposit")
                        .with(httpBasic(a, "secret12"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accountId":%d,"asset":"USDT","amount":10}
                                """.formatted(accB)))
                .andExpect(status().isForbidden());

        // JWT path also blocked
        MvcResult login = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"secret12"}
                                """.formatted(a)))
                .andExpect(status().isOk())
                .andReturn();
        String token = objectMapper.readTree(login.getResponse().getContentAsString()).get("accessToken").asText();
        assertThat(token).isNotBlank();

        mockMvc.perform(post("/api/wallets/deposit")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accountId":%d,"asset":"USDT","amount":10}
                                """.formatted(accB)))
                .andExpect(status().isForbidden());

        // own account still OK
        mockMvc.perform(post("/api/wallets/deposit")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accountId":%d,"asset":"USDT","amount":10}
                                """.formatted(accA)))
                .andExpect(status().isOk());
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
