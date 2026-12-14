package com.shopflow.common.outbox;

import java.sql.Timestamp;
import java.time.Instant;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * IDEMPOTENT CONSUMER.
 *
 * <p>Kafka (and our outbox) deliver at-least-once, so the same event can arrive twice. Before
 * handling an event we try to insert its id into {@code processed_events}. The primary key makes
 * the insert succeed exactly once. Because it runs in the <b>same transaction</b> as the business
 * change, "mark processed" and "apply change" commit or roll back together.
 */
@Component
public class IdempotentConsumerGuard {

    private final JdbcTemplate jdbc;

    public IdempotentConsumerGuard(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** @return true the first time an event id is seen, false for duplicates. */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean firstTime(String eventId, String consumer) {
        int inserted = jdbc.update("""
                INSERT INTO processed_events (event_id, consumer, processed_at)
                VALUES (?, ?, ?)
                ON CONFLICT (event_id, consumer) DO NOTHING
                """, eventId, consumer, Timestamp.from(Instant.now()));
        return inserted == 1;
    }
}
