package com.shopflow.order.api;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.shopflow.common.web.ApiException;
import com.shopflow.order.client.CatalogClient;
import com.shopflow.order.domain.Order;
import com.shopflow.order.domain.OrderRepository;
import com.shopflow.order.idempotency.IdempotencyService;

@Service
public class OrderTransaction {

    private final OrderRepository orders;
    private final IdempotencyService idempotency;

    public OrderTransaction(OrderRepository orders, IdempotencyService idempotency) {
        this.orders = orders;
        this.idempotency = idempotency;
    }

    @Transactional
    public String createOrder(String idempotencyKey, PlaceOrderRequest request,
            Map<String, CatalogClient.ProductInfo> prices) {
        Order order = Order.place(request.customerId());

        request.items().forEach(item -> order.addLine(item.sku(), item.quantity(), prices.get(item.sku()).price()));
        orders.save(order);

        // List<OrderLine> lines = order.getLineItems().stream().map(l -> new
        // OrderLineItem(order, idempotencyKey, 0, null))
        String body = OrderResponse.from(order).toString();
        idempotency.complete(idempotencyKey, 201, body);

        return body;
    }

    @Transactional(readOnly = true)
    public OrderResponse find(String orderId) {
        return orders.findById(orderId).map(OrderResponse::from)
                .orElseThrow(() -> ApiException.notFound("Order", orderId));
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> recentForCustomer(String customerId) {
        return orders.findTop20ByCustomerIdOrderByCreatedAtDesc(customerId).stream().map(OrderResponse::from).toList();
    }
}
