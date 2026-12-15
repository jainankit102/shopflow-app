package com.shopflow.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import com.shopflow.common.events.OrderCancelledEvent;
import com.shopflow.common.events.OrderConfirmedEvent;
import com.shopflow.common.events.Topics;
import com.shopflow.common.helper.JsonCodec;

import io.micrometer.core.instrument.MeterRegistry;

@Component
public class OrderNotificationListener {

    private static final Logger logger = LoggerFactory.getLogger(OrderNotificationListener.class);

    private final Deduplicator deduplicator;
    private final NotificationSender notificationSender;
    private final JsonCodec jsonCoder;
    private final MeterRegistry meterRegistry;

    public OrderNotificationListener(Deduplicator deduplicator, NotificationSender notificationSender, JsonCodec jsonCoder, MeterRegistry meterRegistry) {
        this.deduplicator = deduplicator;
        this.notificationSender = notificationSender;
        this.jsonCoder = jsonCoder;
        this.meterRegistry = meterRegistry;
    }

    @KafkaListener(topics = Topics.ORDER_CONFIRMED, groupId = "notification-service")
    public void onOrderConfirmed(String message){
        OrderConfirmedEvent e = jsonCoder.fromJson(message, OrderConfirmedEvent.class);
         deliverOnce(e.eventId(), () -> notificationSender.sendNotification("order_confirmed", e.customerId(),
                "Your order is confirmed",
                "Order " + e.orderId() + " for " + e.totalAmount() + " is on its way."));
    }

    @KafkaListener(topics = Topics.ORDER_CANCELLED, groupId = "notification-service")
    public void onOrderCancelled(String message){
        OrderCancelledEvent e = jsonCoder.fromJson(message, OrderCancelledEvent.class);
        deliverOnce(e.eventId(), () -> notificationSender.sendNotification("order_cancelled", e.customerId(),
                "Your order is cancelled",
                "Order " + e.orderId() + " has been cancelled."));
    }

    /**
     * DEAD-LETTER TOPIC MONITOR. Messages land here after all retries failed. We count them (an alert
     * fires on any increase) and log the original error from the headers. An operator can then fix
     * the cause and replay the message from the DLT.
     */
    @KafkaListener(topics = {Topics.ORDER_CONFIRMED + Topics.DLT_SUFFIX, Topics.ORDER_CANCELLED + Topics.DLT_SUFFIX},
            groupId = "notification-dlt-monitor")
    public void onDeadLetter(String payload,
                             @Header(KafkaHeaders.RECEIVED_TOPIC) String topic,
                             @Header(name = KafkaHeaders.DLT_EXCEPTION_MESSAGE, required = false) String error) {
        meterRegistry.counter("shopflow.dlt.messages", "topic", topic).increment();
        logger.error("DEAD LETTER on {}: error=\"{}\" payload={}", topic, error, payload);
    }




    private void deliverOnce(String eventId, Runnable action) {
        if (!deduplicator.firstTime(eventId)) {
            logger.info("Duplicate event {} skipped", eventId);
            return;
        }
        try {
            action.run();
        } catch (RuntimeException ex) {
            deduplicator.forget(eventId);   // allow the error handler's retry to try again
            throw ex;
        }
    }

}