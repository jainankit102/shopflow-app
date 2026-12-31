package com.shopflow.mcp.dto;

import java.math.BigDecimal;

public record PlaceOrderResultDto(
        String orderId,
        String status,
        BigDecimal totalAmount,
        String message) {

}
