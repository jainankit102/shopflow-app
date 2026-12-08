package com.shopflow.common.events;

import java.math.BigDecimal;
import java.time.Instant;

/** Published by inventory-service when stock for the whole order was reserved (saga step 2). */
public record InventoryReservedEvent(
        String eventId,
        String orderId,
        String customerId,
        BigDecimal totalAmount,
        Instant occurredAt) {
}
