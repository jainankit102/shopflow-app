package com.shopflow.common.events;

import java.math.BigDecimal;
import java.time.Instant;

/** Published by payment-service after a successful charge (saga step 3). */
public record PaymentCompletedEvent(
        String eventId,
        String orderId,
        String paymentId,
        BigDecimal amount,
        Instant occurredAt) {
}
