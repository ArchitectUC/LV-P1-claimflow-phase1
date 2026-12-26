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

---

## 3. Payable Amount Calculation

### BRD Reference
- Section 7.7 – Rules R21 to R25
- Section 11 – Rules 1 to 5
- Annexure A.3 (money is calculated on the server, never as floating point)

### Calculation Rules

1. The estimate is entered line by line. A line is a **part**, **labour** or **painting**. A part line has a material and a claimed amount.
2. **Parts** are reduced by depreciation according to material:

   | Material | Depreciation |
   |---|---|
   | Rubber, nylon, plastic, battery | 50% |
   | Fibre | 30% |
   | Glass | 0% |
   | Metal | by vehicle age (below) |

3. **Metal** depreciation by vehicle age. Age runs from 1 January of the year of manufacture to the date of loss.

   | Age up to and including | 6 months | 1 year | 2 years | 3 years | 4 years | 5 years | 10 years | above 10 years |
   |---|---|---|---|---|---|---|---|---|
   | Depreciation | 0% | 5% | 10% | 15% | 25% | 35% | 40% | 50% |

4. **Labour** is not depreciated.
5. **Painting**: 25% of the painting bill is treated as material and depreciated by 50%. The other 75% is not depreciated. The line therefore pays 87.5% of the bill.
6. **Zero-depreciation add-on** (ZD, NIL DEP, ZERO DEP): parts and painting are not depreciated.
7. The **payable amount of a line** is its claimed amount less its depreciation. Excess is not split across lines.
8. **Excess** is deducted **once** from the sum of the line amounts. It is compulsory excess plus voluntary excess. Compulsory excess is Rs. 1,000 for a car up to and including 1500 cc, Rs. 2,000 for a car above 1500 cc and Rs. 100 for a two-wheeler. If the excess is larger than the sum of the lines, the amount payable is zero.
9. **Stop rules.** The claim is stopped and flagged, and no amount is payable, if either:
   - the total claimed (all lines, before depreciation) is more than 75% of the IDV; or
   - the amount payable is more than the IDV.

   The payout is **not** trimmed down to the IDV. R24 says such a claim is stopped. Because the amount payable can never exceed the total claimed, any claim above the IDV is also above the 75% limit.
10. The IDV, year of manufacture and add-ons are read from the imported policy, never from the request.

### Rounding Rule

**Round once, at the very end.** Line amounts, their sum and the excess deduction are kept exact, with no rounding. The final amount payable is then rounded to the nearest whole rupee, with half a rupee rounded up (`BigDecimal`, `RoundingMode.HALF_UP`). For example, 100.49 becomes 100 and 100.50 becomes 101.

A line amount can therefore show paise, and the lines can add up to slightly more or less than the rounded total plus excess. The difference is under one rupee.

### Hand Calculations for Review

The figures are invented; no client policy data is used.

#### Case 1 – The client's sample survey sheet

Car of 1500 cc or less, made 2024, loss on 10 Dec 2026 (age 2 years 11 months, so metal is 15%). IDV 4,12,000. No add-on, no voluntary excess. The lines are those on the sample sheet in `SGI_document_formats.pdf`.

| Line | Type | Claimed | Working | Payable |
|---|---|---|---|---|
| Front bumper | Plastic | 6,400.00 | 6,400 − 50% (3,200) | 3,200.00 |
| Bonnet | Metal | 11,800.00 | 11,800 − 15% (1,770) | 10,030.00 |
| Windscreen | Glass | 7,250.00 | no depreciation | 7,250.00 |
| Labour | Labour | 4,500.00 | no depreciation | 4,500.00 |
| **Total** | | **29,950.00** | | **24,980.00** |

- 75% of IDV = 3,09,000. Claimed 29,950 is within it.
- 24,980 − 1,000 = 23,980.00
- **Amount payable: Rs. 23,980** (same as the client's sample approval note)

#### Case 2 – Every depreciation type, and the rounding rule

Car above 1500 cc, made 2022, loss on 15 Nov 2026 (age 4 years 10 months, so metal is 35%). IDV 6,50,000. Voluntary excess 500.

| Line | Type | Claimed | Working | Payable |
|---|---|---|---|---|
| Rear bumper | Plastic | 3,333.00 | × 50% | 1,666.50 |
| Door seal | Rubber | 845.00 | × 50% | 422.50 |
| Rear door | Metal | 12,450.00 | × 65% | 8,092.50 |
| Spoiler | Fibre | 2,775.00 | × 70% | 1,942.50 |
| Painting | Painting | 3,010.00 | 25% = 752.50 material, less 50% (376.25) | 2,633.75 |
| Labour | Labour | 3,200.00 | no depreciation | 3,200.00 |
| **Total** | | **25,613.00** | | **17,957.75** |

- 75% of IDV = 4,87,500. Claimed 25,613 is within it.
- Excess = 2,000 + 500 = 2,500
- 17,957.75 − 2,500 = 15,457.75
- **Amount payable: Rs. 15,458**
- Check on the rule: rounding each line first would give 17,960 − 2,500 = 15,460, which is Rs. 2 too high.

#### Case 3 – Above the IDV

Two-wheeler, made 2015, loss on 20 Oct 2026 (age above 10 years, so metal is 50%). IDV 22,800. No voluntary excess.

| Line | Type | Claimed | Working | Payable |
|---|---|---|---|---|
| Frame | Metal | 18,000.00 | × 50% | 9,000.00 |
| Headlamp glass | Glass | 6,500.00 | no depreciation | 6,500.00 |
| Labour | Labour | 9,000.00 | no depreciation | 9,000.00 |
| **Total** | | **33,500.00** | | **24,500.00** |

- 24,500 − 100 = 24,400
- 24,400 is more than the IDV of 22,800.
- 75% of IDV = 17,100, and claimed 33,500 is more than that.
- **Claim stopped, both flags raised. No amount is payable.**

### Implementation Decision

- `ClaimCalculator` holds all the rules and has no database or web code.
- `POST /api/claims/{claimId}/assessment/calculate` runs it for a claim in `INSPECTED` or `ASSESSED`. The claim must belong to the caller's company, otherwise the answer is 404.
- The endpoint calculates and returns the result. It does not save it.

### Assumptions and Open Points (to confirm with the client)

| Point | What the code does now |
|---|---|
| Age on a band boundary (BRD 11.1 says "up to") | The boundary date belongs to the lower band: a 2024 vehicle with a loss on 1 Jan 2026 is "up to 2 years". |
| Stop or cap above IDV | Stops (R24). |
| "Repair exceeds 75 per cent of IDV" | Repair means the total claimed before depreciation. Exactly 75% is allowed. |
| Engine capacity (open point 5) | Entered with the assessment. |
| Voluntary excess (open point 3) | Entered with the assessment; zero if left out. |
| Painting split when the bill does show it (open point 2) | Always 25% material. |
| Two zero-depreciation claims a year (open point 4) | **Limit not enforced.** The result carries the warning `ZERO_DEPRECIATION_LIMIT_NOT_CHECKED`. |
| Two-digit year of manufacture in the policy file | Read as 20xx. |
