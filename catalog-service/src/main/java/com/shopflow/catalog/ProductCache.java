package com.shopflow.catalog;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import tools.jackson.databind.json.JsonMapper;

@Component
public class ProductCache {

    private static final Logger log = LoggerFactory.getLogger(ProductCache.class);
    private static final String PREFIX = "product:";

    private final StringRedisTemplate redis;
    private final JsonMapper json;
    private final Duration ttl;
    private final Counter hits;
    private final Counter misses;
    private final Counter errors;

    public ProductCache(StringRedisTemplate redis, JsonMapper json, MeterRegistry registry, @Value("${shopflow.cache.ttl:10m}") Duration ttl) {
        log.info("ProductCache initialized");
        this.redis = redis;
        this.json = json;
        this.ttl = ttl;
        this.hits = Counter.builder("shopflow.cache.requests").tag("cache", "product").tag("result", "hit")
                .register(registry);
        this.misses = Counter.builder("shopflow.cache.requests").tag("cache", "product").tag("result", "miss")
                .register(registry);
        this.errors = Counter.builder("shopflow.cache.requests").tag("cache", "product").tag("result", "error")
                .register(registry);

    }

    public Optional<ProductDto> get(String sku) {
        try {
            String cached = redis.opsForValue().get(PREFIX + sku);
            log.info("ProductCache.get({}) returned {}", sku, cached);
            if (cached == null) {
                misses.increment();
                return Optional.empty();
            }
            hits.increment();
            return Optional.of(json.readValue(cached, ProductDto.class));
        } catch (RuntimeException e) {
            errors.increment();
            log.warn("Redis read failed for {}, falling back to database: {}", sku, e.getMessage());
            return Optional.empty();
        }
    }

    public void put(ProductDto product) {
        try {
            long jitterSeconds = ThreadLocalRandom.current().nextLong(0, 60);
            redis.opsForValue().set(PREFIX + product.sku(), json.writeValueAsString(product),
                    ttl.plusSeconds(jitterSeconds));
        } catch (RuntimeException e) {
            log.warn("Redis write failed for {}: {}", product.sku(), e.getMessage());
        }
    }

    public void evict(String sku) {
        try {
            log.info("Delete sku from cachce {}", sku);
            redis.delete(PREFIX + sku);
        } catch (RuntimeException e) {
            // The TTL is the safety net: a stale entry disappears within ~10 minutes anyway.
            log.warn("Redis evict failed for {}: {}", sku, e.getMessage());
        }
    }

}
