package com.shopflow.order.saga;

import java.time.Instant;
import java.util.UUID;


import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.shopflow.common.events.OrderCancelledEvent;
import com.shopflow.common.events.OrderConfirmedEvent;
import com.shopflow.common.events.Topics;
import com.shopflow.common.outbox.IdempotentConsumerGuard;
import com.shopflow.common.outbox.OutboxWriter;
import com.shopflow.order.domain.Order;
import com.shopflow.order.domain.OrderRepository;

import io.micrometer.core.instrument.MeterRegistry;
import jakarta.transaction.Transactional;

@Service
public class OrderSagaHandler {
    
    private static final Logger log = LoggerFactory.getLogger(OrderSagaHandler.class);
    private final String CONSUMER = "order-service";

    private final OrderRepository orderRepository;
    private final IdempotentConsumerGuard guard;
    private final OutboxWriter outbox;
    private final MeterRegistry meters;

    public OrderSagaHandler(OrderRepository orderRepository, IdempotentConsumerGuard guard, OutboxWriter outbox, MeterRegistry meters) {
        this.orderRepository = orderRepository;
        this.guard = guard;
        this.outbox = outbox;
        this.meters = meters;
    }

     @Transactional
    public void paymentCompleted(String eventId, String orderId) {
        if (!guard.firstTime(eventId, CONSUMER)) {
            return;
        }
        Order order = load(orderId);
        if (order == null) {
            return;
        }
        if (order.confirm()) {
            outbox.enqueue(Topics.ORDER_CONFIRMED, orderId, new OrderConfirmedEvent(
                    UUID.randomUUID().toString(), orderId, order.getCustomerId(), order.getTotalAmount(), Instant.now()));
            meters.counter("shopflow.orders", "status", "confirmed").increment();
            log.info("Order {} CONFIRMED", orderId);
        } else {
            log.warn("Ignoring payment completion for order {} in state {}", orderId, order.getStatus());
        }
    }

    @Transactional
    public void cancel(String eventId, String orderId, String reason) {
        if (!guard.firstTime(eventId, CONSUMER)) {
            return;
        }
        Order order = load(orderId);
        if (order == null) {
            return;
        }
        if (order.cancel(reason)) {
            outbox.enqueue(Topics.ORDER_CANCELLED, orderId, new OrderCancelledEvent(
                    UUID.randomUUID().toString(), orderId, order.getCustomerId(), reason, Instant.now()));
            meters.counter("shopflow.orders", "status", "cancelled").increment();
            log.info("Order {} CANCELLED: {}", orderId, reason);
        } else {
            log.warn("Ignoring cancellation for order {} in state {}", orderId, order.getStatus());
        }
    }

    private Order load(String orderId) {
        Order order = orderRepository.findById(orderId).orElse(null);
        if (order == null) {
            // Should never happen. Throwing would retry then dead-letter it, which is what we want for
            // something unexpected - but an unknown order can't heal by retrying, so log loudly instead.
            log.error("Received saga event for unknown order {}", orderId);
        }
        return order;
    }
}
