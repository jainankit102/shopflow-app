package com.shopflow.gateway;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.circuitbreaker.resilience4j.ReactiveResilience4JCircuitBreakerFactory;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JConfigBuilder;
import org.springframework.cloud.client.circuitbreaker.Customizer;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.server.reactive.ServerHttpRequest;

import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.timelimiter.TimeLimiterConfig;
import reactor.core.publisher.Mono;

@Configuration
public class GatewayConfig {

    public static final String REQUEST_ID = "X-Request-Id";

    private static final Logger log = LoggerFactory.getLogger(GatewayConfig.class);

    /**
     * Decides WHO a rate limit applies to. Clients that send an API key get their
     * own bucket;
     * anonymous clients are limited per IP address.
     */
    @Bean
    public KeyResolver clientKeyResolver() {
        return exchange -> {
            String apiKey = exchange.getRequest().getHeaders().getFirst("X-API-Key");
            if (apiKey != null && !apiKey.isBlank()) {
                return Mono.just("key:" + apiKey);
            }
            String ip = Optional.ofNullable(exchange.getRequest().getRemoteAddress())
                    .map(a -> a.getAddress().getHostAddress())
                    .orElse("unknown");

            log.info("clientKeyResolver for apikey {} and ip {} ", apiKey, ip);

            return Mono.just("ip:" + ip);
        };
    }

    /**
     * Adds a correlation id to every request (unless the client sent one) and
     * echoes it back in the
     * response. Useful for support tickets and for grepping logs across services.
     */
    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE)
    public GlobalFilter requestIdFilter() {
        return (exchange, chain) -> {
            String requestId = Optional.ofNullable(exchange.getRequest().getHeaders().getFirst(REQUEST_ID))
                    .orElse(UUID.randomUUID().toString());
            ServerHttpRequest request = exchange.getRequest().mutate()
                    .headers(h -> h.set(REQUEST_ID, requestId))
                    .build();
            exchange.getResponse().getHeaders().set(REQUEST_ID, requestId);
            return chain.filter(exchange.mutate().request(request).build());
        };
    }

    /**
     * Default circuit breaker settings for every route:
     * open the circuit when 50% of the last 10 calls failed, stay open 10s, then
     * let 3 trial calls
     * through (half-open). Each call times out after 4s.
     */
    @Bean
    public Customizer<ReactiveResilience4JCircuitBreakerFactory> defaultCircuitBreaker() {
        return factory -> factory.configureDefault(id -> new Resilience4JConfigBuilder(id)
                .circuitBreakerConfig(CircuitBreakerConfig.custom()
                        .slidingWindowSize(10)
                        .minimumNumberOfCalls(5)
                        .failureRateThreshold(50)
                        .waitDurationInOpenState(Duration.ofSeconds(10))
                        .permittedNumberOfCallsInHalfOpenState(3)
                        .build())
                .timeLimiterConfig(TimeLimiterConfig.custom()
                        .timeoutDuration(Duration.ofSeconds(4))
                        .build())
                .build());
    }
}
