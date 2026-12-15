package com.shopflow.payment;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.shopflow.common.events.InventoryReservedEvent;
import com.shopflow.common.events.Topics;
import com.shopflow.common.helper.JsonCodec;

@Component
public class PaymentEventListener {
    
      private final PaymentService payments;
    private final JsonCodec json;

    public PaymentEventListener(PaymentService payments, JsonCodec json) {
        this.payments = payments;
        this.json = json;
    }

    @KafkaListener(topics = Topics.INVENTORY_RESERVED)
    public void onInventoryReserved(String payload) {
        payments.handle(json.fromJson(payload, InventoryReservedEvent.class));
    }
}
