package com.shopflow.order.client;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;

import com.shopflow.common.web.ApiException;

import io.micrometer.core.instrument.MeterRegistry;

/**
 * CIRCUIT BREAKERS around synchronous dependencies, each with a deliberate
 * FALLBACK strategy:
 *
 * <ul>
 * <li><b>catalog</b> (prices) - no safe fallback: we cannot sell without a
 * trusted price, so we
 * fail fast with 503. Failing fast is itself a resilience strategy.</li>
 * <li><b>inventory</b> (pre-check) - graceful degradation: if inventory is down
 * we skip the
 * pre-check and accept the order as PENDING. The asynchronous reservation in
 * the saga is the
 * authoritative check and will reject the order if stock is really
 * missing.</li>
 * </ul>
 * A breaker "opens" after too many failures and then rejects calls instantly
 * for a while, giving
 * the sick service room to recover instead of hammering it. Settings:
 * application.yml (resilience4j.*).
 */

@Component
public class DownstreamServices {

    private static final Logger log = LoggerFactory.getLogger(DownstreamServices.class);

    private final CatalogClient catalog;
    private final InventoryClient inventory;
    private final CircuitBreakerFactory<?, ?> breakers;
    private final MeterRegistry meters;

    public DownstreamServices(CatalogClient catalog, InventoryClient inventory,
            CircuitBreakerFactory<?, ?> breakers, MeterRegistry meters) {
        this.catalog = catalog;
        this.inventory = inventory;
        this.breakers = breakers;
        this.meters = meters;
    }

    public Map<String, CatalogClient.ProductInfo> prices(List<String> skus) {
        return breakers.create("catalog").run(
                () -> catalog.batch(skus).stream()
                        .collect(Collectors.toMap(CatalogClient.ProductInfo::sku, Function.identity())),
                failure -> {
                    if (failure instanceof HttpClientErrorException.NotFound) {
                        throw ApiException.badRequest("UNKNOWN_SKU", "One or more SKUs do not exist: " + skus);
                    }
                    log.warn("Catalog unavailable: {}", failure.toString());
                    throw ApiException.unavailable("CATALOG_UNAVAILABLE",
                            "Prices cannot be confirmed right now. Please retry shortly.");
                });
    }

    /**
     * @return stock levels, or empty when inventory is unavailable (degraded mode).
     */
    public Optional<List<InventoryClient.Stock>> stock(List<String> skus) {
        return breakers.create("inventory").run(
                () -> Optional.of(inventory.availability(skus)),
                failure -> {
                    meters.counter("shopflow.degraded.calls", "dependency", "inventory").increment();
                    log.warn("Inventory pre-check skipped (degraded mode): {}", failure.toString());
                    return Optional.empty();
                });
    }

}
