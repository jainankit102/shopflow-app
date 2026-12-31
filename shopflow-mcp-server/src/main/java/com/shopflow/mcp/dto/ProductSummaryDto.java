package com.shopflow.mcp.dto;

import java.math.BigDecimal;

public record ProductSummaryDto(
        String id,
        String sku,
        String name,
        String category,
        BigDecimal price,
        String currency,
        String shortDescription
) {}