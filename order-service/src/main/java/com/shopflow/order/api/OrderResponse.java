package com.shopflow.order.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.shopflow.order.domain.Order;

public record OrderResponse(
        String orderId,
        String customerId,
        String status,
        BigDecimal totalAmount,
        String cancellationReason,
        List<Line> lineItems,
        Instant createdAt,
        Instant updatedAt) {

    public record Line(String sku, int quantity, BigDecimal unitPrice) {
    }

    public static OrderResponse from(Order order) {
        return new OrderResponse(
                order.getId(),
                order.getCustomerId(),
                order.getStatus().name(),
                order.getTotalAmount(),
                order.getCancellationReason(),
                order.getLineItems().stream()
                        .map(line -> new Line(line.getSku(), line.getQuantity(), line.getUnitPrice()))
                        .toList(),
                order.getCreatedAt(),
                order.getUpdatedAt());
    }
}
