# ClaimFlow Phase 1 — Open Client Questions (`LV/DEL/BRD/2026-131`)

## 1. Branch & Policy CSV Data (`SGI_MOTOR_POLICIES_18NOV.csv`)
- **Linked Section:** Section 2 — Branch (`2.2 Branch Data Model & Ingestion Normalization`)
- **Contact / Owner:** Hemant Gokhale (`[Open Client Question]`)
- **Question:** What is the exact canonical branch mapping for any unmapped branch aliases, and how should duplicate `POL_NO` rows with differing policy dates in `SGI_MOTOR_POLICIES_18NOV.csv` be handled prior to production CSV load?

## 2. Repair Bill Reconciliation vs. Initial Assessment
- **Linked Section:** Section 5 — Stage Sequence (`5.2 Stage-by-Stage Transition Rules & Gates`)
- **Contact / Owner:** `[Open - VS]`
- **Question:** What is the reconciliation workflow when the final garage repair bill differs from the initial surveyor assessment?

## 3. Unsplit Painting Bill Material / Labour Split
- **Linked Section:** Section 5 — Stage Sequence (`5.2 Stage-by-Stage Transition Rules & Gates` — `INSPECTED -> ASSESSED`)
- **Contact / Owner:** `[Open - VS]`
- **Question:** Can you confirm the default 25% material / 75% labour split for unsplit painting bills?

## 4. Voluntary Excess & Zero-Depreciation Claim Cap
- **Linked Section:** Section 5 — Stage Sequence (`5.2 Stage-by-Stage Transition Rules & Gates` — `INSPECTED -> ASSESSED`)
- **Contact / Owner:** `[Open - SB, HG]`
- **Question:** Which source field indicates voluntary excess, and what is the exact counting rule for the 2-claims-per-year Zero-Depreciation cap?

## 5. Engine Capacity (cc) for Compulsory Excess
- **Linked Section:** Section 5 — Stage Sequence (`5.2 Stage-by-Stage Transition Rules & Gates` — `INSPECTED -> ASSESSED`)
- **Contact / Owner:** `[Open - AK]`
- **Question:** Which field or source provides vehicle engine capacity (cc) to determine the ₹1,000 vs. ₹2,000 private car compulsory excess?
