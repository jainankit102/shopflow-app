package com.shopflow.mcp.services;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

@Component
public class PendingOrderStore {

    public record PendingOrder(
            String confirmationToken,
            String idempotencyKey,
            String userId,
            String sku,
            String productName,
            int quantity,
            BigDecimal unitPrice,
            BigDecimal totalAmount,
            String shippingAddress,
            Instant expiresAt) {
    }

    private final Map<String, PendingOrder> store = new ConcurrentHashMap<>();

    public PendingOrder create(
            String userId,
            String sku,
            String productName,
            int quantity,
            BigDecimal unitPrice,
            String shippingAddress) {
        String token = "CONF-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String idempotencyKey = UUID.randomUUID().toString();
        BigDecimal total = unitPrice.multiply(BigDecimal.valueOf(quantity));

        PendingOrder pending = new PendingOrder(
                token,
                idempotencyKey,
                userId,
                sku,
                productName,
                quantity,
                unitPrice,
                total,
                shippingAddress,
                Instant.now().plusSeconds(300));
        store.put(token, pending);
        return pending;
    }

    public Optional<PendingOrder> consume(String token, String userId) {
        PendingOrder pending = store.get(token);
        if (pending == null) {
            return Optional.empty();
        }
        if (Instant.now().isAfter(pending.expiresAt())) {
            store.remove(token);
            return Optional.empty();
        }
        if (!pending.userId().equals(userId)) {
            return Optional.empty();
        }
        store.remove(token);
        return Optional.of(pending);
    }

}
