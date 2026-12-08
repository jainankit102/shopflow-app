package com.shopflow.common.events;

public final class Topics {

    public static final String ORDER_CREATED = "order.created";
    public static final String ORDER_CONFIRMED = "order.confirmed";
    public static final String ORDER_CANCELLED = "order.cancelled";
    public static final String INVENTORY_RESERVED = "inventory.reserved";
    public static final String INVENTORY_REJECTED = "inventory.rejected";
    public static final String PAYMENT_COMPLETED = "payment.completed";
    public static final String PAYMENT_FAILED = "payment.failed";

    /** Suffix for dead-letter topics, e.g. {@code order.created.DLT}. */
    // a dedicated separate topic where failed messages are sent when a consumer
    // cannot process them after a set number of retries. This allows for later inspection and manual intervention.
    public static final String DLT_SUFFIX = ".DLT";

    private Topics() {
    }
}
