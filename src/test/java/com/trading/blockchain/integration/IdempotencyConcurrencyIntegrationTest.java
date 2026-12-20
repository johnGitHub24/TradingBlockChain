package com.trading.blockchain.integration;

import com.trading.blockchain.domain.LedgerEntry;
import com.trading.blockchain.domain.Wallet;
import com.trading.blockchain.repository.LedgerEntryRepository;
import com.trading.blockchain.repository.TradeOrderRepository;
import com.trading.blockchain.repository.WalletRepository;
import com.trading.blockchain.support.BlockChainFlows;
import com.trading.blockchain.support.BlockChainIntegrationTest;
import com.trading.blockchain.support.BlockChainTestFixtures;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 【職責】Idempotency 情境（EOS {@code testing.md} §風險情境測試）：同一個 {@code Idempotency-Key} 由多條執行緒
 * <b>同時</b>送出（循序重送已由 ORDER-002 覆蓋），下單只建一張單、入金只入一次。
 * <p>【技巧】除了比對每個回應是否同一筆（同 orderId／同錢包快照），還直接查 DB 筆數、凍結額、分錄數，
 * 證明「沒有第二筆扣款」而不只是「回了一樣的字」。
 * <p>【概念】「先查 key、再做事、最後存 key」在循序重送時正確，併發時 N 個請求會同時穿過「先查」。
 * 正確作法是在同一交易內<b>先佔 key</b>（唯一索引）再做事，後到者撞索引後回放原結果。
 * <p>【成對】IDEM-001 單元層＝{@code IdempotencyServiceTest}（先佔 key 再執行、空 key 不佔）；
 * 本類別的併發效果 integration-layer-only（唯一索引與交易隔離只在真 DB 成立）。IDEM-002 integration-only。
 */
@BlockChainIntegrationTest
@DisplayName("Idempotency concurrency integration (IDEM)")
class IdempotencyConcurrencyIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private WalletRepository walletRepository;
    @Autowired
    private TradeOrderRepository tradeOrderRepository;
    @Autowired
    private LedgerEntryRepository ledgerEntryRepository;

    @Test
    @DisplayName("IDEM-001: same Idempotency-Key x 8 concurrent POST /api/orders → one orderId, one order, frozen once")
    void concurrentSameKeyOrder_createsSingleOrder() throws Exception {
        JsonNode fx = BlockChainTestFixtures.load("order", "IDEM-001");
        String quote = fx.get("quoteAsset").asText();
        String user = BlockChainFlows.uniqueUser("idem1");
        long acc = BlockChainFlows.createAccount(mockMvc, objectMapper, user);
        BlockChainFlows.seed(mockMvc, user, acc, quote, fx.get("seedQuote").decimalValue());
        String key = "idem-001-" + UUID.randomUUID();

        // When：N 條執行緒同一瞬間送同一個 key
        List<MockHttpServletResponse> responses = BlockChainFlows.runConcurrently(fx.get("threads").asInt(),
                i -> () -> BlockChainFlows.placeOrder(mockMvc, user, acc, fx.get("symbol").asText(),
                        fx.get("side").asText(), fx.get("price").decimalValue(),
                        fx.get("quantity").decimalValue(), key));

        // Then：全部 201 且回同一張單
        assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsOnly(201);
        Set<Long> orderIds = responses.stream()
                .map(r -> readTree(r).get("orderId").asLong())
                .collect(Collectors.toSet());
        assertThat(orderIds).hasSize(1);

        // Then：DB 只有一張單、只凍結一次
        long orders = tradeOrderRepository.findAll().stream()
                .filter(o -> o.getAccountId().equals(acc))
                .count();
        assertThat(orders).isEqualTo(1);
        Wallet wallet = walletRepository.findByAccountIdAndAsset(acc, quote).orElseThrow();
        assertThat(wallet.getFrozenBalance()).isEqualByComparingTo(fx.get("expectedFrozen").decimalValue());
        assertThat(wallet.available()).isEqualByComparingTo(fx.get("expectedAvailable").decimalValue());
    }

    @Test
    @DisplayName("IDEM-002: same Idempotency-Key x 8 concurrent POST /api/wallets/deposit → credited once, one ledger line")
    void concurrentSameKeyDeposit_creditsOnce() throws Exception {
        JsonNode fx = BlockChainTestFixtures.load("wallet", "IDEM-002");
        String asset = fx.get("asset").asText();
        String user = BlockChainFlows.uniqueUser("idem2");
        long acc = BlockChainFlows.createAccount(mockMvc, objectMapper, user);
        String key = "idem-002-" + UUID.randomUUID();
        BigDecimal amount = fx.get("amount").decimalValue();

        // When：N 條執行緒同一瞬間用同一個 key 入金
        List<MockHttpServletResponse> responses = BlockChainFlows.runConcurrently(fx.get("threads").asInt(),
                i -> () -> BlockChainFlows.deposit(mockMvc, user, acc, asset, amount, key));

        // Then：全部 200 且回同一個錢包快照（同一筆入金的結果）
        assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsOnly(200);
        Set<String> bodies = responses.stream()
                .map(r -> readTree(r).get("balance").decimalValue().stripTrailingZeros().toPlainString())
                .collect(Collectors.toSet());
        assertThat(bodies).hasSize(1);

        // Then：錢包只加一次；分錄只有一筆入金，且加總＝balance
        Wallet wallet = walletRepository.findByAccountIdAndAsset(acc, asset).orElseThrow();
        assertThat(wallet.getBalance()).isEqualByComparingTo(fx.get("expectedBalance").decimalValue());
        List<LedgerEntry> lines = ledgerEntryRepository.findByAccountIdOrderByCreatedAtAsc(acc).stream()
                .filter(e -> asset.equals(e.getAsset()))
                .toList();
        assertThat(lines).hasSize(fx.get("expectedDepositLedgerLines").asInt());
        assertThat(lines.stream().map(LedgerEntry::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add))
                .isEqualByComparingTo(wallet.getBalance());
    }

    private JsonNode readTree(MockHttpServletResponse response) {
        try {
            return objectMapper.readTree(response.getContentAsString());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
