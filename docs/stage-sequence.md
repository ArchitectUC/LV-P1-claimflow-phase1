# Claim stage sequence

Source: ClaimFlow System Design Document (LV/DEL/BRD/2026-131), section 5.1.

## Stages in order

1. REGISTERED
2. SURVEY_ASSIGNED
3. INSPECTED
4. ASSESSED
5. APPROVED
6. REPAIRED
7. SETTLED
8. CLOSED

Exception stages: CANCELLED, REJECTED, REOPENED.

## Allowed moves (10)

1. REGISTERED -> SURVEY_ASSIGNED
2. SURVEY_ASSIGNED -> INSPECTED
3. INSPECTED -> ASSESSED
4. ASSESSED -> APPROVED
5. APPROVED -> REPAIRED
6. REPAIRED -> SETTLED
7. SETTLED -> CLOSED
8. REGISTERED -> CANCELLED
9. ASSESSED -> REJECTED
10. CLOSED -> REOPENED

Every other move is refused with HTTP 409 and the claim stage does not change.

## Not enforced yet

- Mandatory reason for CANCELLED, REJECTED and REOPENED.
- REOPENED only within 30 days of closing.
- Document, IDV and approval-authority checks before APPROVED.
- What follows REOPENED (the design document does not say).
