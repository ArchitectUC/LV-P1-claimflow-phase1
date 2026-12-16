# Week 3 — Individual Progress Report

**Author:** Woohyun Cho (GitHub: [@ArchitectUC](https://github.com/ArchitectUC))
**Project:** ClaimFlow — Motor insurance claims platform (simulated client: Sahyadri General Insurance Company Limited)
**Repo:** https://github.com/ArchitectUC/LV-P1-claimflow-phase1
**Week covered:** Week 3 (8–14 Dec)

---

## 1. My contribution this week

| Deliverable | PR | What I did |
|-------------|-----|------------|
| **Task 4 — Spring Security + company isolation** | [#9](https://github.com/ArchitectUC/LV-P1-claimflow-phase1/pull/9) | Added `spring-boot-starter-security` and `spring-security-test`. Wrote `SessionTokenFilter` (validates the Bearer token against the Redis session and puts the caller in the security context) and `SecurityConfig` (login + health endpoints stay public; every other `/api` endpoint requires a session — 401 otherwise). Added `GET /api/claims/{claimId}` with a company-scoped repository lookup so a valid user gets **404 for another company's claim** (existence is not leaked). Refactored `AuthService.resolveCompanyId` into `resolveSession`, returning a `SessionUser(userId, companyId)` record. Added `CompanyIsolationTest` (5 cases) proving cross-tenant reads are impossible. |
| **Task 3 — Server-enforced stage sequence** | [#10](https://github.com/ArchitectUC/LV-P1-claimflow-phase1/pull/10) | Wrote the full stage list and the 10 allowed moves from the BRD in `docs/stage-sequence.md`. Implemented the rules in `ClaimStage`/`ClaimStageService` and the endpoint `POST /api/claims/{claimId}/stage`: disallowed moves return **HTTP 409** and the stage is unchanged; accepted moves return 200 and insert a `stage_history` row with the acting **user id and timestamp** (the reason the session had to carry `userId`, not just `companyId`). Added `ClaimStageServiceTest` + `ClaimStageControllerTest` (9 cases). |

Both merged into `main` — CI green on all runs (backend tests + frontend lint/build). Backend test count went from 42 to **51**.

### Team context (for reviewer orientation — not my work)

- **PR #8** — policy cover validation for claim registration (`ClaimRegistrationService`, Task 1) — Palak Pandey
- **PR #7** — loader idempotency check — merged earlier in the week
- My security + session changes are the foundation teammates now build on: Palak's Task 2 (claim numbering) will use `resolveSession` to identify the registering user's branch.

---

## 2. Setup steps (how a reviewer runs the project)

Same as Week 2 — prerequisites: Git, Docker Desktop, JDK 21, Node.js 20+.

```bash
git clone https://github.com/ArchitectUC/LV-P1-claimflow-phase1.git
cd LV-P1-claimflow-phase1

# 1. Start infrastructure (PostgreSQL, Redis, RabbitMQ)
docker compose up -d

# 2. Run the backend
cd backend
./mvnw spring-boot:run

# 3. Run the tests (no infrastructure needed — repos and session store are mocked)
./mvnw test        # Tests run: 51, Failures: 0, Errors: 0
```

Quick manual check of the security layer:

```bash
curl -i http://localhost:8080/api/health     # 200 — public
curl -i http://localhost:8080/api/claims     # 401 — requires a Bearer token
```

---

## 3. Task requirements → evidence mapping

### Task 4 — company isolation

| "Done when" | Evidence |
|---|---|
| Spring Security checks added | `SecurityConfig` + `SessionTokenFilter`; all `/api` endpoints require a session except login/health |
| Automated test: user of one company cannot read another company's claims | `CompanyIsolationTest` — company A gets 404 on company B's claim; A's list never contains B's claims; B reads its own claim; invalid token → 401 |

### Task 3 — stage sequence

| "Done when" | Evidence |
|---|---|
| Allowed stage move accepted, returns success | `ClaimStageServiceTest`/`ClaimStageControllerTest` — all 10 BRD moves return 200 and update `current_stage` |
| Disallowed move returns error, stage unchanged | 409 responses verified in tests and end-to-end (stage stayed `REGISTERED` after a `REGISTERED → SETTLED` attempt) |
| Each accepted move has a stage_history row with user id and time | `stage_history` rows written with `changed_by_user_id` + timestamp; verified in test and E2E against real Postgres |

---

## 4. Demo / evidence

### Recorded work process (video)

- **Task 3 — stage sequence:** https://youtu.be/LZbPVn9QYfg
- **Task 4 — Spring Security + company isolation:** https://youtu.be/GNjcfi3Us0A

### Test evidence

`./mvnw test` — **Tests run: 51, Failures: 0, Errors: 0, Skipped: 0, BUILD SUCCESS** (shown in both videos). CI green on PRs #9 and #10 and on `main` after merge.

---

## 5. What I learned

- **Spring Security is configuration, not business logic** — most of the work was declarative: a `SecurityFilterChain` rule book plus one filter. This is the same mindset as infrastructure-as-code: declare the rules once, the framework enforces them everywhere.
- **Security should fail closed and stay quiet** — returning 404 (not 403) for another company's claim avoids leaking that the claim exists at all.
- **Ordering matters for testability** — keeping tenant checks in the repository method name (`findByClaimIdAndCompanyId`) makes isolation impossible to bypass accidentally, and mocking the session store keeps the security tests fast with no database.
- **A shared session abstraction pays off** — `resolveSession` returning `SessionUser(userId, companyId)` was needed by Task 3 (record the actor) and is now reused by teammates' Task 1/2 work — one small refactor removed duplicated token parsing.
- **CI caught the real boundary** — the failed run on PR #10 was a transient Maven download error (runner couldn't fetch Maven), not a test failure; distinguishable by the 9-second runtime vs. the real 37s test runs.

---

## 6. Known gaps / next steps

- **Sequence only, not full workflow rules** — the BRD's extra conditions (mandatory reasons for some transitions, the 30-day reopen limit, document/approval prerequisites) are documented in `docs/stage-sequence.md` but not enforced yet.
- **Task 2 (claim numbering) is teammate work in progress** — its "20 parallel registrations" test will need a real Postgres in CI (Testcontainers or a service container in `ci.yml` — offered to own that change).
- **No users seeded locally** — login flows are covered by mocked-session tests; a seed-data script for local dev would help manual demos.
- **Deprecation warnings in CI** — `actions/checkout@v4` and `setup-java@v4` run on deprecated Node.js 20; worth bumping to v5 versions in a housekeeping PR.
