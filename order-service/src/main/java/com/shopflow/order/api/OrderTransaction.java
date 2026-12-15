package com.shopflow.order.api;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.shopflow.common.events.OrderCreatedEvent;
import com.shopflow.common.events.OrderLine;
import com.shopflow.common.events.Topics;
import com.shopflow.common.helper.JsonCodec;
import com.shopflow.common.outbox.OutboxWriter;
import com.shopflow.common.web.ApiException;
import com.shopflow.order.client.CatalogClient;
import com.shopflow.order.domain.Order;
import com.shopflow.order.domain.OrderRepository;
import com.shopflow.order.idempotency.IdempotencyService;

import io.micrometer.core.instrument.MeterRegistry;

@Service
public class OrderTransaction {

    private final OrderRepository orders;
    private final IdempotencyService idempotency;
    private final OutboxWriter outbox;
    private final JsonCodec json;
    private final MeterRegistry meters;


    public OrderTransaction(OrderRepository orders, IdempotencyService idempotency, OutboxWriter outbox, JsonCodec json, MeterRegistry meters ) {
        this.orders = orders;
        this.idempotency = idempotency;
        this.outbox = outbox;
        this.json = json;
        this.meters = meters;
    }

    @Transactional
    public String createOrder(String idempotencyKey, PlaceOrderRequest request,
            Map<String, CatalogClient.ProductInfo> prices) {
        Order order = Order.place(request.customerId());

        request.items().forEach(item -> order.addLine(item.sku(), item.quantity(), prices.get(item.sku()).price()));
        orders.save(order);

        List<OrderLine> lines = order.getLineItems().stream()
                .map(l -> new OrderLine(l.getSku(), l.getQuantity(), l.getUnitPrice()))
                .toList();
        outbox.enqueue(Topics.ORDER_CREATED, order.getId(), new OrderCreatedEvent(
                UUID.randomUUID().toString(), order.getId(), order.getCustomerId(), lines,
                order.getTotalAmount(), Instant.now()));


        // List<OrderLine> lines = order.getLineItems().stream().map(l -> new
        // OrderLineItem(order, idempotencyKey, 0, null))
        String body = json.toJson(OrderResponse.from(order));
        idempotency.complete(idempotencyKey, 201, body);
        meters.counter("shopflow.orders", "status", "created").increment();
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
