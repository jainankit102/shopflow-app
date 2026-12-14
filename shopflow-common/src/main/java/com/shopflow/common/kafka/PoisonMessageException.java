package com.shopflow.common.kafka;

/**
 * Thrown when a message can never be processed (bad JSON, missing fields...).
 * The Kafka error handler is told NOT to retry this type: it goes straight to the dead-letter topic.
 */
public class PoisonMessageException extends RuntimeException {
    public PoisonMessageException(String message, Throwable cause) {
        super(message, cause);
    }
}
