package com.shopflow.order.api;

import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.shopflow.common.web.ApiException;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderApplicationService orderApplicationService;
    private final OrderTransaction orderTransaction;

    public OrderController(OrderApplicationService orderApplicationService, OrderTransaction orderTransaction) {
        this.orderApplicationService = orderApplicationService;
        this.orderTransaction = orderTransaction;
    }

    @PostMapping
    public ResponseEntity<String> placeOrder(@RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody PlaceOrderRequest request) {
        if (idempotencyKey.length() < 8 || idempotencyKey.length() > 100) {
            throw ApiException.badRequest("INVALID_IDEMPOTENCY_KEY",
                    "Idempotency-Key must be 8-100 characters (a UUID is ideal)");
        }

        OrderApplicationService.Result result = orderApplicationService.placeOrder(idempotencyKey, request);
        return ResponseEntity.status(result.status()).contentType(MediaType.APPLICATION_JSON)
                .header("Idempotent-Replayed", String.valueOf(result.replayed())).body(result.body());
    }

     @GetMapping("/{orderId}")
    public OrderResponse get(@PathVariable String orderId) {
        return orderTransaction.find(orderId);
    }

    @GetMapping
    public List<OrderResponse> forCustomer(@RequestParam String customerId) {
        return orderTransaction.recentForCustomer(customerId);
    }
}
