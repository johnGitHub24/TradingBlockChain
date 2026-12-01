package com.trading.blockchain.repository;

import com.trading.blockchain.domain.OrderSide;
import com.trading.blockchain.domain.OrderStatus;
import com.trading.blockchain.domain.TradeOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

/** 【職責】TradeOrder 持久化。 */
public interface TradeOrderRepository extends JpaRepository<TradeOrder, Long> {
    List<TradeOrder> findBySymbolAndStatusInOrderByCreatedAtAsc(String symbol, Collection<OrderStatus> statuses);

    List<TradeOrder> findBySymbolAndSideAndStatusIn(String symbol, OrderSide side, Collection<OrderStatus> statuses);
}
