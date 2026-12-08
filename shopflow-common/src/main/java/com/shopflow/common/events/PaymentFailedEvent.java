package com.shopflow.common.events;

import java.time.Instant;

/** Published by payment-service when the charge fails. Triggers compensation (stock release). */
public record PaymentFailedEvent(String eventId, String orderId, String reason, Instant occurredAt) {
}
