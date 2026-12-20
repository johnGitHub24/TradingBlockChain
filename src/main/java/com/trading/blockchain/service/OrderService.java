package com.trading.blockchain.service;

import com.trading.blockchain.domain.OrderStatus;
import com.trading.blockchain.domain.TradeOrder;
import com.trading.blockchain.dto.OrderBookLevel;
import com.trading.blockchain.dto.OrderBookResponse;
import com.trading.blockchain.dto.OrderResponse;
import com.trading.blockchain.dto.PlaceOrderRequest;
import com.trading.blockchain.cache.OrderBookCache;
import com.trading.blockchain.matching.MatchingEngine;
import com.trading.blockchain.repository.TradeOrderRepository;
import com.trading.blockchain.security.AccountOwnershipGuard;
import com.trading.blockchain.service.RiskService.FreezeSpec;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 【職責】委託生命週期：下單凍結、撮合、取消解凍。
 */
@Service
public class OrderService {

    private final TradeOrderRepository tradeOrderRepository;
    private final RiskService riskService;
    private final WalletService walletService;
    private final MatchingEngine matchingEngine;
    private final AuditService auditService;
    private final BlockchainLedgerService blockchainLedgerService;
    private final AccountOwnershipGuard ownershipGuard;
    private final OrderBookCache orderBookCache;

    public OrderService(TradeOrderRepository tradeOrderRepository,
                        RiskService riskService,
                        WalletService walletService,
                        MatchingEngine matchingEngine,
                        AuditService auditService,
                        BlockchainLedgerService blockchainLedgerService,
                        AccountOwnershipGuard ownershipGuard,
                        OrderBookCache orderBookCache) {
        this.tradeOrderRepository = tradeOrderRepository;
        this.riskService = riskService;
        this.walletService = walletService;
        this.matchingEngine = matchingEngine;
        this.auditService = auditService;
        this.blockchainLedgerService = blockchainLedgerService;
        this.ownershipGuard = ownershipGuard;
        this.orderBookCache = orderBookCache;
    }

    /**
     * 下單並嘗試撮合。
     * <p>【技巧】擁有權檢查後立刻 {@link BlockchainLedgerService#lockChain()}：風控讀餘額、凍結、撮合結算都在鎖內，
     * 同一帳戶 N 筆併發買單會一筆接一筆看到前一筆的凍結結果，不會超額凍結，也不會撞樂觀鎖 409。
     */
    @Transactional
    public OrderResponse place(PlaceOrderRequest request) {
        ownershipGuard.requireOwnsAccount(request.accountId());
        blockchainLedgerService.lockChain();
        String symbol = request.symbol().toUpperCase();
        FreezeSpec freeze = riskService.validateAndFreezeSpec(
                request.accountId(), symbol, request.side(), request.price(), request.quantity());
        walletService.freeze(request.accountId(), freeze.asset(), freeze.amount());

        TradeOrder order = tradeOrderRepository.save(new TradeOrder(
                request.accountId(), symbol, request.side(), request.price(), request.quantity()));
        blockchainLedgerService.appendBlock(
                request.side() + " " + symbol + " qty=" + request.quantity() + " px=" + request.price()
                        + " orderId=" + order.getId());
        matchingEngine.match(order);
        order = tradeOrderRepository.findById(order.getId()).orElseThrow();
        orderBookCache.evict(symbol);
        auditService.record(request.accountId(), "ORDER_PLACE", "orderId=" + order.getId());
        return toResponse(order);
    }

    /**
     * 取消委託並解凍剩餘。
     */
    @Transactional
    public OrderResponse cancel(Long orderId) {
        blockchainLedgerService.lockChain();
        TradeOrder order = tradeOrderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("order not found"));
        ownershipGuard.requireOwnsAccount(order.getAccountId());
        BigDecimal remaining = order.remaining();
        order.cancel();
        tradeOrderRepository.save(order);

        if (remaining.signum() > 0) {
            String[] parts = RiskService.splitSymbol(order.getSymbol());
            if (order.getSide() == com.trading.blockchain.domain.OrderSide.BUY) {
                BigDecimal notional = order.getPrice().multiply(remaining);
                walletService.unfreeze(order.getAccountId(), parts[1], notional);
            } else {
                walletService.unfreeze(order.getAccountId(), parts[0], remaining);
            }
        }
        blockchainLedgerService.appendBlock("CANCEL orderId=" + order.getId());
        orderBookCache.evict(order.getSymbol());
        auditService.record(order.getAccountId(), "ORDER_CANCEL", "orderId=" + order.getId());
        return toResponse(order);
    }

    /**
     * 訂單簿聚合快照（可走快取）。
     */
    @Transactional(readOnly = true)
    public OrderBookResponse orderBook(String symbol) {
        String sym = symbol.toUpperCase();
        return orderBookCache.get(sym).orElseGet(() -> {
            OrderBookResponse book = loadOrderBook(sym);
            orderBookCache.put(sym, book);
            return book;
        });
    }

    private OrderBookResponse loadOrderBook(String sym) {
        List<TradeOrder> open = tradeOrderRepository.findBySymbolAndStatusInOrderByCreatedAtAsc(
                sym, EnumSet.of(OrderStatus.OPEN, OrderStatus.PARTIALLY_FILLED));

        Map<BigDecimal, BigDecimal> bids = new LinkedHashMap<>();
        Map<BigDecimal, BigDecimal> asks = new LinkedHashMap<>();
        open.stream()
                .filter(o -> o.getSide() == com.trading.blockchain.domain.OrderSide.BUY)
                .sorted(Comparator.comparing(TradeOrder::getPrice).reversed())
                .forEach(o -> bids.merge(o.getPrice(), o.remaining(), BigDecimal::add));
        open.stream()
                .filter(o -> o.getSide() == com.trading.blockchain.domain.OrderSide.SELL)
                .sorted(Comparator.comparing(TradeOrder::getPrice))
                .forEach(o -> asks.merge(o.getPrice(), o.remaining(), BigDecimal::add));

        List<OrderBookLevel> bidLevels = bids.entrySet().stream()
                .map(e -> new OrderBookLevel(e.getKey(), e.getValue()))
                .toList();
        List<OrderBookLevel> askLevels = asks.entrySet().stream()
                .map(e -> new OrderBookLevel(e.getKey(), e.getValue()))
                .toList();
        return new OrderBookResponse(sym, bidLevels, askLevels);
    }

    static OrderResponse toResponse(TradeOrder o) {
        return new OrderResponse(
                o.getId(), o.getAccountId(), o.getSymbol(), o.getSide(),
                o.getPrice(), o.getQuantity(), o.getFilledQuantity(), o.remaining(),
                o.getStatus(), o.getCreatedAt());
    }
}
