package com.trading.blockchain.outbox;

/**
 * 【職責】Outbox 發布埠（可換成 Kafka／MQ）。
 */
public interface OutboxPublisher {

    /**
     * 發布一則事件。
     */
    void publish(String topic, String aggregateId, String payload);
}
