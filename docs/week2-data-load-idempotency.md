# Week 2 — Data Load: Idempotency, Load Results & Row-Count Reconciliation

## 1. Purpose

The Week 2 loader must (a) load the client policy file into PostgreSQL,
(b) account for **every** input row as `LOADED`, `LOADED_WITH_CORRECTION`, or
`SKIPPED`, and (c) be safely re-runnable: a second run of the same file
creates no duplicates and does not fail.

## 2. Input

- File: `C:\Users\ABHIRAM\claimflow-data\SGI_MOTOR_POLICIES_18NOV.csv`
  (22,132 data rows excluding header; 13 columns).
- Parsed with Apache Commons CSV. ~5,659 quoted fields contain commas
  (e.g. `IDV`, `ADDON`), so the file is **never** parsed with `split(",")`.
- Columns (header order): `POL_NO, INSURED, MOBILE, REG_NO, MAKE_MODEL,
  MFG_YR, IDV, COVER, START_DT, END_DT, BRANCH, NCB, ADDON`.
- Expected rows (`claimflow.loader.expected-rows`): 22,132. A mismatch logs
  `ROW COUNT DISCREPANCY` with expected/found/difference.

## 3. STRICT PII RULE

`INSURED`, `MOBILE`, and `REG_NO` are PII.

- Never commit raw CSV/report files or PII values to Git, tests, logs,
  exceptions, or seed scripts.
- Reports and logs contain only: input line number, status, reason codes,
  row-content hash, and IST timestamps — **no field values**.
- PII is stored only in the `imported_policy` table (bound as JDBC
  parameters, never interpolated into SQL text or log messages).

## 4. Storage (Flyway `V7__imported_policy.sql`)

Table `imported_policy` holds one row per distinct input row: the 13
extracted values (trimmed, keys normalized to upper-case; no business
normalization yet), `row_content_hash`, and `loaded_at`
(`Asia/Kolkata`, `TIMESTAMPTZ`).

`row_content_hash` is a `UNIQUE` SHA-256 hex digest over the 13 extracted
values in header order, joined with U+001F (unit separator) so field values
cannot collide across boundaries.

## 5. Idempotency rule

Duplicate identity is **whole-row content**, not `POL_NO`:

- Inserts use `ON CONFLICT (row_content_hash) DO NOTHING`, so an existing
  row is skipped silently — never an error, never a duplicate.
- Within one file, an exact repeat of an earlier row is `SKIPPED` with
  reason `DUPLICATE_OF_EARLIER_ROW`.
- The same `POL_NO` with different values (e.g. a different policy period)
  has a different hash and is loaded as a separate row. This preserves the
  536 repeat-`POL_NO` periods noted in `docs/client-data-schema.txt` pending
  the open client decision (`docs/OPEN_QUESTIONS.md` §1).
- A row already in the database from a previous run is `SKIPPED` with
  reason `ALREADY_LOADED`.

## 6. Per-row outcomes

| Status | Meaning | Reason codes |
| :--- | :--- | :--- |
| `LOADED` | Row inserted this run | — |
| `LOADED_WITH_CORRECTION` | Row inserted after a correction (normalization not implemented yet; reserved) | — |
| `SKIPPED` | Row not inserted | `EMPTY_ROW`, `DUPLICATE_OF_EARLIER_ROW`, `ALREADY_LOADED` |

- `EMPTY_ROW`: every field blank. Counted in the total, never inserted.
- Blank lines (no commas) are not data rows: counted separately as
  `blankLines`, excluded from the total, and absent from the report.
- Malformed rows (field count ≠ header) fail the whole load with line
  numbers only — no field values in the exception.

## 7. Row-count reconciliation (invariant)

Every run asserts, and fails loudly if violated:

```
loadedRows + loadedWithCorrectionRows + skippedRows == totalInputRows
loadedRows == totalInputRows - skippedRows        (when corrections = 0)
```

The loader logs `Total data rows`, `Loaded rows`, `Loaded with correction
rows`, `Skipped rows`, and `Rows with every field empty` for each run, and
the runner repeats the totals. `expected-rows` is checked against
`totalInputRows` (warning only, with difference).

## 8. Report file

Written by `ClientDataReportWriter` to `claimflow.loader.report-file`
(outside the Git repo). Columns:

```
input_line,status,loaded_at,row_content_hash,reasons
```

- `input_line`: 1-based source line (header = 1).
- `loaded_at`: `Asia/Kolkata` (`+05:30`), e.g. `2026-12-11T11:30:54+05:30`.
- `reasons`: `;`-joined reason codes (empty for `LOADED`).
- Reports live outside Git: `...\claimflow-data\load1.csv` (first run) and
  `...\claimflow-data\load2.csv` (second run).

## 9. Timezone

Application default zone is `Asia/Kolkata` (`ClaimFlowApplication` static
block + `hibernate.jdbc.time_zone`), `loaded_at` defaults use
`AT TIME ZONE 'Asia/Kolkata'`, and report timestamps are formatted in IST.

## 10. Profiles

| Profile | Config | Database | Use |
| :--- | :--- | :--- | :--- |
| `loader` | `application-loader.yml` | Yes (Flyway V1–V7) | Real load + report |
| `loader-check` | `application-loader-check.yml` | No | Read-only counting check |

Both run headless (no web server). `AuthService`/`AuthAndClaimsController`
are excluded in loader modes (`@Profile("!loader & !loader-check")`) so the
loader never requires Redis/RabbitMQ.

## 11. Verification (observed, local PostgreSQL, throwaway DB — dropped after)

| Run | total | LOADED | SKIPPED | DB rows |
| :--- | :--- | :--- | :--- | :--- |
| Load 1 (clean DB) → `load1.csv` | 22,132 | 21,876 | 256 (`DUPLICATE_OF_EARLIER_ROW`) | 21,876 |
| Load 2 (same DB) → `load2.csv` | 22,132 | 0 | 22,132 (`21,876` `ALREADY_LOADED` + `256` `DUPLICATE_OF_EARLIER_ROW`) | 21,876 (unchanged) |

Both runs reconcile: `21,876 == 22,132 − 256` (Load 1) and
`0 == 22,132 − 22,132` (Load 2). Schema notes record 256 surplus exact-copy
rows, matching the 256 duplicates found. Report files (`load1.csv`,
`load2.csv`) have 22,133 lines each (header + 22,132 data rows).

PostgreSQL verification against `claimflow.public.imported_policy`
(migration `V7__imported_policy.sql`): after Load 1 and Load 2, the table
contains exactly `21,876` rows with `21,876` distinct `row_content_hash`
values (confirmed via `COUNT(*)` and `COUNT(DISTINCT row_content_hash)`),
proving idempotency — no new rows inserted on the second run and no
unique-constraint violation.

PII hygiene: raw CSV and generated reports (`load1.csv`, `load2.csv`) live
outside the Git repo at `C:\Users\ABHIRAM\claimflow-data\` and are excluded
by `.gitignore` (`/data/`, `SGI_MOTOR_POLICIES*.csv`). Reports contain no
raw PII columns — only `input_line`, `status`, `loaded_at`, `row_content_hash`,
and `reasons` (no `INSURED`, `MOBILE`, or `REG_NO` values).

Automated coverage: `ClientDataIdempotencyTest` (synthetic, non-PII only)
verifies reconciliation, quoted-comma handling, two-load idempotency
against an in-memory store, and that reports contain no PII and use IST.
`ClientDataLoaderRunnerTest` verifies the read-only `loader-check` profile
boots with no database/broker beans.

## 12. Open decisions (not baked into this branch)

- Duplicate `POL_NO` with different periods: keep all periods (current
  behavior) or latest-only — client decision pending.
- Normalization (`REG_NO`, dates, branch/cover aliases, `IDV`, `NCB`,
  `ADDON`) and `LOADED_WITH_CORRECTION` classification — later week.
- `"NEW"` registrations and `NEW`-registration matching at claim time.
