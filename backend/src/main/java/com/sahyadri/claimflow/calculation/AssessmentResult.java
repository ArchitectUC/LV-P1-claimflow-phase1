package com.sahyadri.claimflow.calculation;

import java.math.BigDecimal;
import java.util.List;

/**
 * {@code netBeforeRounding} is the line total less excess. {@code amountPayable} is that figure in whole
 * rupees, and is null when the claim is stopped.
 */
public record AssessmentResult(
        List<LineResult> lines,
        BigDecimal totalClaimed,
        BigDecimal totalDepreciation,
        BigDecimal totalAdmissible,
        BigDecimal compulsoryExcess,
        BigDecimal voluntaryExcess,
        BigDecimal netBeforeRounding,
        BigDecimal amountPayable,
        List<StopReason> stopReasons,
        List<String> warnings) {

    public boolean stopped() {
        return !stopReasons.isEmpty();
    }
}
