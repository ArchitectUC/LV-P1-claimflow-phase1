package com.sahyadri.claimflow.calculation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class PolicyTermsTest {

    @Test
    void readsTheMessyFormatsInThePolicyFile() {
        PolicyTerms terms = PolicyTerms.parse("Rs. 4,12,000", "24", "RSA+NIL DEP");

        assertEquals(new BigDecimal("412000"), terms.idv());
        assertEquals(2024, terms.manufactureYear());
        assertTrue(terms.zeroDepreciation());
        assertTrue(PolicyTerms.parse("738500.00", "2022", "ZERO DEP, ENG").zeroDepreciation());
        assertFalse(PolicyTerms.parse("738500", "2022", "RSA,ENG").zeroDepreciation());
        assertFalse(PolicyTerms.parse("738500", "2022", null).zeroDepreciation());
    }

    @Test
    void refusesAMissingOrZeroIdv() {
        assertThrows(IllegalArgumentException.class, () -> PolicyTerms.parse("", "2022", null));
        assertThrows(IllegalArgumentException.class, () -> PolicyTerms.parse("0", "2022", null));
    }
}
