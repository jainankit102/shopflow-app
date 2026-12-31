package com.shopflow.mcp.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderSummaryDto(String orderId,
        String userId,
        String status,
        BigDecimal totalAmount,
        String currency,
        Instant createdAt,
        List<OrderItemDto> items) {

    public record OrderItemDto(String sku, String name, int quantity, BigDecimal unitPrice) {
    }

}
