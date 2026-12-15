package com.sahyadri.claimflow.stage;

import static com.sahyadri.claimflow.stage.ClaimStage.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

class ClaimStageTest {

    @Test
    void happyPathMovesOneStageAtATime() {
        List<ClaimStage> path = List.of(
                REGISTERED, SURVEY_ASSIGNED, INSPECTED, ASSESSED, APPROVED, REPAIRED, SETTLED, CLOSED);
        for (int i = 0; i < path.size() - 1; i++) {
            assertTrue(path.get(i).canMoveTo(path.get(i + 1)), path.get(i) + " -> " + path.get(i + 1));
        }
    }

    @Test
    void exceptionMovesAreAllowed() {
        assertTrue(REGISTERED.canMoveTo(CANCELLED));
        assertTrue(ASSESSED.canMoveTo(REJECTED));
        assertTrue(CLOSED.canMoveTo(REOPENED));
    }

    @Test
    void skippingBackwardsAndSameStageAreRefused() {
        assertFalse(REGISTERED.canMoveTo(INSPECTED));
        assertFalse(REGISTERED.canMoveTo(APPROVED));
        assertFalse(ASSESSED.canMoveTo(INSPECTED));
        assertFalse(INSPECTED.canMoveTo(INSPECTED));
        assertFalse(INSPECTED.canMoveTo(CANCELLED));
    }

    @Test
    void exactlyTenMovesAreAllowedInTotal() {
        int allowed = 0;
        for (ClaimStage from : ClaimStage.values()) {
            allowed += from.allowedNext().size();
        }
        assertEquals(10, allowed);
    }
}
