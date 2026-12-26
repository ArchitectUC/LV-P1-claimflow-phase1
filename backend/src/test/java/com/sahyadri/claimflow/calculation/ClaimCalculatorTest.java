package com.sahyadri.claimflow.calculation;

import static com.sahyadri.claimflow.calculation.LineType.LABOUR;
import static com.sahyadri.claimflow.calculation.LineType.PAINTING;
import static com.sahyadri.claimflow.calculation.LineType.PART;
import static com.sahyadri.claimflow.calculation.PartMaterial.FIBRE;
import static com.sahyadri.claimflow.calculation.PartMaterial.GLASS;
import static com.sahyadri.claimflow.calculation.PartMaterial.METAL;
import static com.sahyadri.claimflow.calculation.PartMaterial.PLASTIC;
import static com.sahyadri.claimflow.calculation.PartMaterial.RUBBER;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

/** The three review cases are the hand calculations in DESIGN.md section 3. */
class ClaimCalculatorTest {

    @Test
    void reviewCase1ClientSampleSheet() {
        AssessmentResult result = ClaimCalculator.calculate(new AssessmentInput(
                money("412000"), 2024, LocalDate.of(2026, 12, 10), false, VehicleClass.PRIVATE_CAR, 1500, null,
                List.of(part("Front bumper", PLASTIC, "6400"),
                        part("Bonnet", METAL, "11800"),
                        part("Windscreen", GLASS, "7250"),
                        new ClaimLine("Labour", LABOUR, null, money("4500")))));

        assertLinePayables(result, "3200.00", "10030.00", "7250.00", "4500.00");
        assertAmount("24980.00", result.totalAdmissible());
        assertAmount("1000", result.compulsoryExcess());
        assertAmount("23980", result.amountPayable());
        assertEquals(List.of(), result.stopReasons());
    }

    @Test
    void reviewCase2AllDepreciationTypesAndRounding() {
        AssessmentResult result = ClaimCalculator.calculate(new AssessmentInput(
                money("650000"), 2022, LocalDate.of(2026, 11, 15), false, VehicleClass.PRIVATE_CAR, 1800,
                money("500"),
                List.of(part("Rear bumper", PLASTIC, "3333"),
                        part("Door seal", RUBBER, "845"),
                        part("Rear door", METAL, "12450"),
                        part("Spoiler", FIBRE, "2775"),
                        new ClaimLine("Painting", PAINTING, null, money("3010")),
                        new ClaimLine("Labour", LABOUR, null, money("3200")))));

        assertLinePayables(result, "1666.50", "422.50", "8092.50", "1942.50", "2633.75", "3200.00");
        assertAmount("17957.75", result.totalAdmissible());
        assertAmount("2000", result.compulsoryExcess());
        assertAmount("15457.75", result.netBeforeRounding());
        assertAmount("15458", result.amountPayable());
        assertEquals(List.of(), result.stopReasons());
    }

    @Test
    void reviewCase3AboveIdvIsStopped() {
        AssessmentResult result = ClaimCalculator.calculate(new AssessmentInput(
                money("22800"), 2015, LocalDate.of(2026, 10, 20), false, VehicleClass.TWO_WHEELER, null, null,
                List.of(part("Frame", METAL, "18000"),
                        part("Headlamp glass", GLASS, "6500"),
                        new ClaimLine("Labour", LABOUR, null, money("9000")))));

        assertLinePayables(result, "9000.00", "6500.00", "9000.00");
        assertAmount("24400", result.netBeforeRounding());
        assertNull(result.amountPayable());
        assertEquals(List.of(StopReason.REPAIR_EXCEEDS_75_PERCENT_OF_IDV, StopReason.PAYABLE_EXCEEDS_IDV),
                result.stopReasons());
    }

    @Test
    void roundsHalfARupeeUpAndBelowHalfDown() {
        assertAmount("101", ClaimCalculator.roundPayable(money("100.50")));
        assertAmount("100", ClaimCalculator.roundPayable(money("100.49")));
        // HALF_EVEN would give 100 here.
        assertAmount("101", labourOnly("100000", "1100.50").amountPayable());
    }

    @Test
    void repairOfExactly75PercentIsAllowedAndOnePaisaMoreIsStopped() {
        assertAmount("6500", labourOnly("10000", "7500.00").amountPayable());
        assertEquals(List.of(StopReason.REPAIR_EXCEEDS_75_PERCENT_OF_IDV),
                labourOnly("10000", "7500.01").stopReasons());
    }

    @Test
    void excessLargerThanTheClaimPaysZero() {
        assertAmount("0", labourOnly("100000", "400").amountPayable());
    }

    @Test
    void zeroDepreciationPaysPartsAndPaintingInFullAndWarns() {
        AssessmentResult result = ClaimCalculator.calculate(new AssessmentInput(
                money("500000"), 2020, LocalDate.of(2026, 11, 1), true, VehicleClass.PRIVATE_CAR, 1200, null,
                List.of(part("Bumper", PLASTIC, "4000"),
                        new ClaimLine("Painting", PAINTING, null, money("2000")))));

        assertAmount("5000", result.amountPayable());
        assertEquals(List.of(ClaimCalculator.ZERO_DEPRECIATION_LIMIT_NOT_CHECKED), result.warnings());
    }

    @Test
    void metalDepreciationAtEveryBandBoundary() {
        assertBand(0, LocalDate.of(2020, 7, 1), 5);
        assertBand(5, LocalDate.of(2021, 1, 1), 10);
        assertBand(10, LocalDate.of(2022, 1, 1), 15);
        assertBand(15, LocalDate.of(2023, 1, 1), 25);
        assertBand(25, LocalDate.of(2024, 1, 1), 35);
        assertBand(35, LocalDate.of(2025, 1, 1), 40);
        assertBand(40, LocalDate.of(2030, 1, 1), 50);
    }

    @Test
    void manufactureYearAfterTheLossIsRefused() {
        assertThrows(IllegalArgumentException.class,
                () -> ClaimCalculator.metalDepreciationPercent(2027, LocalDate.of(2026, 12, 1)));
    }

    private static void assertBand(int onBoundary, LocalDate boundary, int dayAfter) {
        assertEquals(onBoundary, ClaimCalculator.metalDepreciationPercent(2020, boundary));
        assertEquals(dayAfter, ClaimCalculator.metalDepreciationPercent(2020, boundary.plusDays(1)));
    }

    private static AssessmentResult labourOnly(String idv, String amount) {
        return ClaimCalculator.calculate(new AssessmentInput(
                money(idv), 2024, LocalDate.of(2026, 12, 1), false, VehicleClass.PRIVATE_CAR, 1200, null,
                List.of(new ClaimLine("Labour", LABOUR, null, money(amount)))));
    }

    private static ClaimLine part(String description, PartMaterial material, String amount) {
        return new ClaimLine(description, PART, material, money(amount));
    }

    private static BigDecimal money(String value) {
        return new BigDecimal(value);
    }

    private static void assertAmount(String expected, BigDecimal actual) {
        assertEquals(0, money(expected).compareTo(actual), "expected " + expected + " but was " + actual);
    }

    private static void assertLinePayables(AssessmentResult result, String... expected) {
        assertEquals(expected.length, result.lines().size());
        for (int i = 0; i < expected.length; i++) {
            assertAmount(expected[i], result.lines().get(i).payableAmount());
        }
    }
}
