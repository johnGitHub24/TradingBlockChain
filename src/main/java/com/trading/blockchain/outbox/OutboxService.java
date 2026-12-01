package com.trading.blockchain.outbox;

import com.trading.blockchain.domain.OutboxEvent;
import com.trading.blockchain.repository.OutboxEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 【職責】業務交易內寫入 Outbox。
 */
@Service
public class OutboxService {

    private final OutboxEventRepository outboxEventRepository;

    public OutboxService(OutboxEventRepository outboxEventRepository) {
        this.outboxEventRepository = outboxEventRepository;
    }

    /**
     * 追加未發布事件（須與業務同一 @Transactional）。
     */
    @Transactional
    public void enqueue(String topic, String aggregateId, String payload) {
        outboxEventRepository.save(new OutboxEvent(topic, aggregateId, payload));
    }
}
