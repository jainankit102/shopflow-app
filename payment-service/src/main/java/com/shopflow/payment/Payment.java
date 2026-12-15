package com.shopflow.payment;

import java.math.BigDecimal;
import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "payments")
public class Payment {

    public enum Status {
        COMPLETED, FAILED
    }

    @Id
    private String id;
    private String orderId;
    private Status status;
    private String customerId;
    private BigDecimal amount;
    private String failureReason;
    private int gatewayAttempts;

    private boolean eventPublished;
    private Instant createdAt;

    protected Payment() {
    }

    public static Payment completed(String id, String orderId, String customerId, BigDecimal amount, int attempts) {
        Payment payment = base(id, orderId, customerId, amount, attempts);
        payment.status = Status.COMPLETED;
        return payment;
    }

    public static Payment failed(String id, String orderId, String customerId, BigDecimal amount, int attempts, String failureReason) {
        Payment payment = base(id, orderId, customerId, amount, attempts);
        payment.status = Status.FAILED;
        payment.failureReason = failureReason;
        return payment;
    }

    public void markEventPublished() {
        this.eventPublished = true;
    }

    private static Payment base(String id, String orderId, String customerId, BigDecimal amount, int attempts) {
        Payment p = new Payment();
        p.id = id;
        p.orderId = orderId;
        p.customerId = customerId;
        p.amount = amount;
        p.gatewayAttempts = attempts;
        p.createdAt = Instant.now();
        return p;
    }

    public String getId() {
        return id;
    }

    public String getOrderId() {
        return orderId;
    }

    public Status getStatus() {
        return status;
    }

    public String getCustomerId() {
        return customerId;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public int getGatewayAttempts() {
        return gatewayAttempts;
    }

    public boolean isEventPublished() {
        return eventPublished;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }



}
