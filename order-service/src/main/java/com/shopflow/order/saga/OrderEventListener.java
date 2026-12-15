package com.shopflow.order.saga;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.shopflow.common.events.InventoryRejectedEvent;
import com.shopflow.common.events.PaymentCompletedEvent;
import com.shopflow.common.events.PaymentFailedEvent;
import com.shopflow.common.events.Topics;
import com.shopflow.common.helper.JsonCodec;

@Component
public class OrderEventListener {
    
    private final OrderSagaHandler sagaHandler;
    private final JsonCodec jsonCodec;

    public OrderEventListener(OrderSagaHandler sagaHandler, JsonCodec jsonCodec) {
        this.sagaHandler = sagaHandler;
        this.jsonCodec = jsonCodec;
    }

    @KafkaListener(topics = Topics.PAYMENT_COMPLETED, groupId = "order-service")
    public void handlePaymentCompleted(String message) {
        PaymentCompletedEvent event = jsonCodec.fromJson(message, PaymentCompletedEvent.class);
        sagaHandler.paymentCompleted(event.eventId(), event.orderId());
    }

    @KafkaListener(topics = Topics.PAYMENT_FAILED, groupId = "order-service")
    public void handlePaymentFailed(String message) {
        PaymentFailedEvent event = jsonCodec.fromJson(message, PaymentFailedEvent.class);
        sagaHandler.cancel(event.eventId(), event.orderId(), "Payment failed");
    }

    @KafkaListener(topics = Topics.INVENTORY_REJECTED, groupId = "order-service")
    public void handleInventoryRejected(String message) {
        InventoryRejectedEvent event = jsonCodec.fromJson(message, InventoryRejectedEvent.class);
        sagaHandler.cancel(event.eventId(), event.orderId(), "Inventory rejected");
    }
}
