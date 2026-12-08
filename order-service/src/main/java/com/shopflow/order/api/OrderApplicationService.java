package com.shopflow.order.api;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.shopflow.common.web.ApiException;
import com.shopflow.order.client.CatalogClient;
import com.shopflow.order.client.DownstreamServices;
import com.shopflow.order.client.InventoryClient;
import com.shopflow.order.idempotency.IdempotencyService;
import com.shopflow.order.idempotency.IdempotencyService.StoredResponse;
import com.shopflow.order.idempotency.RequestHasher;

import com.shopflow.common.helper.JsonCodec;

/**
 * Orchestrates "place order". Deliberately NOT @Transactional: remote HTTP
 * calls must not run inside
 * a database transaction (they would hold a DB connection and locks for the
 * duration of a network
 * call). The short transaction lives in {@link OrderTransactions}.
 */
@Service
public class OrderApplicationService {

    private final IdempotencyService idempotency;
    private final OrderTransaction transaction;
    private final DownstreamServices downstream;
    private final JsonCodec json;
    // temp
    private final CatalogClient catalogClient;

    public OrderApplicationService(IdempotencyService idempotency, OrderTransaction transaction, JsonCodec json,
            CatalogClient catalogClient, DownstreamServices downstream) {
        this.idempotency = idempotency;
        this.transaction = transaction;
        this.json = json;
        this.catalogClient = catalogClient;
        this.downstream = downstream;
    }

    public record Result(int status, String body, boolean replayed) {
    }

    public Result placeOrder(String idempotencyKey, PlaceOrderRequest request) {
        String hash = RequestHasher.hash(json.toJson(request));
        Optional<StoredResponse> previous = idempotency.begin(idempotencyKey, hash);

        if (previous.isPresent()) {
            return new Result(previous.get().status(), previous.get().body(), true);
        }

        try {
            List<String> skus = request.items().stream().map(PlaceOrderRequest.Item::sku).distinct().toList();

            Map<String, CatalogClient.ProductInfo> prices = downstream.prices(skus);
            List<String> unknown = skus.stream().filter(s -> !prices.containsKey(s)).toList();

            if (!unknown.isEmpty()) {
                throw ApiException.badRequest("UNKNOWN_SKU", "Unknown SKUs: " + unknown);
            }

            downstream.stock(skus).ifPresent(stock -> rejectIfOutOfStock(request, stock));

            // Map<String, CatalogClient.ProductInfo> prices =
            // catalogClient.batch(skus).stream()
            // .collect(Collectors.toMap(CatalogClient.ProductInfo::sku,
            // Function.identity()));

            String body = transaction.createOrder(idempotencyKey, request, prices);
            return new Result(201, body, false);
        } catch (RuntimeException e) {
            // Processing failed: free the key so the client may retry with the same key.
            idempotency.release(idempotencyKey);
            throw e;
        }

    }

    public static void rejectIfOutOfStock(PlaceOrderRequest request, List<InventoryClient.Stock> stock) {
        Map<String, Integer> available = stock.stream()
                .collect(Collectors.toMap(InventoryClient.Stock::sku, InventoryClient.Stock::available));
        Map<String, Integer> wanted = request.items().stream()
                .collect(Collectors.toMap(PlaceOrderRequest.Item::sku, PlaceOrderRequest.Item::quantity, Integer::sum));
        List<String> short_ = wanted.entrySet().stream()
                .filter(e -> available.getOrDefault(e.getKey(), 0) < e.getValue())
                .map(e -> e.getKey() + " (wanted " + e.getValue() + ", available "
                        + available.getOrDefault(e.getKey(), 0) + ")")
                .toList();
        if (!short_.isEmpty()) {
            throw ApiException.conflict("OUT_OF_STOCK", "Not enough stock: " + String.join(", ", short_));
        }
    }
}
