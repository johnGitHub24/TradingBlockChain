package com.trading.blockchain.integration;

import com.trading.blockchain.chain.ChainGateway;
import com.trading.blockchain.chain.DemoAddressBook;
import com.trading.blockchain.config.ChainProperties;
import com.trading.blockchain.domain.LedgerEntry;
import com.trading.blockchain.domain.OrderStatus;
import com.trading.blockchain.domain.Trade;
import com.trading.blockchain.domain.TradeOrder;
import com.trading.blockchain.domain.Wallet;
import com.trading.blockchain.repository.LedgerEntryRepository;
import com.trading.blockchain.repository.TradeOrderRepository;
import com.trading.blockchain.repository.TradeRepository;
import com.trading.blockchain.repository.WalletRepository;
import com.trading.blockchain.service.BlockchainLedgerService;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 【職責】Concurrency 情境（EOS {@code testing.md} §風險情境測試）：多執行緒同時走「改餘額」的三條路徑——
 * 下單凍結（CONC-001）、撮合成交（CONC-002）、鏈上轉帳（CONC-003），驗證不超額、不為負、帳與餘額一致、Hash Chain 仍完整。
 * <p>【技巧】{@link BlockChainFlows#runConcurrently} 以兩個 CountDownLatch 當起跑槍，所有請求同一瞬間打進
 * MockMvc（經 Security＋Controller＋交易邊界）；斷言一律查資料庫最終狀態，不只數回應。
 * <p>【概念】單執行緒測試永遠看不到「先讀再寫」的 lost update 與「同時讀到同一個鏈尾」的區塊分叉；
 * 只有真 DB＋真併發才會現形。每案自建專用使用者與專用交易對（{@code CONCA-USDT}…），不與其他案例的簿上單撮合。
 * <p>【成對】integration-layer-only：鎖、交易隔離與唯一索引只在真 DB 上成立，單元層 Mock 無法驗證
 * （單元層的餘額規則由 {@code WalletTest}／WALLET-001 負責）。
 */
@BlockChainIntegrationTest
@DisplayName("Trading concurrency integration (CONC)")
class TradingConcurrencyIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private WalletRepository walletRepository;
    @Autowired
    private TradeOrderRepository tradeOrderRepository;
    @Autowired
    private TradeRepository tradeRepository;
    @Autowired
    private LedgerEntryRepository ledgerEntryRepository;
    @Autowired
    private BlockchainLedgerService blockchainLedgerService;
    @Autowired
    private ChainGateway chainGateway;
    @Autowired
    private ChainProperties chainProperties;

    @Test
    @DisplayName("CONC-001: same user x 10 concurrent BUY (300 each) on 1000 USDT → exactly 3 accepted, frozen 900, never negative")
    void concurrentBuys_neverOverFreeze() throws Exception {
        JsonNode fx = BlockChainTestFixtures.load("wallet", "CONC-001");
        String quote = fx.get("quoteAsset").asText();
        String user = BlockChainFlows.uniqueUser("conc1");
        long acc = BlockChainFlows.createAccount(mockMvc, objectMapper, user);
        BlockChainFlows.seed(mockMvc, user, acc, quote, fx.get("seedQuote").decimalValue());

        // When：同一帳戶 N 筆買單同時送出，每筆都要凍結 price×quantity 的 USDT
        List<MockHttpServletResponse> responses = BlockChainFlows.runConcurrently(fx.get("threads").asInt(),
                i -> () -> BlockChainFlows.placeOrder(mockMvc, user, acc, fx.get("symbol").asText(),
                        fx.get("side").asText(), fx.get("price").decimalValue(),
                        fx.get("quantity").decimalValue(), null));

        // Then：成功筆數＝餘額能負擔的筆數；其餘一律是「餘額不足」400，不得出現 409／500
        long accepted = responses.stream().filter(r -> r.getStatus() == 201).count();
        assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsOnly(201, 400);
        assertThat(accepted).isEqualTo(fx.get("expectedSuccess").asLong());

        // Then：DB 終態——凍結＝成功筆數×名目、可用不為負、balance 未變、掛單數＝成功筆數
        Wallet wallet = walletRepository.findByAccountIdAndAsset(acc, quote).orElseThrow();
        assertThat(wallet.getFrozenBalance()).isEqualByComparingTo(fx.get("expectedFrozen").decimalValue());
        assertThat(wallet.available()).isEqualByComparingTo(fx.get("expectedAvailable").decimalValue());
        assertThat(wallet.available().signum()).isGreaterThanOrEqualTo(0);
        assertThat(wallet.getBalance()).isEqualByComparingTo(fx.get("seedQuote").decimalValue());
        long openOrders = ordersOf(acc).stream().filter(o -> o.getStatus() == OrderStatus.OPEN).count();
        assertThat(openOrders).isEqualTo(accepted);

        // Then：分錄加總＝錢包 balance（凍結不過帳）；Hash Chain 沒有分叉
        assertThat(ledgerSum(acc, quote)).isEqualByComparingTo(wallet.getBalance());
        assertThat(blockchainLedgerService.verify().valid()).isTrue();
    }

    @Test
    @DisplayName("CONC-002: 10 buyers x 0.3 concurrently hit one resting SELL 1.0 → filled exactly 1.0, no oversell, ledger balanced")
    void concurrentBuyers_neverOverfillRestingSell() throws Exception {
        JsonNode fx = BlockChainTestFixtures.load("order", "CONC-002");
        String symbol = fx.get("symbol").asText();
        String base = fx.get("baseAsset").asText();
        String quote = fx.get("quoteAsset").asText();
        BigDecimal price = fx.get("price").decimalValue();

        // Given：賣方掛 1 張賣單在簿上
        String seller = BlockChainFlows.uniqueUser("conc2s");
        long sellerAcc = BlockChainFlows.createAccount(mockMvc, objectMapper, seller);
        BlockChainFlows.seed(mockMvc, seller, sellerAcc, base, fx.get("sellerSeedBase").decimalValue());
        assertThat(BlockChainFlows.placeOrder(mockMvc, seller, sellerAcc, symbol, "SELL", price,
                fx.get("sellQuantity").decimalValue(), null).getStatus()).isEqualTo(201);

        // Given：N 位買方各自入金
        int n = fx.get("buyers").asInt();
        List<String> buyers = new ArrayList<>();
        List<Long> buyerAccs = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            String u = BlockChainFlows.uniqueUser("conc2b" + i);
            long a = BlockChainFlows.createAccount(mockMvc, objectMapper, u);
            BlockChainFlows.seed(mockMvc, u, a, quote, fx.get("buyerSeedQuote").decimalValue());
            buyers.add(u);
            buyerAccs.add(a);
        }

        // When：N 位買方同時吃同一張賣單
        BigDecimal buyQty = fx.get("buyQuantity").decimalValue();
        List<MockHttpServletResponse> responses = BlockChainFlows.runConcurrently(n,
                i -> () -> BlockChainFlows.placeOrder(mockMvc, buyers.get(i), buyerAccs.get(i), symbol, "BUY",
                        price, buyQty, null));

        // Then：每位買方餘額都夠，全部應被受理
        assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsOnly(201);

        // Then：總成交量＝賣單數量（不超賣）；賣單 FILLED；買方成交分佈＝3 全成＋1 部分成交
        BigDecimal filled = tradeRepository.findAll().stream()
                .filter(t -> symbol.equals(t.getSymbol()))
                .map(Trade::getQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(filled).isEqualByComparingTo(fx.get("expectedFilledTotal").decimalValue());
        TradeOrder sellOrder = ordersOf(sellerAcc).get(0);
        assertThat(sellOrder.getStatus()).isEqualTo(OrderStatus.FILLED);
        Map<OrderStatus, Long> buyerStatuses = buyerAccs.stream()
                .flatMap(a -> ordersOf(a).stream())
                .collect(Collectors.groupingBy(TradeOrder::getStatus, Collectors.counting()));
        assertThat(buyerStatuses.getOrDefault(OrderStatus.FILLED, 0L))
                .isEqualTo(fx.get("expectedFullyFilledBuyers").asLong());
        assertThat(buyerStatuses.getOrDefault(OrderStatus.PARTIALLY_FILLED, 0L))
                .isEqualTo(fx.get("expectedPartiallyFilledBuyers").asLong());

        // Then：賣方 base 歸零、凍結歸零；資產守恆（base 全在買方手上、quote 總量不變）
        Wallet sellerBase = walletRepository.findByAccountIdAndAsset(sellerAcc, base).orElseThrow();
        assertThat(sellerBase.getBalance()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(sellerBase.getFrozenBalance()).isEqualByComparingTo(BigDecimal.ZERO);
        BigDecimal buyersBase = BigDecimal.ZERO;
        BigDecimal totalQuote = walletBalance(sellerAcc, quote);
        for (long a : buyerAccs) {
            buyersBase = buyersBase.add(walletBalance(a, base));
            totalQuote = totalQuote.add(walletBalance(a, quote));
            Wallet q = walletRepository.findByAccountIdAndAsset(a, quote).orElseThrow();
            assertThat(q.available().signum()).as("buyer %d available", a).isGreaterThanOrEqualTo(0);
        }
        assertThat(buyersBase).isEqualByComparingTo(fx.get("sellQuantity").decimalValue());
        assertThat(totalQuote).isEqualByComparingTo(
                fx.get("buyerSeedQuote").decimalValue().multiply(BigDecimal.valueOf(n)));

        // Then：雙式記帳——每個帳戶每種資產的分錄加總＝錢包 balance；Hash Chain 完整
        for (long a : concat(sellerAcc, buyerAccs)) {
            assertThat(ledgerSum(a, base)).as("ledger %d %s", a, base).isEqualByComparingTo(walletBalance(a, base));
            assertThat(ledgerSum(a, quote)).as("ledger %d %s", a, quote).isEqualByComparingTo(walletBalance(a, quote));
        }
        assertThat(blockchainLedgerService.verify().valid()).isTrue();
    }

    @Test
    @DisplayName("CONC-003: same sender x 10 concurrent chain transfers (30 each) on 100 → exactly 3 confirmed, chain balance never negative")
    void concurrentTransfers_neverOverspend() throws Exception {
        JsonNode fx = BlockChainTestFixtures.load("transfer", "CONC-003");
        String sender = BlockChainFlows.uniqueUser("conc3a");
        String receiver = BlockChainFlows.uniqueUser("conc3b");
        long from = BlockChainFlows.createAccount(mockMvc, objectMapper, sender);
        long to = BlockChainFlows.createAccount(mockMvc, objectMapper, receiver);
        assertThat(BlockChainFlows.chainDeposit(mockMvc, sender, from, fx.get("seedChain").decimalValue())
                .getStatus()).isEqualTo(200);

        // When：同一付款方 N 筆轉帳同時送出
        BigDecimal amount = fx.get("amount").decimalValue();
        List<MockHttpServletResponse> responses = BlockChainFlows.runConcurrently(fx.get("threads").asInt(),
                i -> () -> BlockChainFlows.transfer(mockMvc, sender, from, to, amount));

        // Then：成功筆數＝鏈上餘額能負擔的筆數；其餘一律是合約拒絕「Insufficient balance」409，不得 500
        long confirmed = responses.stream().filter(r -> r.getStatus() == 200).count();
        assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsOnly(200, 409);
        assertThat(confirmed).isEqualTo(fx.get("expectedSuccess").asLong());

        // Then：鏈上餘額守恆且不為負；帳本（分錄加總）＝鏈上餘額；Hash Chain 完整
        BigDecimal senderChain = chainGateway.balanceOf(DemoAddressBook.addressOf(from));
        BigDecimal receiverChain = chainGateway.balanceOf(DemoAddressBook.addressOf(to));
        assertThat(senderChain).isEqualByComparingTo(fx.get("expectedSenderChainBalance").decimalValue());
        assertThat(receiverChain).isEqualByComparingTo(fx.get("expectedReceiverChainBalance").decimalValue());
        assertThat(senderChain.signum()).isGreaterThanOrEqualTo(0);
        String chainAsset = chainProperties.assetSymbol();
        assertThat(ledgerSum(from, chainAsset)).isEqualByComparingTo(senderChain);
        assertThat(ledgerSum(to, chainAsset)).isEqualByComparingTo(receiverChain);
        assertThat(blockchainLedgerService.verify().valid()).isTrue();
    }

    private List<TradeOrder> ordersOf(long accountId) {
        return tradeOrderRepository.findAll().stream()
                .filter(o -> o.getAccountId().equals(accountId))
                .toList();
    }

    private BigDecimal walletBalance(long accountId, String asset) {
        return walletRepository.findByAccountIdAndAsset(accountId, asset)
                .map(Wallet::getBalance)
                .orElse(BigDecimal.ZERO);
    }

    private BigDecimal ledgerSum(long accountId, String asset) {
        return ledgerEntryRepository.findByAccountIdOrderByCreatedAtAsc(accountId).stream()
                .filter(e -> asset.equals(e.getAsset()))
                .map(LedgerEntry::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static List<Long> concat(long first, List<Long> rest) {
        List<Long> all = new ArrayList<>();
        all.add(first);
        all.addAll(rest);
        return all;
    }
}
