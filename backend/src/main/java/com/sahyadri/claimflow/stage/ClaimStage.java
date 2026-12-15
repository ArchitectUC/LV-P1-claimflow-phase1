package com.sahyadri.claimflow.stage;

import java.util.Set;

/** Claim lifecycle stages in order, from the design document (section 5.1). */
public enum ClaimStage {
    REGISTERED,
    SURVEY_ASSIGNED,
    INSPECTED,
    ASSESSED,
    APPROVED,
    REPAIRED,
    SETTLED,
    CLOSED,
    CANCELLED,
    REJECTED,
    REOPENED;

    /** One line per allowed move. Anything not listed here is refused. */
    public Set<ClaimStage> allowedNext() {
        return switch (this) {
            case REGISTERED -> Set.of(SURVEY_ASSIGNED, CANCELLED);
            case SURVEY_ASSIGNED -> Set.of(INSPECTED);
            case INSPECTED -> Set.of(ASSESSED);
            case ASSESSED -> Set.of(APPROVED, REJECTED);
            case APPROVED -> Set.of(REPAIRED);
            case REPAIRED -> Set.of(SETTLED);
            case SETTLED -> Set.of(CLOSED);
            case CLOSED -> Set.of(REOPENED);
            case CANCELLED, REJECTED, REOPENED -> Set.of();
        };
    }

    public boolean canMoveTo(ClaimStage next) {
        return allowedNext().contains(next);
    }
}
