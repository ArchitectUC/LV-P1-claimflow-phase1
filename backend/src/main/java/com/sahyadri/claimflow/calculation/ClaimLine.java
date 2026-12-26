package com.sahyadri.claimflow.calculation;

import java.math.BigDecimal;

/** One line of the estimate. Material is set for PART lines only. */
public record ClaimLine(String description, LineType type, PartMaterial material, BigDecimal claimedAmount) {

    public ClaimLine {
        if (type == null) {
            throw new IllegalArgumentException("Line type is required");
        }
        if ((type == LineType.PART) != (material != null)) {
            throw new IllegalArgumentException("A material is required for a part line and not allowed on other lines");
        }
        if (claimedAmount == null || claimedAmount.signum() < 0) {
            throw new IllegalArgumentException("Claimed amount must be zero or more");
        }
    }
}
