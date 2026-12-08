
package com.sahyadri.claimflow.loader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class ClientDataRowResultTest {

    @Test
    void createsLoadedResult() {
        var result = new ClientDataRowResult(
                1,
                ClientDataRowResult.Status.LOADED,
                Map.of("POL_NO", "TEST/001"),
                List.of()
        );

        assertEquals(1, result.rowNumber());
        assertEquals(ClientDataRowResult.Status.LOADED, result.status());
        assertEquals("TEST/001", result.values().get("POL_NO"));
        assertTrue(result.reasons().isEmpty());
    }

    @Test
    void createsCorrectedResultWithReason() {
        var result = new ClientDataRowResult(
                2,
                ClientDataRowResult.Status.LOADED_WITH_CORRECTION,
                Map.of("REG_NO", "MH12AB1234"),
                List.of("Registration number normalized")
        );

        assertEquals(
                ClientDataRowResult.Status.LOADED_WITH_CORRECTION,
                result.status()
        );
        assertEquals(1, result.reasons().size());
    }

    @Test
    void createsSkippedResult() {
        var result = new ClientDataRowResult(
                3,
                ClientDataRowResult.Status.SKIPPED,
                Map.of(),
                List.of("Invalid required field")
        );

        assertEquals(ClientDataRowResult.Status.SKIPPED, result.status());
    }

    @Test
    void rejectsInvalidRowNumber() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new ClientDataRowResult(
                        0,
                        ClientDataRowResult.Status.LOADED,
                        Map.of(),
                        List.of()
                )
        );
    }

    @Test
    void returnedCollectionsCannotBeModified() {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("POL_NO", "TEST/001");

        var result = new ClientDataRowResult(
                1,
                ClientDataRowResult.Status.LOADED,
                values,
                List.of()
        );

        values.put("POL_NO", "CHANGED");

        assertEquals("TEST/001", result.values().get("POL_NO"));

        assertThrows(
                UnsupportedOperationException.class,
                () -> result.values().put("NEW", "VALUE")
        );
    }
}
