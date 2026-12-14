package com.shopflow.common.kafka;

import org.apache.kafka.common.TopicPartition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

import com.shopflow.common.events.Topics;

/**
 * Consumer error handling shared by every service that reads from Kafka.
 *
 * <ol>
 *   <li>A failing record is retried in place 3 more times, 1 second apart (transient errors such as
 *       a database restart usually heal within that window).</li>
 *   <li>If it still fails, it is published to {@code <topic>.DLT} (dead-letter topic) together with
 *       headers describing the exception, and the consumer moves on. One bad message never blocks
 *       the partition forever.</li>
 *   <li>{@link PoisonMessageException} and {@link IllegalArgumentException} skip retries: retrying
 *       a malformed message cannot succeed.</li>
 * </ol>
 *
 * Spring Boot automatically wires a {@code DefaultErrorHandler} bean into its listener container factory.
 */
@Configuration
public class KafkaErrorHandlingConfig {

    private static final Logger log = LoggerFactory.getLogger(KafkaErrorHandlingConfig.class);

    @Bean
    public DefaultErrorHandler kafkaErrorHandler(KafkaOperations<Object, Object> kafkaOperations) {
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(kafkaOperations,
                // partition -1 lets Kafka pick the partition, so the DLT may have any partition count
                (record, ex) -> new TopicPartition(record.topic() + Topics.DLT_SUFFIX, -1));

        DefaultErrorHandler handler = new DefaultErrorHandler(recoverer, new FixedBackOff(1_000L, 3L));
        handler.addNotRetryableExceptions(PoisonMessageException.class, IllegalArgumentException.class);
        handler.setRetryListeners((record, ex, attempt) ->
                log.warn("Retrying record topic={} offset={} attempt={} error={}",
                        record.topic(), record.offset(), attempt, ex.getMessage()));
        return handler;
    }
}
