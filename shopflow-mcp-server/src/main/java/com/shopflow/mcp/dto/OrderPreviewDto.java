package com.shopflow.mcp.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record OrderPreviewDto(
        String confirmationToken,
        String sku,
        String productName,
        int quantity,
        BigDecimal unitPrice,
        BigDecimal totalAmount,
        String currency,
        String shippingAddress,
        Instant expiresAt,
        String message) {

}
