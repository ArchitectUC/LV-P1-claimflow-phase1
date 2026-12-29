# Phase 2 design update — approvals, reserves, payments

Status: DRAFT for day-3 sign-off. Open questions are marked [OPEN].

## 1. Maker-checker (approvals)

A claim can never be approved by the person who assessed it.
`approver.userId != claim.assessedByUserId` is enforced in the approval service —
the same 404/409 contract as the stage machine.

Authority tiers on net payable (from the BRD):

| Net payable          | Approver                    |
|----------------------|-----------------------------|
| ≤ ₹50,000            | Claims Officer              |
| ₹50,001 – ₹200,000   | Branch Manager / senior     |
| > ₹200,000           | Head office                 |

- Every approval/rejection writes an audit row: who, when, decision, reason —
  same pattern as `stage_history`.
- Rejection requires a mandatory reason.
- These checks run as preconditions inside ASSESSED→APPROVED / ASSESSED→REJECTED,
  alongside the existing document gate and IDV gate.

Decided (sign-off review): senior officer is a **role in the role table**
(SENIOR_OFFICER / BRANCH_MANAGER) — cleaner to enforce in Spring Security than a
per-branch designation.

## 2. Reserve ledger

Money is never updated in place — the ledger is append-only, like an accounting
journal. Current reserve = the sum of its movements.

Tables (for the migration author):

- `claim_reserve` — one row per claim: company_id, reserve amount set at
  assessment time, status (OPEN / PART_PAID / SETTLED / RELEASED)
- `reserve_movement` — append-only: company_id, direction (SET / RELEASE /
  PAYMENT / ADJUSTMENT), signed amount, reason, created_by_user_id, created_at
- `payment` — external settlement reference (finance pays outside the system):
  company_id, reference no (UNIQUE), amount, paid_at, recorded_by

Rules:

1. Setting the reserve = first movement (SET, positive).
2. Payments reduce the reserve (PAYMENT, negative) — never below zero.
3. Releasing the rest on settlement closes it (RELEASE).
4. Nothing is ever deleted or updated — corrections are new movements
   (ADJUSTMENT) with a reason.

Decided (sign-off review): **auto-release on CLOSED** — a RELEASE movement is
logged automatically, which prevents stale reserves. Manual ADJUSTMENT entries
remain possible when needed.