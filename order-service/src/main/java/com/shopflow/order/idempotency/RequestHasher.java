package com.shopflow.order.idempotency;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

public final class RequestHasher {

    private RequestHasher() {
        // Private constructor to prevent instantiation
    }

    public static String hash(String json) {

        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(json.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new RuntimeException("Error occurred while hashing the request", e);
        }
    }
}
