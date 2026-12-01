package com.trading.blockchain.outbox;

import com.trading.blockchain.domain.OutboxEvent;
import com.trading.blockchain.repository.OutboxEventRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/**
 * 【職責】定時撈取未發布 Outbox 並呼叫 Publisher，成功後標記 published。
 * <p>【技巧】小批次 Top50；失敗不標記以便重試。
 */
@Component
public class OutboxRelay {

    private final OutboxEventRepository outboxEventRepository;
    private final OutboxPublisher outboxPublisher;

    public OutboxRelay(OutboxEventRepository outboxEventRepository, OutboxPublisher outboxPublisher) {
        this.outboxEventRepository = outboxEventRepository;
        this.outboxPublisher = outboxPublisher;
    }

    /**
     * 每 2 秒掃一次。
     */
    @Scheduled(fixedDelayString = "${trading.outbox.poll-ms:2000}")
    @Transactional
    public int publishBatch() {
        List<OutboxEvent> batch = outboxEventRepository.findTop50ByPublishedFalseOrderByIdAsc();
        for (OutboxEvent event : batch) {
            outboxPublisher.publish(event.getTopic(), event.getAggregateId(), event.getPayload());
            event.setPublished(true);
            event.setPublishedAt(Instant.now());
        }
        return batch.size();
    }
}
