package com.sahyadri.claimflow.calculation;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * The payable amount rules of DESIGN.md section 3. No rounding happens anywhere except in
 * {@link #roundPayable}.
 */
public final class ClaimCalculator {

    public static final String ZERO_DEPRECIATION_LIMIT_NOT_CHECKED = "ZERO_DEPRECIATION_LIMIT_NOT_CHECKED";

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal FIFTY = new BigDecimal("50");
    private static final BigDecimal THIRTY = new BigDecimal("30");
    /** 50% depreciation on the 25% of a painting bill that counts as material. */
    private static final BigDecimal PAINTING_PERCENT = new BigDecimal("12.5");
    private static final BigDecimal REPAIR_LIMIT_OF_IDV = new BigDecimal("0.75");
    private static final int SMALL_CAR_MAX_CC = 1500;

    private ClaimCalculator() {
    }

    public static AssessmentResult calculate(AssessmentInput input) {
        BigDecimal voluntaryExcess = input.voluntaryExcess() == null ? BigDecimal.ZERO : input.voluntaryExcess();
        if (voluntaryExcess.signum() < 0) {
            throw new IllegalArgumentException("Voluntary excess must be zero or more");
        }
        BigDecimal compulsoryExcess = compulsoryExcess(input.vehicleClass(), input.engineCc());
        int metalPercent = metalDepreciationPercent(input.manufactureYear(), input.dateOfLoss());

        List<LineResult> lines = new ArrayList<>();
        BigDecimal totalClaimed = BigDecimal.ZERO;
        BigDecimal totalDepreciation = BigDecimal.ZERO;
        BigDecimal totalAdmissible = BigDecimal.ZERO;
        for (ClaimLine line : input.lines()) {
            BigDecimal percent = input.zeroDepreciation() ? BigDecimal.ZERO : depreciationPercent(line, metalPercent);
            BigDecimal depreciation = line.claimedAmount().multiply(percent).divide(HUNDRED);
            BigDecimal payable = line.claimedAmount().subtract(depreciation);
            lines.add(new LineResult(lines.size() + 1, line.description(), line.type(), line.material(),
                    money(line.claimedAmount()), percent, money(depreciation), money(payable)));
            totalClaimed = totalClaimed.add(line.claimedAmount());
            totalDepreciation = totalDepreciation.add(depreciation);
            totalAdmissible = totalAdmissible.add(payable);
        }

        // Excess is taken once from the total and can never make the claim negative.
        BigDecimal net = totalAdmissible.subtract(compulsoryExcess).subtract(voluntaryExcess).max(BigDecimal.ZERO);
        BigDecimal rounded = roundPayable(net);

        List<StopReason> stopReasons = new ArrayList<>();
        if (totalClaimed.compareTo(input.idv().multiply(REPAIR_LIMIT_OF_IDV)) > 0) {
            stopReasons.add(StopReason.REPAIR_EXCEEDS_75_PERCENT_OF_IDV);
        }
        if (rounded.compareTo(input.idv()) > 0) {
            stopReasons.add(StopReason.PAYABLE_EXCEEDS_IDV);
        }

        List<String> warnings = input.zeroDepreciation()
                ? List.of(ZERO_DEPRECIATION_LIMIT_NOT_CHECKED)
                : List.of();

        return new AssessmentResult(List.copyOf(lines), money(totalClaimed), money(totalDepreciation),
                money(totalAdmissible), money(compulsoryExcess), money(voluntaryExcess), money(net),
                stopReasons.isEmpty() ? rounded : null, List.copyOf(stopReasons), warnings);
    }

    /** The rounding rule: nearest whole rupee, half a rupee up, applied once to the final amount. */
    static BigDecimal roundPayable(BigDecimal amount) {
        return amount.setScale(0, RoundingMode.HALF_UP);
    }

    /** Age runs from 1 January of the manufacture year; a boundary date belongs to the lower band. */
    static int metalDepreciationPercent(int manufactureYear, LocalDate dateOfLoss) {
        LocalDate start = LocalDate.of(manufactureYear, 1, 1);
        if (dateOfLoss.isBefore(start)) {
            throw new IllegalArgumentException("Year of manufacture is after the date of loss");
        }
        if (!dateOfLoss.isAfter(start.plusMonths(6))) {
            return 0;
        }
        int[][] bandsByYears = {{1, 5}, {2, 10}, {3, 15}, {4, 25}, {5, 35}, {10, 40}};
        for (int[] band : bandsByYears) {
            if (!dateOfLoss.isAfter(start.plusYears(band[0]))) {
                return band[1];
            }
        }
        return 50;
    }

    private static BigDecimal depreciationPercent(ClaimLine line, int metalPercent) {
        return switch (line.type()) {
            case LABOUR -> BigDecimal.ZERO;
            case PAINTING -> PAINTING_PERCENT;
            case PART -> switch (line.material()) {
                case RUBBER, NYLON, PLASTIC, BATTERY -> FIFTY;
                case FIBRE -> THIRTY;
                case GLASS -> BigDecimal.ZERO;
                case METAL -> BigDecimal.valueOf(metalPercent);
            };
        };
    }

    private static BigDecimal compulsoryExcess(VehicleClass vehicleClass, Integer engineCc) {
        if (vehicleClass == VehicleClass.TWO_WHEELER) {
            return new BigDecimal("100");
        }
        if (engineCc == null || engineCc <= 0) {
            throw new IllegalArgumentException("Engine capacity (cc) is required for a private car");
        }
        return new BigDecimal(engineCc <= SMALL_CAR_MAX_CC ? "1000" : "2000");
    }

    /** At least two decimal places, without dropping any exact digit. */
    private static BigDecimal money(BigDecimal amount) {
        BigDecimal stripped = amount.stripTrailingZeros();
        return stripped.scale() < 2 ? stripped.setScale(2) : stripped;
    }
}
