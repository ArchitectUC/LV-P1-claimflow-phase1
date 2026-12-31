# Phase 2 — Week 1 Individual Progress Report

**Author:** Woohyun Cho (GitHub: [@ArchitectUC](https://github.com/ArchitectUC))
**Project:** ClaimFlow — Motor insurance claims platform (simulated client: Sahyadri General Insurance Company Limited)
**Repo:** https://github.com/ArchitectUC/LV-P1-claimflow-phase1
**Phase covered:** Phase 2 — Approvals, Payments and Fraud Rules (4 weeks)
**Week covered:** Phase 2 Week 1 — Understand Brief and Set Up (23–30 Dec)

---

## 1. My contribution this week

| Deliverable | Evidence | What I did |
|-------------|----------|------------|
| **Task 2 — v2.0.0 branch, Flyway migration folder, Docker Compose** | branch + tag on remote, `docker compose ps`, boot log | Created the **`v1.0.0` tag** freezing the Phase 1 end state (rollback / reviewer reference point), then the **`v2.0.0` integration branch** for Phase 2 and pushed it to the team repository. Verified the existing Flyway migration folder (`backend/src/main/resources/db/migration`, V1–V9) and brought up Docker Compose locally — PostgreSQL, Redis and RabbitMQ all `healthy`. Booted the backend against the local PostgreSQL: Flyway validated 9 migrations, applied V8/V9, `Started ClaimFlowApplication`. |
| **Task 4 — Design update: maker-checker rules + reserve ledger tables** | [PR #20](https://github.com/ArchitectUC/LV-P1-claimflow-phase1/pull/20) (base `v2.0.0`) | Authored `docs/phase2-design-update.md` as the day-3 sign-off draft: maker-checker approval rules (approver ≠ assessor, authority tiers ≤₹50k / ≤₹2L / >₹2L, audit rows, enforcement inside the ASSESSED gates) and the append-only reserve ledger (`claim_reserve`, `reserve_movement`, `payment`) with one open question under each heading. Processed the sign-off review: applied reviewer decisions — `company_id` on all money tables for multi-tenant isolation, UNIQUE on `payment.reference_no`, senior officer as a **role** (SENIOR_OFFICER / BRANCH_MANAGER) for Spring Security enforcement, **auto-release** of leftover reserve on CLOSED with a RELEASE movement. |

### Branching model decision (architectural note)

Chose **branch-per-release versioning** over a separate Phase 2 repository:
`v1.0.0` tag freezes Phase 1; `v2.0.0` is the integration branch — feature
branches fork off it and merge back into it; `main` stays stable until phase
end. This preserves one continuous commit history across both phases and keeps
the existing CI, Docker and Render wiring untouched.

### Team context (for reviewer orientation — not my work)

- **Task 1** — acceptance checklist of every Release 2.0 acceptance point — Palak Pandey
- **Task 3** — splitting the five owned areas (approvals, turnaround clocks, rules engine, surveyor assignment, payments and reserves) — team conversation

---

## 2. Setup steps (how a reviewer runs the project)

Prerequisites: Git, Docker Desktop, JDK 21, Node.js 20+.

```bash
git clone https://github.com/ArchitectUC/LV-P1-claimflow-phase1.git
cd LV-P1-claimflow-phase1
git switch v2.0.0           # Phase 2 integration branch
docker compose up -d        # PostgreSQL, Redis, RabbitMQ — all healthy
cd backend
./mvnw spring-boot:run      # Flyway validates/applies V1–V9 against local PostgreSQL
                            # log shows "Started ClaimFlowApplication"
```

## 3. Task requirements → evidence mapping

### Task 2

| "Done when" | Evidence |
|---|---|
| Git branch v2.0.0 exists on the team repository and is pushed to the remote | Branch visible on GitHub (`refs/heads/v2.0.0`); `v1.0.0` tag pushed alongside |
| Running `docker compose up` starts PostgreSQL, Redis and RabbitMQ with no errors | `docker compose ps` — all three services `healthy` (screenshot in evidence folder) |
| The Flyway migration folder exists in the project and the app starts against the local PostgreSQL | `backend/src/main/resources/db/migration` (V1–V9); boot log: Flyway validated 9 migrations, Hikari connected to `jdbc:postgresql://localhost:5432/claimflow`, `Started ClaimFlowApplication` (screenshot in evidence folder) |

### Task 4

| "Done when" | Evidence |
|---|---|
| A design document covers maker-checker rules and the reserve ledger tables | `docs/phase2-design-update.md` on [PR #20](https://github.com/ArchitectUC/LV-P1-claimflow-phase1/pull/20) — both sections present, one question under each heading per the task's "start here" |
| The design is sent to the mentor or client for review by day 3 | PR link sent for review ahead of the day-3 sign-off deadline (30 Dec); team review already received and applied |
| Written approval or comments from the mentor are recorded in the team workspace | Review comments recorded in the PR thread; decisions applied in commit `6b63db2` (company_id isolation, UNIQUE reference_no, SENIOR_OFFICER role, auto-release on CLOSED) |

## 4. Demo / evidence

### Recorded work process (video)

- **Phase 2 Week 1 — Tasks 2 and 4 (manual terminal process):** https://youtu.be/PS9xsGDSUU0

### Terminal evidence

- `docker compose ps` — postgres / redis / rabbitmq all `(healthy)`
- Backend boot log — `Successfully validated 9 migrations`, `Migrating schema "public" to version 8/9`, `Started ClaimFlowApplication in 2.82 seconds`
- GitHub branches page — `v2.0.0` branch and `v1.0.0` tag on the remote

---

## 5. What I learned

- **Tags are the rollback point, branches are the work.** Freezing Phase 1 as the `v1.0.0` tag means reviewers (or a rollback) can always reach the exact end-of-phase state, while `v2.0.0` carries the new work — release management as a deliberate decision, not an accident of merging.
- **Versioning in one repo beats copying into a new one.** A separate phase-2 repository would have severed the commit history and orphaned all the CI/Docker/Render wiring. Branches and tags exist precisely for this.
- **Sign-off is a loop, not a document.** The draft went up as a PR, the reviewer commented line-by-line, the decisions went back into the same branch — the PR thread itself is the recorded agreement. Writing the open questions as `[OPEN]` markers turned out to be the right call: they directed the review exactly where decisions were needed.
- **Money tables inherit the platform's invariants.** Multi-tenant isolation isn't optional decoration — `company_id` on every new table is the same rule Phase 1 enforced in the security layer, now applied at the schema level. Design documents are where those invariants get asserted before anyone writes a migration.
- **Design first is what makes money code safe.** Approvals, reserves and payments are the worst place to improvise; agreeing tables and rules on paper first means implementation in the coming weeks is transcription, not invention.

---

## 6. Known gaps / next steps

- **Mentor/client review of PR #20 is in flight** — team review applied; mentor comments will be recorded the same way when they arrive.
- **Migration numbering continues at V10+** — the reserve/payment tables in the design doc are blueprint only; the Flyway migration is week 2+ work.
- **Render staging still tracks `main`** — open team question whether staging should follow `v2.0.0` once Phase 2 features are demo-worthy; `main` intentionally stays at the Phase 1 state until phase end.
- **Owned areas to be confirmed** — I expect to take approvals and/or surveyor assignment, since both build directly on the stage machine and session-user security work from Phase 1.
