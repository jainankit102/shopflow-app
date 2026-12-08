package com.shopflow.common.events;

import java.time.Instant;

/** Published by order-service when the saga fails. Inventory listens to release reserved stock. */
public record OrderCancelledEvent(
        String eventId,
        String orderId,
        String customerId,
        String reason,
        Instant occurredAt) {
}
