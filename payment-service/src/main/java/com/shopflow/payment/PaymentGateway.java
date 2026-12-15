package com.shopflow.payment;

import java.math.BigDecimal;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.resilience.annotation.ConcurrencyLimit;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Component;

@Component
public class PaymentGateway {

    private static final Logger log = LoggerFactory.getLogger(PaymentGateway.class);

    private final double transientFailureRate;
    private final BigDecimal limit;

    public PaymentGateway(@Value("${shopflow.payment.transient-failure-rate:0.2}") double transientFailureRate,
            @Value("${shopflow.payment.customer-limit:2000}") BigDecimal limit) {
        this.transientFailureRate = transientFailureRate;
        this.limit = limit;
    }

    public static class TransientGatewayException extends RuntimeException {
        public TransientGatewayException(String message) {
            super(message);
        }
    }

    public static class PaymentDeclinedException extends RuntimeException {
        public PaymentDeclinedException(String message) {
            super(message);
        }
    }

    @Retryable(includes = TransientGatewayException.class, maxRetries = 3, delay = 200, multiplier = 2,
            jitter = 50, maxDelay = 2000)
    @ConcurrencyLimit(10)
    public String charge(String orderId, BigDecimal amount, AtomicInteger attempts) {
        attempts.incrementAndGet();
        if (ThreadLocalRandom.current().nextDouble() < transientFailureRate) {
            log.warn("Gateway timeout for order {} (attempt {})", orderId, attempts.get());
            throw new TransientGatewayException("Card processor timed out");
        }
        if (amount.compareTo(limit) > 0) {
            throw new PaymentDeclinedException("Amount " + amount + " exceeds card limit " + limit);
        }
        return "ch_" + Long.toHexString(ThreadLocalRandom.current().nextLong());
    }

}
