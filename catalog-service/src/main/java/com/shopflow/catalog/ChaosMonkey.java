package com.shopflow.catalog;

import java.util.concurrent.ThreadLocalRandom;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.shopflow.common.web.ApiException;

@Component
public class ChaosMonkey {

    private volatile double failureRate;
    private volatile long latencyMs;

    public ChaosMonkey(@Value("${shopflow.chaos.failure-rate:0.0}") double failureRate,
            @Value("${shopflow.chaos.latency-ms:0}") long latencyMs) {
        this.failureRate = failureRate;
        this.latencyMs = latencyMs;
    }

    public void maybeMisbehave() {
        if (latencyMs > 0) {
            try {
                Thread.sleep(latencyMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        if (failureRate > 0 && ThreadLocalRandom.current().nextDouble() < failureRate) {
            throw new IllegalStateException("Chaos monkey struck (failure-rate=" + failureRate + ")");
        }
    }

    public void configure(double failureRate, long latencyMs) {
        if (failureRate < 0 || failureRate > 1) {
            throw ApiException.badRequest("INVALID_CHAOS", "failureRate must be between 0 and 1");
        }
        this.failureRate = failureRate;
        this.latencyMs = Math.max(0, latencyMs);
    }

    public String describe() {
        return "failureRate=" + failureRate + ", latencyMs=" + latencyMs;
    }

}
