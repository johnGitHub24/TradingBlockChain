package com.trading.blockchain.service;

import com.trading.blockchain.domain.IdempotencyKey;
import com.trading.blockchain.repository.IdempotencyKeyRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Case IDEM-001（單元層）：{@link IdempotencyService#execute} 先佔 key、再執行、最後回填回應。
 *
 * <p>【職責】鎖定「佔 key 必須發生在業務動作之前」這個契約——順序反過來，併發同 key 就會各做一次。
 * <p>【技巧】用 {@link InOrder} 驗證 {@code saveAndFlush} 早於 action；回填的 JSON 直接讀佔位實體。
 * <p>【概念】唯一索引讓後到者排隊／失敗是 DB 行為，由整合層 {@code IdempotencyConcurrencyIntegrationTest} 驗證；
 * 這裡只驗證服務本身的呼叫順序與空 key 的放行。
 */
@ExtendWith(MockitoExtension.class)
class IdempotencyServiceTest {

    @Mock
    IdempotencyKeyRepository repository;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    @DisplayName("IDEM-001 execute claims the key (saveAndFlush) before running the action, then stores the response")
    @SuppressWarnings("unchecked")
    void claimsKeyBeforeAction() {
        IdempotencyService service = new IdempotencyService(repository, objectMapper);
        when(repository.saveAndFlush(any(IdempotencyKey.class))).thenAnswer(inv -> inv.getArgument(0));
        Supplier<List<String>> action = mock(Supplier.class);
        when(action.get()).thenReturn(List.of("order-1"));

        List<String> body = service.execute("key-1", 201, action);

        assertThat(body).containsExactly("order-1");
        InOrder order = inOrder(repository, action);
        ArgumentCaptor<IdempotencyKey> claim = ArgumentCaptor.forClass(IdempotencyKey.class);
        order.verify(repository).saveAndFlush(claim.capture());
        order.verify(action).get();
        assertThat(claim.getValue().getRequestKey()).isEqualTo("key-1");
        assertThat(claim.getValue().getResponseStatus()).isEqualTo(201);
        assertThat(claim.getValue().getResponseBody()).isEqualTo("[\"order-1\"]");
    }

    @Test
    @DisplayName("IDEM-001 blank key → action runs without claiming any key")
    void blankKeyPassesThrough() {
        IdempotencyService service = new IdempotencyService(repository, objectMapper);

        String body = service.execute("  ", 201, () -> "ok");

        assertThat(body).isEqualTo("ok");
        verifyNoInteractions(repository);
    }
}
