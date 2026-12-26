package com.sahyadri.claimflow.calculation;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;

/** Reads the calculation inputs from the raw text kept in {@code imported_policy}. */
public record PolicyTerms(BigDecimal idv, int manufactureYear, boolean zeroDepreciation) {

    private static final Set<String> ZERO_DEP_CODES = Set.of("ZD", "NIL DEP", "ZERO DEP");

    public static PolicyTerms parse(String idv, String manufactureYear, String addon) {
        return new PolicyTerms(parseIdv(idv), parseYear(manufactureYear), parseZeroDepreciation(addon));
    }

    /** Accepts plain digits, thousands commas, decimals and an "Rs." prefix. */
    private static BigDecimal parseIdv(String value) {
        String cleaned = value == null ? "" : value.trim().replaceFirst("(?i)^Rs\\.?", "").replace(",", "").trim();
        if (!cleaned.matches("\\d+(\\.\\d+)?") || new BigDecimal(cleaned).signum() == 0) {
            throw new IllegalArgumentException("The policy has no usable IDV");
        }
        return new BigDecimal(cleaned);
    }

    private static int parseYear(String value) {
        String cleaned = value == null ? "" : value.trim();
        if (!cleaned.matches("\\d{2}|\\d{4}")) {
            throw new IllegalArgumentException("The policy has no usable year of manufacture");
        }
        int year = Integer.parseInt(cleaned);
        return cleaned.length() == 2 ? 2000 + year : year;
    }

    private static boolean parseZeroDepreciation(String addon) {
        return addon != null && Arrays.stream(addon.toUpperCase(Locale.ROOT).split("[+,]"))
                .map(String::trim)
                .anyMatch(ZERO_DEP_CODES::contains);
    }
}
