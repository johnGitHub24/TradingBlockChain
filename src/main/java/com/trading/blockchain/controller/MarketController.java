package com.trading.blockchain.controller;

import com.trading.blockchain.dto.OrderBookResponse;
import com.trading.blockchain.dto.TradeResponse;
import com.trading.blockchain.repository.TradeRepository;
import com.trading.blockchain.service.OrderService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 【職責】市場查詢：訂單簿與成交。
 */
@RestController
public class MarketController {

    private final OrderService orderService;
    private final TradeRepository tradeRepository;

    public MarketController(OrderService orderService, TradeRepository tradeRepository) {
        this.orderService = orderService;
        this.tradeRepository = tradeRepository;
    }

    /**
     * GET /api/orderbook/{symbol}
     */
    @GetMapping("/api/orderbook/{symbol}")
    public OrderBookResponse orderBook(@PathVariable String symbol) {
        return orderService.orderBook(symbol);
    }

    /**
     * GET /api/trades/{symbol}
     */
    @GetMapping("/api/trades/{symbol}")
    public List<TradeResponse> trades(@PathVariable String symbol) {
        return tradeRepository.findBySymbolOrderByCreatedAtDesc(symbol.toUpperCase()).stream()
                .map(t -> new TradeResponse(
                        t.getId(), t.getSymbol(), t.getBuyOrderId(), t.getSellOrderId(),
                        t.getPrice(), t.getQuantity(), t.getCreatedAt()))
                .toList();
    }
}
