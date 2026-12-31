package com.shopflow.mcp.dto;

public record InventoryStatusDto(
        String sku,
        int availableQuantity,
        boolean inStock,
        boolean sufficientForRequested) {

}
