package com.shopflow.notification;

import java.time.Duration;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
public class Deduplicator {
    
    private static final Duration TTL = Duration.ofDays(7);
    private final StringRedisTemplate redis;

    public Deduplicator(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public boolean firstTime(String eventId) {
        Boolean set = redis.opsForValue().setIfAbsent("notif:event:" + eventId, "1", TTL);
        return Boolean.TRUE.equals(set);
    }

    public void forget(String eventId) {
        redis.delete("notif:event:" + eventId);
    }
}
