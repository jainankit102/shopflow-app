package com.shopflow.order.domain;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<Order, String> {
    // Additional custom query methods can be defined here if needed
    @EntityGraph(attributePaths = "line")
    List<Order> findTop20ByCustomerIdOrderByCreatedAtDesc(String customerId);

}
