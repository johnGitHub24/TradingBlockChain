package com.trading.blockchain.repository;

import com.trading.blockchain.domain.Trade;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** 【職責】Trade 持久化。 */
public interface TradeRepository extends JpaRepository<Trade, Long> {
    List<Trade> findBySymbolOrderByCreatedAtDesc(String symbol);
}
