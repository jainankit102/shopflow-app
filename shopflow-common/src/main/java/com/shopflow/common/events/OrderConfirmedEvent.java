package com.shopflow.common.events;

import java.math.BigDecimal;
import java.time.Instant;

/** Published by order-service when the saga succeeds. */
public record OrderConfirmedEvent(
        String eventId,
        String orderId,
        String customerId,
        BigDecimal totalAmount,
        Instant occurredAt) {
}
