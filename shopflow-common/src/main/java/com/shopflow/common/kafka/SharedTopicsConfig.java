package com.shopflow.common.kafka;

import java.util.ArrayList;
import java.util.List;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;

import com.shopflow.common.events.Topics;

/**
 * Declares every topic (and its dead-letter topic). Spring's KafkaAdmin creates missing topics at
 * startup and leaves existing ones alone, so it is safe for every service to declare them.
 *
 * <p>3 partitions = up to 3 consumer instances per group can work in parallel. Replication factor
 * is 1 because the local cluster has one broker; production uses 3 with min.insync.replicas=2.
 */
@Configuration
public class SharedTopicsConfig {

    private static final List<String> TOPICS = List.of(
            Topics.ORDER_CREATED, Topics.ORDER_CONFIRMED, Topics.ORDER_CANCELLED,
            Topics.INVENTORY_RESERVED, Topics.INVENTORY_REJECTED,
            Topics.PAYMENT_COMPLETED, Topics.PAYMENT_FAILED);

    @Bean
    public KafkaAdmin.NewTopics shopflowTopics() {
        List<NewTopic> all = new ArrayList<>();
        for (String name : TOPICS) {
            all.add(TopicBuilder.name(name).partitions(3).replicas(1).build());
            all.add(TopicBuilder.name(name + Topics.DLT_SUFFIX).partitions(1).replicas(1).build());
        }
        return new KafkaAdmin.NewTopics(all.toArray(NewTopic[]::new));
    }
}
