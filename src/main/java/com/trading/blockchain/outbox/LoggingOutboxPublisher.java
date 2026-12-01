package com.trading.blockchain.outbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 【職責】預設 sink：記日誌並保留最近事件供 Demo／測試查詢（無 Kafka 依賴）。
 */
@Component
public class LoggingOutboxPublisher implements OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(LoggingOutboxPublisher.class);
    private final List<String> recent = Collections.synchronizedList(new ArrayList<>());

    @Override
    public void publish(String topic, String aggregateId, String payload) {
        String line = topic + "|" + aggregateId + "|" + payload;
        recent.add(line);
        while (recent.size() > 100) {
            recent.remove(0);
        }
        log.info("OUTBOX published topic={} aggregateId={} payload={}", topic, aggregateId, payload);
    }

    /**
     * 最近發布列（測試用）。
     */
    public List<String> recentEvents() {
        synchronized (recent) {
            return List.copyOf(recent);
        }
    }
}
