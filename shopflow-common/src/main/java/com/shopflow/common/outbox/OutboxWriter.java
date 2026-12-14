package com.shopflow.common.outbox;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.shopflow.common.helper.JsonCodec;

import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;

/**
 * TRANSACTIONAL OUTBOX - write side.
 *
 * <p>The "dual write" problem: if a service updates its database and then publishes to Kafka, a
 * crash between the two leaves the system inconsistent (order saved, event lost - or the reverse).
 *
 * <p>The fix: write the event into an {@code outbox} table <b>in the same database transaction</b>
 * as the business change. Either both commit or neither does. {@link OutboxRelay} later publishes
 * the rows to Kafka. {@code Propagation.MANDATORY} makes it a bug to call this outside a transaction.
 *
 * <p>We also store the current trace id / span id. The relay publishes later on another thread,
 * and restores this context so the whole saga still appears as ONE trace in Jaeger.
 */
@Component
public class OutboxWriter {

    private final JdbcTemplate jdbc;
    private final JsonCodec json;
    private final ObjectProvider<Tracer> tracer;

    public OutboxWriter(JdbcTemplate jdbc, JsonCodec json, ObjectProvider<Tracer> tracer) {
        this.jdbc = jdbc;
        this.json = json;
        this.tracer = tracer;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueue(String topic, String key, Object event) {
        String traceId = null;
        String spanId = null;
        Tracer t = tracer.getIfAvailable();
        if (t != null) {
            TraceContext ctx = t.currentTraceContext().context();
            if (ctx != null) {
                traceId = ctx.traceId();
                spanId = ctx.spanId();
            }
        }
        jdbc.update("""
                INSERT INTO outbox (id, topic, event_key, payload, created_at, attempts, trace_id, span_id)
                VALUES (?, ?, ?, ?, ?, 0, ?, ?)
                """,
                UUID.randomUUID(), topic, key, json.toJson(event), Timestamp.from(Instant.now()), traceId, spanId);
    }
}
