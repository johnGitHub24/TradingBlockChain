package com.trading.blockchain.outbox;

import com.trading.blockchain.domain.OutboxEvent;
import com.trading.blockchain.repository.OutboxEventRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Case OUTBOX-001：Relay 發布並標記 published。
 */
@ExtendWith(MockitoExtension.class)
class OutboxRelayTest {

    @Mock
    OutboxEventRepository outboxEventRepository;
    @Mock
    OutboxPublisher outboxPublisher;
    @InjectMocks
    OutboxRelay outboxRelay;

    @Test
    @DisplayName("OUTBOX-001 publishBatch marks events published")
    void publishBatch() {
        OutboxEvent event = new OutboxEvent("trades", "1", "payload");
        when(outboxEventRepository.findTop50ByPublishedFalseOrderByIdAsc()).thenReturn(List.of(event));

        int n = outboxRelay.publishBatch();
        assertThat(n).isEqualTo(1);
        assertThat(event.isPublished()).isTrue();
        assertThat(event.getPublishedAt()).isNotNull();
        verify(outboxPublisher).publish("trades", "1", "payload");
    }
}
