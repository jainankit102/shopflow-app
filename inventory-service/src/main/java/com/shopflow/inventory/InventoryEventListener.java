package com.shopflow.inventory;

import org.springframework.stereotype.Component;
import org.springframework.kafka.annotation.KafkaListener;

import com.shopflow.common.events.OrderCancelledEvent;
import com.shopflow.common.events.OrderConfirmedEvent;
import com.shopflow.common.events.OrderCreatedEvent;
import com.shopflow.common.events.Topics;
import com.shopflow.common.helper.JsonCodec;

@Component
public class InventoryEventListener {
    
    private final InventoryService inventoryService;
    private final JsonCodec jsonCodec;

    public InventoryEventListener(InventoryService inventoryService, JsonCodec jsonCodec) {
        this.inventoryService = inventoryService;
        this.jsonCodec = jsonCodec;
    }

    @KafkaListener(topics = Topics.ORDER_CREATED, groupId = "inventory-service")
    public void handleOrderCreated(String message) {
        OrderCreatedEvent event = jsonCodec.fromJson(message, OrderCreatedEvent.class);
        inventoryService.reserve(event);
    }

    @KafkaListener(topics = Topics.ORDER_CONFIRMED, groupId = "inventory-service")
    public void handleOrderConfirmed(String message) {
        OrderConfirmedEvent event = jsonCodec.fromJson(message, OrderConfirmedEvent.class);
        inventoryService.commit(event);
    }

    @KafkaListener(topics = Topics.ORDER_CANCELLED, groupId = "inventory-service")
    public void handleOrderCancelled(String message) {
        OrderCancelledEvent event = jsonCodec.fromJson(message, OrderCancelledEvent.class);
        inventoryService.release(event);
    }
}
