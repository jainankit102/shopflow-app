package com.shopflow.payment;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.mongodb.DuplicateKeyException;
import com.shopflow.common.events.InventoryReservedEvent;
import com.shopflow.common.events.PaymentCompletedEvent;
import com.shopflow.common.events.PaymentFailedEvent;
import com.shopflow.common.events.Topics;
import com.shopflow.common.helper.JsonCodec;

import io.micrometer.core.instrument.MeterRegistry;

@Service
public class PaymentService {
    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final PaymentRepository payments;
    private final PaymentGateway gateway;
    private final KafkaTemplate<String, String> kafka;
    private final JsonCodec json;
    private final MeterRegistry meters;

    public PaymentService(PaymentRepository payments, PaymentGateway gateway, KafkaTemplate<String, String> kafka,
            JsonCodec json, MeterRegistry meters) {
        this.payments = payments;
        this.gateway = gateway;
        this.kafka = kafka;
        this.json = json;
        this.meters = meters;
    }

    /** Saga step 3: stock is reserved, now charge the customer. */
    public void handle(InventoryReservedEvent event) {
        // Idempotency, fast path: already handled this order? Just make sure the event
        // went out.
        var existing = payments.findByOrderId(event.orderId());
        if (existing.isPresent()) {
            log.info("Duplicate InventoryReserved for order {} - payment already {}", event.orderId(),
                    existing.get().getStatus());
            publishIfNeeded(existing.get());
            return;
        }

        AtomicInteger attempts = new AtomicInteger();
        String paymentId = UUID.randomUUID().toString();
        Payment payment;
        try {
            String chargeId = gateway.charge(event.orderId(), event.totalAmount(), attempts);
            log.info("Charged order {} amount {} (charge {}, {} attempt(s))", event.orderId(), event.totalAmount(),
                    chargeId, attempts.get());
            payment = Payment.completed(paymentId, event.orderId(), event.customerId(), event.totalAmount(),
                    attempts.get());
        } catch (PaymentGateway.PaymentDeclinedException e) {
            payment = Payment.failed(paymentId, event.orderId(), event.customerId(), event.totalAmount(),
                    attempts.get(),
                    e.getMessage());
        } catch (PaymentGateway.TransientGatewayException e) {
            // Retries exhausted. We decide to fail the payment (the saga will compensate)
            // rather than
            // block the partition. Another valid choice: throw and let the record go to the
            // DLT.
            payment = Payment.failed(paymentId, event.orderId(), event.customerId(), event.totalAmount(),
                    attempts.get(),
                    "Card processor unavailable after " + attempts.get() + " attempts");
        }

        try {
            // Idempotency, safe path: the unique index on orderId rejects a concurrent
            // duplicate.
            payments.insert(payment);
        } catch (DuplicateKeyException e) {
            log.info("Concurrent duplicate for order {} detected by unique index", event.orderId());
            return;
        }
        meters.counter("shopflow.payments", "status", payment.getStatus().name().toLowerCase()).increment();
        publishIfNeeded(payment);
    }

    /**
     * Publishes the result, then flags the document. If we crash in between, {@link #republishStuck()}
     * sends it again later (at-least-once; the order-service consumer is idempotent).
     */
    private void publishIfNeeded(Payment p) {
        if (p.isEventPublished()) {
            return;
        }
        String topic;
        String payload;
        if (p.getStatus() == Payment.Status.COMPLETED) {
            topic = Topics.PAYMENT_COMPLETED;
            // Deterministic event id (derived from payment id): republishing yields the SAME id,
            // so downstream dedupe recognises it.
            payload = json.toJson(new PaymentCompletedEvent("pay-ok-" + p.getId(), p.getOrderId(), p.getId(),
                    p.getAmount(), Instant.now()));
        } else {
            topic = Topics.PAYMENT_FAILED;
            payload = json.toJson(new PaymentFailedEvent("pay-fail-" + p.getId(), p.getOrderId(), p.getFailureReason(),
                    Instant.now()));
        }
        try {
            kafka.send(topic, p.getOrderId(), payload).get(5, TimeUnit.SECONDS);
            p.markEventPublished();
            payments.save(p);
        } catch (Exception e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            log.warn("Publishing payment result for order {} failed, will retry: {}", p.getOrderId(), e.getMessage());
        }
    }

    @Scheduled(fixedDelay = 10_000)
    public void republishStuck() {
        payments.findTop100ByEventPublishedFalseAndCreatedAtBefore(Instant.now().minusSeconds(10))
                .forEach(this::publishIfNeeded);
    }
}
