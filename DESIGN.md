# ClaimFlow – Phase 1 Design Document

## 1. Policy Cover Validation During Claim Registration

### BRD Reference
- Section 7.3 – Rule R8
- Section 11 – Rule 6

### Business Rule

A policy must be in force on the date of loss for a claim to be registered; the policy coverage period is inclusive of both the start date (00:00) and the end date (23:59).

### Implementation Decision

The system compares the claim's `date_of_loss` with the policy's coverage start date and coverage end date.

- If the date of loss falls within the coverage period, claim registration is allowed.
- If the date of loss falls before the start date or after the end date, claim registration is rejected with an appropriate error.
- Both the start date and end date are included in the coverage period.

### Test Coverage

1. Claim registration succeeds when the date of loss is within the policy coverage period.
2. Claim registration is rejected when the date of loss falls outside the policy coverage period.