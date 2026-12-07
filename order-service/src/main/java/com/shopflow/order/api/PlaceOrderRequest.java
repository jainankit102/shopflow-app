package com.shopflow.order.api;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record PlaceOrderRequest(
        @NotBlank @Size(max = 64) String customerId,
        @NotEmpty @Size(max = 20) List<@Valid Item> items) {

    public record Item(
            @NotBlank @Size(max = 32) String sku,
            @Positive @Max(100) int quantity) {
    }

}
