package com.shopflow.common.events;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Published by order-service when a new order is accepted (saga step 1). */
public record OrderCreatedEvent(
        String eventId,
        String orderId,
        String customerId,
        List<OrderLine> lines,
        BigDecimal totalAmount,
        Instant occurredAt) {
}
