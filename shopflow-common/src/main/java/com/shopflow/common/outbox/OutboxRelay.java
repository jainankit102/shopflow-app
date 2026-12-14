package com.shopflow.common.outbox;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;

/**
 * TRANSACTIONAL OUTBOX - relay side ("polling publisher").
 *
 * <p>Every few hundred milliseconds it locks a batch of unpublished rows, sends them to Kafka and
 * marks them published. Key details:
 * <ul>
 *   <li>{@code FOR UPDATE SKIP LOCKED}: several replicas of the service can run the relay at once.
 *       Each grabs different rows, nobody waits, no row is sent twice concurrently.</li>
 *   <li>Delivery is <b>at-least-once</b>: if we crash after Kafka accepted the message but before
 *       the UPDATE commits, the row is sent again. Consumers must therefore be idempotent
 *       (see {@link IdempotentConsumerGuard}).</li>
 *   <li>Rows are published in {@code created_at} order and keyed by aggregate id, which preserves
 *       per-order ordering on the Kafka partition.</li>
 * </ul>
 * Production alternative: Change Data Capture (Debezium) tails the database log instead of polling.
 */
@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final JdbcTemplate jdbc;
    private final KafkaTemplate<String, String> kafka;
    private final TransactionTemplate tx;
    private final ObjectProvider<Tracer> tracer;
    private final int batchSize;
    private final AtomicLong pending = new AtomicLong();

    public OutboxRelay(JdbcTemplate jdbc, KafkaTemplate<String, String> kafka, TransactionTemplate tx,
                       ObjectProvider<Tracer> tracer, MeterRegistry meters,
                       @Value("${shopflow.outbox.batch-size:50}") int batchSize) {
        this.jdbc = jdbc;
        this.kafka = kafka;
        this.tx = tx;
        this.tracer = tracer;
        this.batchSize = batchSize;
        // Exposed as shopflow_outbox_pending in Prometheus. A growing value means Kafka is unreachable.
        Gauge.builder("shopflow.outbox.pending", pending, AtomicLong::get)
                .description("Outbox rows waiting to be published")
                .register(meters);
    }

    private record Row(UUID id, String topic, String key, String payload, String traceId, String spanId) {
    }

    @Scheduled(fixedDelayString = "${shopflow.outbox.poll-interval-ms:500}")
    public void publishPending() {
        tx.executeWithoutResult(status -> {
            List<Row> rows = jdbc.query("""
                    SELECT id, topic, event_key, payload, trace_id, span_id FROM outbox
                    WHERE published_at IS NULL
                    ORDER BY created_at
                    LIMIT ?
                    FOR UPDATE SKIP LOCKED
                    """,
                    (rs, i) -> new Row(rs.getObject("id", UUID.class), rs.getString("topic"),
                            rs.getString("event_key"), rs.getString("payload"),
                            rs.getString("trace_id"), rs.getString("span_id")),
                    batchSize);

            for (Row row : rows) {
                try {
                    sendWithinOriginalTrace(row);
                    jdbc.update("UPDATE outbox SET published_at = ? WHERE id = ?",
                            Timestamp.from(Instant.now()), row.id());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                } catch (Exception e) {
                    // Stop the batch to keep ordering; the row stays unpublished and is retried next tick.
                    jdbc.update("UPDATE outbox SET attempts = attempts + 1, last_error = ? WHERE id = ?",
                            truncate(e.getMessage()), row.id());
                    log.warn("Outbox publish failed for row {} topic {}: {}", row.id(), row.topic(), e.getMessage());
                    break;
                }
            }
        });
        Long count = jdbc.queryForObject("SELECT count(*) FROM outbox WHERE published_at IS NULL", Long.class);
        pending.set(count == null ? 0 : count);
    }

    /**
     * Re-opens a child span of the request that wrote the row. The Kafka producer observation then
     * injects a W3C {@code traceparent} header, and the consumer continues the same trace.
     */
    private void sendWithinOriginalTrace(Row row) throws Exception {
        Tracer t = tracer.getIfAvailable();
        if (t == null || row.traceId() == null || row.spanId() == null) {
            kafka.send(row.topic(), row.key(), row.payload()).get(5, TimeUnit.SECONDS);
            return;
        }
        TraceContext parent = t.traceContextBuilder()
                .traceId(row.traceId())
                .spanId(row.spanId())
                .sampled(true)
                .build();
        Span span = t.spanBuilder().setParent(parent).name("outbox publish " + row.topic()).start();
        try (Tracer.SpanInScope ignored = t.withSpan(span)) {
            // Wait for the broker ack (acks=all) before the caller marks the row as published.
            kafka.send(row.topic(), row.key(), row.payload()).get(5, TimeUnit.SECONDS);
        } catch (Exception e) {
            span.error(e);
            throw e;
        } finally {
            span.end();
        }
    }

    /** Housekeeping: published rows older than 7 days are no longer needed. */
    @Scheduled(cron = "${shopflow.outbox.cleanup-cron:0 0 3 * * *}")
    public void cleanup() {
        int deleted = jdbc.update("DELETE FROM outbox WHERE published_at < now() - interval '7 days'");
        log.info("Outbox cleanup removed {} rows", deleted);
    }

    private static String truncate(String s) {
        if (s == null) {
            return null;
        }
        return s.length() > 500 ? s.substring(0, 500) : s;
    }
}
