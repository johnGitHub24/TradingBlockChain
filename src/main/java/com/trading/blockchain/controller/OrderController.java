package com.trading.blockchain.controller;

import com.trading.blockchain.dto.OrderResponse;
import com.trading.blockchain.dto.PlaceOrderRequest;
import com.trading.blockchain.service.IdempotencyService;
import com.trading.blockchain.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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
     */
    @PostMapping
    public ResponseEntity<OrderResponse> place(
            @Valid @RequestBody PlaceOrderRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        var existing = idempotencyService.find(idempotencyKey);
        if (existing.isPresent()) {
            OrderResponse body = idempotencyService.readBody(existing.get(), OrderResponse.class);
            return ResponseEntity.status(existing.get().getResponseStatus()).body(body);
        }
        OrderResponse body = orderService.place(request);
        idempotencyService.save(idempotencyKey, HttpStatus.CREATED.value(), body);
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }

    /**
     * DELETE /api/orders/{id} — 取消委託。
     */
    @DeleteMapping("/{id}")
    public OrderResponse cancel(@PathVariable Long id) {
        return orderService.cancel(id);
    }
}
