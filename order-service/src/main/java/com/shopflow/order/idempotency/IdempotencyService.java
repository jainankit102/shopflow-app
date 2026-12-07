package com.shopflow.order.idempotency;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.shopflow.common.web.ApiException;

@Service
public class IdempotencyService {

    private static final Logger log = LoggerFactory.getLogger(IdempotencyService.class);
    private static final Duration RETENTION = Duration.ofHours(24);

    private final JdbcTemplate jdbc;

    public IdempotencyService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record StoredResponse(int status, String body) {
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Optional<StoredResponse> begin(String key, String requestHash) {
        Instant now = Instant.now();

        int inserted = jdbc.update(
                """
                        INSERT INTO idempotency_keys (idempotency_key, request_hash, status, created_at, expires_at) VALUES(?,?,'IN_PROGRESS',?,?) ON CONFLICT (idempotency_key) DO NOTHING""",
                key, requestHash, Timestamp.from(now), Timestamp.from(now.plus(RETENTION)));

        if (inserted == 1) {
            return Optional.empty();
        }

        List<Object[]> rows = jdbc.query(
                "SELECT request_hash, status, response_status, response_body FROM idempotency_keys WHERE idempotency_key = ?",
                (rs, i) -> new Object[] { rs.getString(1), rs.getString(2), rs.getObject(3, Integer.class),
                        rs.getString(4) },
                key);

        if (rows.isEmpty()) {
            throw ApiException.conflict("REQUEST_IN_PROGRESS", "Please retry the request");
        }

        Object[] row = rows.getFirst();
        if (!requestHash.equals(row[0])) {
            throw new ApiException(HttpStatus.valueOf(422), "IDEMPOTENCY_KEY_REUSED",
                    "This idempotency key was alreay used with diff request");
        }
        if ("IN_PROGRESS".equals(row[1])) {
            throw ApiException.conflict("REQUEST_IN_PROGRESS",
                    "A request with this idempotency key is still beign used");
        }

        log.info("Replaying stored response for Idempotency-Key {}", key);
        return Optional.of(new StoredResponse((Integer) row[2], (String) row[3]));

    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void complete(String key, int status, String body) {
        jdbc.update(
                "UPDATE idempotency_keys SET status = 'COMPLETED', response_status = ?, response_body = ? WHERE idempotency_key = ?",
                status, body, key);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void release(String key) {
        jdbc.update("DELETE FROM idempotency_keys WHERE idempotency_key = ? AND status = 'IN_PROGRESS'", key);
    }

    @Scheduled (cron = "0 15 * * * *")
    public void purgeExpired() {
        int n = jdbc.update("DELETE FROM idempotency_keys WHERE expires_at < now()");
        log.info("Purged {} expired idempotency keys", n);
    }

}
