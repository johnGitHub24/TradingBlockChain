package com.trading.blockchain.support;

import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.IntFunction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * 【職責】風險情境測試共用的 HTTP 步驟（開戶、入金、下單、轉帳）與「起跑槍」併發執行器。
 * <p>【技巧】每個步驟都走真正的 MockMvc＋HTTP Basic，經過 Security、Controller、交易邊界，
 * 與使用者實際呼叫的路徑一致；回傳 {@link MockHttpServletResponse}，由測試自己判斷狀態碼。
 * <p>【概念】每個案例用 {@link #uniqueUser(String)} 自建專用使用者／帳戶，不和 Demo 種子資料或其他案例搶同一列。
 */
public final class BlockChainFlows {

    /** 測試帳戶統一密碼（D 級假值）。 */
    public static final String PASSWORD = "secret12";

    private BlockChainFlows() {
    }

    /** 產生不重複的使用者名稱。 */
    public static String uniqueUser(String prefix) {
        return prefix + "_" + UUID.randomUUID().toString().substring(0, 8);
    }

    /** 開戶並回傳 accountId。 */
    public static long createAccount(MockMvc mvc, ObjectMapper mapper, String username) throws Exception {
        MockHttpServletResponse res = mvc.perform(post("/api/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"%s","password":"%s"}
                                """.formatted(username, PASSWORD)))
                .andReturn().getResponse();
        assertThat(res.getStatus()).as("create account %s", username).isEqualTo(201);
        return mapper.readTree(res.getContentAsString()).get("accountId").asLong();
    }

    /** 入金（idempotencyKey 可為 null）。 */
    public static MockHttpServletResponse deposit(MockMvc mvc, String username, long accountId,
                                                  String asset, BigDecimal amount, String idempotencyKey)
            throws Exception {
        MockHttpServletRequestBuilder req = post("/api/wallets/deposit")
                .with(httpBasic(username, PASSWORD))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"accountId":%d,"asset":"%s","amount":%s}
                        """.formatted(accountId, asset, amount.toPlainString()));
        if (idempotencyKey != null) {
            req.header("Idempotency-Key", idempotencyKey);
        }
        return mvc.perform(req).andReturn().getResponse();
    }

    /** 入金並要求 200（準備 Given 用）。 */
    public static void seed(MockMvc mvc, String username, long accountId, String asset, BigDecimal amount)
            throws Exception {
        assertThat(deposit(mvc, username, accountId, asset, amount, null).getStatus())
                .as("seed deposit %s %s", asset, amount).isEqualTo(200);
    }

    /** 下限價單（idempotencyKey 可為 null）。 */
    public static MockHttpServletResponse placeOrder(MockMvc mvc, String username, long accountId, String symbol,
                                                     String side, BigDecimal price, BigDecimal quantity,
                                                     String idempotencyKey) throws Exception {
        MockHttpServletRequestBuilder req = post("/api/orders")
                .with(httpBasic(username, PASSWORD))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"accountId":%d,"symbol":"%s","side":"%s","price":%s,"quantity":%s}
                        """.formatted(accountId, symbol, side, price.toPlainString(), quantity.toPlainString()));
        if (idempotencyKey != null) {
            req.header("Idempotency-Key", idempotencyKey);
        }
        return mvc.perform(req).andReturn().getResponse();
    }

    /** 鏈上入金（mock 合約 deposit）。 */
    public static MockHttpServletResponse chainDeposit(MockMvc mvc, String username, long accountId,
                                                       BigDecimal amount) throws Exception {
        return mvc.perform(post("/api/chain/deposit")
                        .with(httpBasic(username, PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"accountId":%d,"amount":%s}
                                """.formatted(accountId, amount.toPlainString())))
                .andReturn().getResponse();
    }

    /** 鏈上轉帳。 */
    public static MockHttpServletResponse transfer(MockMvc mvc, String username, long fromAccountId,
                                                   long toAccountId, BigDecimal amount) throws Exception {
        return mvc.perform(post("/api/transfers")
                        .with(httpBasic(username, PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fromAccountId":%d,"toAccountId":%d,"amount":%s}
                                """.formatted(fromAccountId, toAccountId, amount.toPlainString())))
                .andReturn().getResponse();
    }

    /**
     * 【職責】N 條執行緒同時執行 {@code task}，收集每條的結果。
     * <p>【技巧】先等全部就位（ready）再一起放行（start），把「同時」的機率拉到最高；
     * 執行緒內的例外會在 {@link Future#get} 拋出，讓測試直接失敗而不是被吞掉；每個等待都有上限，避免卡死。
     */
    public static <T> List<T> runConcurrently(int threads, IntFunction<Callable<T>> task) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<T>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                Callable<T> body = task.apply(i);
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    start.await();
                    return body.call();
                }));
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).as("all threads ready").isTrue();
            start.countDown();
            List<T> results = new ArrayList<>();
            for (Future<T> f : futures) {
                results.add(f.get(60, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }
}
