package com.sahyadri.claimflow.calculation;

import java.math.BigDecimal;

/** Amounts are exact (not rounded). {@code payableAmount} is before the excess, which is not split across lines. */
public record LineResult(
        int lineNumber,
        String description,
        LineType type,
        PartMaterial material,
        BigDecimal claimedAmount,
        BigDecimal depreciationPercent,
        BigDecimal depreciationAmount,
        BigDecimal payableAmount) {
}
