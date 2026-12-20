package com.trading.blockchain.controller;

import com.trading.blockchain.dto.OrderResponse;
import com.trading.blockchain.dto.PlaceOrderRequest;
import com.trading.blockchain.service.IdempotencyService;
import com.trading.blockchain.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Optional;

/**
 * 【職責】委託 API：下單／取消。
 */
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;
    private final IdempotencyService idempotencyService;

    public OrderController(OrderService orderService, IdempotencyService idempotencyService) {
        this.orderService = orderService;
        this.idempotencyService = idempotencyService;
    }

    /**
     * POST /api/orders — 建立委託。
     * <p>【技巧】已存在的 key 直接回放；否則交給 {@link IdempotencyService#execute} 在同一交易內先佔 key 再下單。
     * 同 key 併發時後到者撞唯一索引（{@link DataIntegrityViolationException}），改回放先到者已 commit 的回應。
     */
    @PostMapping
    public ResponseEntity<OrderResponse> place(
            @Valid @RequestBody PlaceOrderRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        var existing = replay(idempotencyKey);
        if (existing.isPresent()) {
            return existing.get();
        }
        try {
            OrderResponse body = idempotencyService.execute(
                    idempotencyKey, HttpStatus.CREATED.value(), () -> orderService.place(request));
            return ResponseEntity.status(HttpStatus.CREATED).body(body);
        } catch (DataIntegrityViolationException duplicateKey) {
            return replay(idempotencyKey).orElseThrow(() -> duplicateKey);
        }
    }

    private Optional<ResponseEntity<OrderResponse>> replay(String idempotencyKey) {
        return idempotencyService.find(idempotencyKey)
                .map(k -> ResponseEntity.status(k.getResponseStatus())
                        .body(idempotencyService.readBody(k, OrderResponse.class)));
    }

    /**
     * DELETE /api/orders/{id} — 取消委託。
     */
    @DeleteMapping("/{id}")
    public OrderResponse cancel(@PathVariable Long id) {
        return orderService.cancel(id);
    }
}
