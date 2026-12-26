package com.sahyadri.claimflow.calculation;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Everything the calculation needs. {@code engineCc} is only used for private cars. */
public record AssessmentInput(
        BigDecimal idv,
        int manufactureYear,
        LocalDate dateOfLoss,
        boolean zeroDepreciation,
        VehicleClass vehicleClass,
        Integer engineCc,
        BigDecimal voluntaryExcess,
        List<ClaimLine> lines) {
}
