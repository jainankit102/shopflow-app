package com.shopflow.inventory;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.shopflow.common.events.InventoryRejectedEvent;
import com.shopflow.common.events.InventoryReservedEvent;
import com.shopflow.common.events.OrderCancelledEvent;
import com.shopflow.common.events.OrderConfirmedEvent;
import com.shopflow.common.events.OrderCreatedEvent;
import com.shopflow.common.events.OrderLine;
import com.shopflow.common.events.Topics;
import com.shopflow.common.outbox.IdempotentConsumerGuard;
import com.shopflow.common.outbox.OutboxWriter;
import com.shopflow.common.web.ApiException;

import io.micrometer.core.instrument.MeterRegistry;

@Service
public class InventoryService {

    private static final Logger log = LoggerFactory.getLogger(InventoryService.class);
    private static final String CONSUMER = "inventory-service";

    private final InventoryItemRepository inventoryItemRepository;
    private final ReservationRepository reservationRepository;
    private final IdempotentConsumerGuard guard;
    private final OutboxWriter outbox;
    private final MeterRegistry meters;

    public InventoryService(InventoryItemRepository inventoryItemRepository,
            ReservationRepository reservationRepository, IdempotentConsumerGuard guard, OutboxWriter outbox,
            MeterRegistry meters) {
        this.inventoryItemRepository = inventoryItemRepository;
        this.reservationRepository = reservationRepository;
        this.guard = guard;
        this.outbox = outbox;
        this.meters = meters;
    }

    /**
     * Saga step 2. Everything below happens in ONE database transaction:
     * dedupe marker + stock changes + reservation rows + outbox event.
     */
    @Transactional
    public void reserve(OrderCreatedEvent event) {
        if (!guard.firstTime(event.eventId(), CONSUMER)) {
            log.info("Duplicate OrderCreated {} for order {} ignored", event.eventId(), event.orderId());
            return;
        }
        // Several lines may use the same SKU: add them up. TreeMap keeps a stable lock
        // order.
        Map<String, Integer> requested = event.lines().stream()
                .collect(Collectors.toMap(OrderLine::sku, OrderLine::quantity, Integer::sum, TreeMap::new));

        Map<String, InventoryItem> locked = inventoryItemRepository.lockAllBySku(requested.keySet()).stream()
                .collect(Collectors.toMap(InventoryItem::getSku, Function.identity()));

        List<String> problems = new ArrayList<>();
        requested.forEach((sku, qty) -> {
            InventoryItem item = locked.get(sku);
            if (item == null) {
                problems.add(sku + ": unknown SKU");
            } else if (!item.canReserve(qty)) {
                problems.add(sku + ": requested " + qty + ", available " + item.getAvailable());
            }
        });

        if (!problems.isEmpty()) {
            String reason = "Insufficient stock (" + String.join("; ", problems) + ")";
            outbox.enqueue(Topics.INVENTORY_REJECTED, event.orderId(),
                    new InventoryRejectedEvent(UUID.randomUUID().toString(), event.orderId(), reason, Instant.now()));
            meters.counter("shopflow.inventory.reservations", "result", "rejected").increment();
            log.info("Order {} rejected: {}", event.orderId(), reason);
            return;
        }

        requested.forEach((sku, qty) -> {
            locked.get(sku).reserve(qty);
            reservationRepository.save(new Reservation(event.orderId(), sku, qty));
        });
        outbox.enqueue(Topics.INVENTORY_RESERVED, event.orderId(),
                new InventoryReservedEvent(UUID.randomUUID().toString(), event.orderId(), event.customerId(),
                        event.totalAmount(), Instant.now()));
        meters.counter("shopflow.inventory.reservations", "result", "reserved").increment();
        log.info("Stock reserved for order {}: {}", event.orderId(), requested);
    }

    /** Compensating action: the order was cancelled after we reserved stock. */
    @Transactional
    public void release(OrderCancelledEvent event) {
        if (!guard.firstTime(event.eventId(), CONSUMER)) {
            return;
        }
        List<Reservation> held = reservationRepository.findByOrderIdAndStatus(event.orderId(),
                Reservation.Status.RESERVED);
        if (held.isEmpty()) {
            return; // e.g. the order was rejected by us in the first place - nothing to undo
        }
        Map<String, InventoryItem> locked = lockFor(held);
        for (Reservation r : held) {
            locked.get(r.getSku()).release(r.getQuantity());
            r.markReleased();
        }
        log.info("Released {} reservation(s) for cancelled order {}", held.size(), event.orderId());
    }

    @Transactional
    public void commit(OrderConfirmedEvent event) {
        if (!guard.firstTime(event.eventId(), CONSUMER)) {
            return;
        }
        List<Reservation> held = reservationRepository.findByOrderIdAndStatus(event.orderId(), Reservation.Status.RESERVED);
        Map<String, InventoryItem> locked = lockFor(held);
        for (Reservation r : held) {
            locked.get(r.getSku()).commit(r.getQuantity());
            r.markCommitted();
        }
        log.info("Committed {} reservation(s) for confirmed order {}", held.size(), event.orderId());
    }

    @Transactional(readOnly = true)
    public List<StockView> availability(List<String> skus) {
        Map<String, InventoryItem> itemFound = inventoryItemRepository.findAllById(skus).stream()
                .collect(Collectors.toMap(InventoryItem::getSku, Function.identity()));

        return skus.stream().distinct().map(sku -> {
            InventoryItem item = itemFound.get(sku);
            if (item == null) {
                return new StockView(sku, 0, 0);
            }
            return new StockView(sku, item.getAvailable(), item.getReserved());
        }).toList();
    }

    @Transactional(readOnly = true)
    public StockView getInventory(String sku) {
        InventoryItem item = inventoryItemRepository.findById(sku).orElse(null);
        if (item == null) {
            return new StockView(sku, 0, 0);
        }
        return new StockView(sku, item.getAvailable(), item.getReserved());
    }

    public record StockView(String sku, int available, int reserved) {
    }

    @Transactional
    public StockView restock(String sku, int quantity) {
        InventoryItem item = inventoryItemRepository.lockAllBySku(List.of(sku)).stream().findFirst()
                .orElseThrow(() -> ApiException.notFound("SKU", sku));
        item.restock(quantity);
        return new StockView(sku, item.getAvailable(), item.getReserved());
    }

    private Map<String, InventoryItem> lockFor(List<Reservation> held) {
        List<String> skus = held.stream().map(Reservation::getSku).distinct().sorted().toList();
        return inventoryItemRepository.lockAllBySku(skus).stream()
                .collect(Collectors.toMap(InventoryItem::getSku, Function.identity()));
    }
}
