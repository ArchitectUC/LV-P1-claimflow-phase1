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
---

## 2. Concurrency-Safe Claim Number Generation

### BRD Reference
- Section 7.3 - Requirement R9

### Business Rule

Claim numbers must be generated sequentially for each branch and financial year. They must be unique and have no gaps, even when multiple users register claims simultaneously.

### Claim Number Format

The claim number follows this format:

`{BRANCH_CODE}-{FY_START_YEAR}-{SEQUENCE}`

Examples:
- `MUM-2025-0001`
- `MUM-2025-0002`

The sequence is four-digit zero-padded and grows naturally beyond 9999.

The Indian financial year runs from 1 April to 31 March. The financial year is determined using the claim registration date in the Asia/Kolkata time zone, not the date of loss.

Examples:
- 20 March 2026 belongs to FY 2025-26.
- 5 April 2026 belongs to FY 2026-27.

### Implementation Decision

A dedicated PostgreSQL counter table, `claim_number_counter`, maintains the last allocated sequence number for each branch and financial year.

The table contains:
- `branch_id`
- `company_id`
- `financial_year_start`
- `last_number`
- `created_at`
- `updated_at`

The primary key `(branch_id, financial_year_start)` ensures one counter per branch and financial year.

### Concurrency Strategy

Claim number allocation uses PostgreSQL row-level locking within the claim registration transaction.

1. Insert a counter row if one does not already exist.
2. Lock the relevant counter row using `SELECT ... FOR UPDATE`.
3. Increment the counter.
4. Generate the formatted claim number.
5. Save the claim and its initial stage history in the same transaction.
6. Commit the transaction.

If registration fails, the transaction rolls back the counter increment as well. This prevents failed registrations from consuming sequence numbers.

Concurrent registrations for the same branch and financial year are serialized through the counter-row lock. Different branches and financial years use independent counters.

### Validation Scenarios

1. Claim numbers follow the required format.
2. New branch and financial year counters start at `0001`.
3. Different branches maintain independent sequences.
4. Different financial years maintain independent sequences.
5. Twenty concurrent registrations for the same branch and financial year generate unique, consecutive numbers.
6. A failed claim registration does not consume a sequence number.
