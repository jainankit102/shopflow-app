package com.shopflow.payment;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;

public interface PaymentRepository extends MongoRepository<Payment, String> {

    Optional<Payment> findByOrderId(String orderId);

    List<Payment> findTop100ByEventPublishedFalseAndCreatedAtBefore(Instant createdAt);
    
}
