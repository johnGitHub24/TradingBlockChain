package com.trading.blockchain.matching;

import com.trading.blockchain.domain.OrderSide;
import com.trading.blockchain.domain.TradeOrder;

import java.util.Comparator;

/**
 * 【職責】價格優先、時間優先比較器（純函式）。
 * <p>【概念】買：價高優先；賣：價低優先；同價則早掛優先。
 */
public final class PriceTimePriority {

    private PriceTimePriority() {
    }

    /**
     * 對手方簿上排序：對 BUY 掛單，對手為賣單（價低→早）；對 SELL 掛單，對手為買單（價高→早）。
     */
    public static Comparator<TradeOrder> restingComparator(OrderSide incomingSide) {
        if (incomingSide == OrderSide.BUY) {
            return Comparator
                    .comparing(TradeOrder::getPrice)
                    .thenComparing(TradeOrder::getCreatedAt)
                    .thenComparing(TradeOrder::getId);
        }
        return Comparator
                .comparing(TradeOrder::getPrice, Comparator.reverseOrder())
                .thenComparing(TradeOrder::getCreatedAt)
                .thenComparing(TradeOrder::getId);
    }

    /**
     * 是否可撮合：買價 ≥ 賣價。
     */
    public static boolean pricesCross(TradeOrder buy, TradeOrder sell) {
        return buy.getPrice().compareTo(sell.getPrice()) >= 0;
    }
}
