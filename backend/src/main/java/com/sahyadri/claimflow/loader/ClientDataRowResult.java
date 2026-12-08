
package com.sahyadri.claimflow.loader;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public record ClientDataRowResult(
        long rowNumber,
        Status status,
        Map<String, String> values,
        List<String> reasons) {

    public ClientDataRowResult {
        if (rowNumber < 1) {
            throw new IllegalArgumentException("Row number must be positive");
        }

        Objects.requireNonNull(status, "Status cannot be null");
        Objects.requireNonNull(values, "Values cannot be null");
        Objects.requireNonNull(reasons, "Reasons cannot be null");

        values = Collections.unmodifiableMap(new LinkedHashMap<>(values));
        reasons = List.copyOf(reasons);
    }

    public enum Status {
        LOADED,
        LOADED_WITH_CORRECTION,
        SKIPPED
    }
}
