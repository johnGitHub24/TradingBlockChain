package com.trading.blockchain.matching;

import com.trading.blockchain.domain.OrderSide;
import com.trading.blockchain.domain.TradeOrder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Case MATCH-001：價格優先、時間優先排序。
 */
class PriceTimePriorityTest {

    @Test
    @DisplayName("MATCH-001 sell book: lower price first, then earlier time")
    void sellBookOrdering() {
        TradeOrder cheapLate = order(OrderSide.SELL, "90", Instant.parse("2026-01-01T00:00:02Z"), 2L);
        TradeOrder expensive = order(OrderSide.SELL, "100", Instant.parse("2026-01-01T00:00:01Z"), 1L);
        TradeOrder cheapEarly = order(OrderSide.SELL, "90", Instant.parse("2026-01-01T00:00:01Z"), 3L);
        List<TradeOrder> list = new ArrayList<>(List.of(cheapLate, expensive, cheapEarly));
        list.sort(PriceTimePriority.restingComparator(OrderSide.BUY));
        assertThat(list).containsExactly(cheapEarly, cheapLate, expensive);
    }

    @Test
    @DisplayName("MATCH-001 pricesCross when buy >= sell")
    void pricesCross() {
        TradeOrder buy = order(OrderSide.BUY, "100", Instant.now(), 1L);
        TradeOrder sell = order(OrderSide.SELL, "99", Instant.now(), 2L);
        assertThat(PriceTimePriority.pricesCross(buy, sell)).isTrue();
        TradeOrder sellHigh = order(OrderSide.SELL, "101", Instant.now(), 3L);
        assertThat(PriceTimePriority.pricesCross(buy, sellHigh)).isFalse();
    }

    private static TradeOrder order(OrderSide side, String price, Instant createdAt, long id) {
        TradeOrder o = new TradeOrder(1L, "BTC-USDT", side, new BigDecimal(price), new BigDecimal("1"));
        o.setId(id);
        o.setCreatedAt(createdAt);
        return o;
    }
}
