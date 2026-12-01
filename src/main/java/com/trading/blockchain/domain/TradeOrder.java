package com.trading.blockchain.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * 【職責】限價委託單：價格／數量／剩餘量／狀態。
 * <p>【概念】撮合採價格優先、時間優先；部分成交更新 filled／remaining。
 */
@Entity
@Table(name = "orders")
@Getter
@Setter
@NoArgsConstructor(access = lombok.AccessLevel.PROTECTED)
public class TradeOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "account_id", nullable = false)
    private Long accountId;

    @Column(nullable = false, length = 32)
    private String symbol;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 8)
    private OrderSide side;

    @Column(nullable = false, precision = 24, scale = 8)
    private BigDecimal price;

    @Column(nullable = false, precision = 24, scale = 8)
    private BigDecimal quantity;

    @Column(name = "filled_quantity", nullable = false, precision = 24, scale = 8)
    private BigDecimal filledQuantity = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status = OrderStatus.OPEN;

    @Version
    private Long version;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    /**
     * 建立新委託。
     */
    public TradeOrder(Long accountId, String symbol, OrderSide side, BigDecimal price, BigDecimal quantity) {
        this.accountId = accountId;
        this.symbol = symbol;
        this.side = side;
        this.price = price;
        this.quantity = quantity;
    }

    /**
     * 剩餘未成交量。
     */
    public BigDecimal remaining() {
        return quantity.subtract(filledQuantity);
    }

    /**
     * 套用成交量並更新狀態。
     */
    public void applyFill(BigDecimal fillQty) {
        if (fillQty == null || fillQty.signum() <= 0) {
            throw new IllegalArgumentException("fillQty must be positive");
        }
        if (fillQty.compareTo(remaining()) > 0) {
            throw new IllegalStateException("fill exceeds remaining");
        }
        this.filledQuantity = this.filledQuantity.add(fillQty);
        if (remaining().signum() == 0) {
            this.status = OrderStatus.FILLED;
        } else {
            this.status = OrderStatus.PARTIALLY_FILLED;
        }
    }

    /**
     * 取消（僅 OPEN／PARTIALLY_FILLED）。
     */
    public void cancel() {
        if (status == OrderStatus.FILLED || status == OrderStatus.CANCELLED) {
            throw new IllegalStateException("cannot cancel order in status " + status);
        }
        this.status = OrderStatus.CANCELLED;
    }

    /**
     * 是否仍在簿上可撮合。
     */
    public boolean isBookable() {
        return status == OrderStatus.OPEN || status == OrderStatus.PARTIALLY_FILLED;
    }
}
