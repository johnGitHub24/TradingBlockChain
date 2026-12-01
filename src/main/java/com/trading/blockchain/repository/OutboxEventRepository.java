package com.trading.blockchain.repository;

import com.trading.blockchain.domain.OutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * 【職責】OutboxEvent 持久化。
 */
public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {

    List<OutboxEvent> findTop50ByPublishedFalseOrderByIdAsc();
}
