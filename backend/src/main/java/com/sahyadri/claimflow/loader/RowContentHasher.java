package com.sahyadri.claimflow.loader;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

/**
 * Idempotency key for one input row.
 *
 * <p>The hash is SHA-256 over the extracted values in header order, joined
 * with U+001F (unit separator) so field boundaries cannot collide. Two rows
 * with identical extracted values always produce the same hash; rows that
 * differ in any field produce a different hash. The same {@code POL_NO} with
 * a different policy period therefore remains a distinct row.
 */
final class RowContentHasher {

    private static final String SEPARATOR = "\u001F";

    private RowContentHasher() {
    }

    static String hash(Map<String, String> values, List<String> columnsInOrder) {
        StringBuilder joined = new StringBuilder();
        for (int i = 0; i < columnsInOrder.size(); i++) {
            if (i > 0) {
                joined.append(SEPARATOR);
            }
            String value = values.get(columnsInOrder.get(i));
            joined.append(value == null ? "" : value);
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(joined.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
