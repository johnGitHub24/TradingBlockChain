package com.trading.blockchain.matching;

import com.trading.blockchain.domain.OrderSide;
import com.trading.blockchain.domain.OrderStatus;
import com.trading.blockchain.domain.Trade;
import com.trading.blockchain.domain.TradeOrder;
import com.trading.blockchain.domain.Wallet;
import com.trading.blockchain.repository.TradeOrderRepository;
import com.trading.blockchain.repository.TradeRepository;
import com.trading.blockchain.repository.WalletRepository;
import com.trading.blockchain.outbox.OutboxService;
import com.trading.blockchain.service.DoubleEntryLedgerService;
import com.trading.blockchain.service.DoubleEntryLedgerService.LedgerLineDraft;
import com.trading.blockchain.service.RiskService;
import com.trading.blockchain.service.WalletService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/**
 * 【職責】限價撮合：價格－時間優先、支援部分成交、成交後結算錢包與帳本。
 * <p>【技巧】成交價採 resting（簿上單）價格；同一 {@code @Transactional} 保證一致性。
 * <p>【概念】買方付出 quote、取得 base；賣方付出 base、取得 quote；同時解凍對應凍結額。
 */
@Service
public class MatchingEngine {

    private final TradeOrderRepository tradeOrderRepository;
    private final TradeRepository tradeRepository;
    private final WalletService walletService;
    private final WalletRepository walletRepository;
    private final DoubleEntryLedgerService ledgerService;
    private final OutboxService outboxService;

    public MatchingEngine(TradeOrderRepository tradeOrderRepository,
                          TradeRepository tradeRepository,
                          WalletService walletService,
                          WalletRepository walletRepository,
                          DoubleEntryLedgerService ledgerService,
                          OutboxService outboxService) {
        this.tradeOrderRepository = tradeOrderRepository;
        this.tradeRepository = tradeRepository;
        this.walletService = walletService;
        this.walletRepository = walletRepository;
        this.ledgerService = ledgerService;
        this.outboxService = outboxService;
    }

    /**
     * 嘗試撮合新進委託，回傳產生的成交。
     */
    @Transactional
    public List<Trade> match(TradeOrder incoming) {
        OrderSide opposite = incoming.getSide() == OrderSide.BUY ? OrderSide.SELL : OrderSide.BUY;
        List<TradeOrder> resting = tradeOrderRepository
                .findBySymbolAndSideAndStatusIn(
                        incoming.getSymbol(),
                        opposite,
                        EnumSet.of(OrderStatus.OPEN, OrderStatus.PARTIALLY_FILLED))
                .stream()
                .sorted(PriceTimePriority.restingComparator(incoming.getSide()))
                .toList();

        List<Trade> trades = new ArrayList<>();
        for (TradeOrder maker : resting) {
            if (!incoming.isBookable() || incoming.remaining().signum() == 0) {
                break;
            }
            TradeOrder buy = incoming.getSide() == OrderSide.BUY ? incoming : maker;
            TradeOrder sell = incoming.getSide() == OrderSide.SELL ? incoming : maker;
            if (!PriceTimePriority.pricesCross(buy, sell)) {
                break;
            }
            BigDecimal qty = incoming.remaining().min(maker.remaining());
            BigDecimal tradePrice = maker.getPrice();
            Trade trade = settle(buy, sell, tradePrice, qty);
            trades.add(trade);
        }
        tradeOrderRepository.save(incoming);
        return trades;
    }

    private Trade settle(TradeOrder buy, TradeOrder sell, BigDecimal price, BigDecimal quantity) {
        buy.applyFill(quantity);
        sell.applyFill(quantity);
        tradeOrderRepository.save(buy);
        tradeOrderRepository.save(sell);

        BigDecimal notional = price.multiply(quantity).setScale(8, RoundingMode.HALF_UP);
        String[] parts = RiskService.splitSymbol(buy.getSymbol());
        String base = parts[0];
        String quote = parts[1];

        // 買方：以成交名目消耗凍結 USDT；限價優於成交價時解凍差額
        Wallet buyQuote = walletService.getOrCreate(buy.getAccountId(), quote);
        Wallet buyBase = walletService.getOrCreate(buy.getAccountId(), base);
        BigDecimal reserved = buy.getPrice().multiply(quantity).setScale(8, RoundingMode.HALF_UP);
        buyQuote.consumeFrozen(notional);
        if (reserved.compareTo(notional) > 0) {
            buyQuote.unfreeze(reserved.subtract(notional));
        }
        buyBase.credit(quantity);
        walletRepository.save(buyQuote);
        walletRepository.save(buyBase);

        // 賣方：消耗凍結 BTC，入帳 USDT
        Wallet sellBase = walletService.getOrCreate(sell.getAccountId(), base);
        Wallet sellQuote = walletService.getOrCreate(sell.getAccountId(), quote);
        sellBase.consumeFrozen(quantity);
        sellQuote.credit(notional);
        walletRepository.save(sellBase);
        walletRepository.save(sellQuote);

        Trade trade = tradeRepository.save(new Trade(
                buy.getSymbol(), buy.getId(), sell.getId(),
                buy.getAccountId(), sell.getAccountId(),
                price, quantity));

        String ref = "TRD-" + trade.getId();
        ledgerService.post(List.of(
                new LedgerLineDraft(buy.getAccountId(), quote, notional.negate(), "buy pay quote"),
                new LedgerLineDraft(buy.getAccountId(), base, quantity, "buy receive base"),
                new LedgerLineDraft(sell.getAccountId(), base, quantity.negate(), "sell pay base"),
                new LedgerLineDraft(sell.getAccountId(), quote, notional, "sell receive quote")
        ), ref, "TRADE " + buy.getSymbol() + " qty=" + quantity + " px=" + price
                + " buyOrder=" + buy.getId() + " sellOrder=" + sell.getId());

        outboxService.enqueue(
                "trades",
                String.valueOf(trade.getId()),
                "TRADE " + trade.getSymbol() + " qty=" + quantity + " px=" + price);

        return trade;
    }
}
