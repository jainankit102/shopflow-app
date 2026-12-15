package com.shopflow.notification;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AlertWebhookController {
    
    private static final Logger log = LoggerFactory.getLogger(AlertWebhookController.class);

    @PostMapping("/internals/alert")
    @SuppressWarnings("unchecked")
    public ResponseEntity<Void> receiveAlert(@RequestBody Map<String, Object> alertPayload) {
        log.info("Received alert: {}", alertPayload);
        List<Map<String, Object>> alerts = (List<Map<String, Object>>) alertPayload.getOrDefault("alerts", List.of());
        for (Map<String, Object> alert : alerts) {
            Map<String, Object> labels = (Map<String, Object>) alert.getOrDefault("labels", Map.of());
            Map<String, Object> annotations = (Map<String, Object>) alert.getOrDefault("annotations", Map.of());
            log.warn("ALERT [{}] {} severity={} service={} :: {}",
                    alert.get("status"), labels.get("alertname"), labels.get("severity"),
                    labels.getOrDefault("application", labels.get("instance")), annotations.get("summary"));
        }
        return ResponseEntity.ok().build();
    }
}
