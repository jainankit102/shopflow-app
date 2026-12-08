package com.shopflow.common.events;

import java.time.Instant;

/** Published by inventory-service when the order cannot be fulfilled. Ends the saga with a cancel. */
public record InventoryRejectedEvent(String eventId, String orderId, String reason, Instant occurredAt) {
}
