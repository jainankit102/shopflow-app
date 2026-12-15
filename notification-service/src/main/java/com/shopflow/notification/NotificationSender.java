package com.shopflow.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import io.micrometer.core.instrument.MeterRegistry;

@Component
public class NotificationSender {
    
    private static final Logger logger = LoggerFactory.getLogger(NotificationSender.class);
    private final MeterRegistry meterRegistry;

    public NotificationSender(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    public void sendNotification(String type, String customerId, String subject, String body) {
        
        if("poison".equalsIgnoreCase(customerId)){
            throw new IllegalArgumentException("Poison customerId detected");
        }
        
        logger.info("Sending notification of type {} to customer {} with subject: {}", type, customerId, subject);
        meterRegistry.counter("notifications.sent", "type", type).increment();
    }

    
}
