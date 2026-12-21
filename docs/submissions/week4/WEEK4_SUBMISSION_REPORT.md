# Week 4 — Individual Progress Report

**Author:** Woohyun Cho (GitHub: [@ArchitectUC](https://github.com/ArchitectUC))
**Project:** ClaimFlow — Motor insurance claims platform (simulated client: Sahyadri General Insurance Company Limited)
**Repo:** https://github.com/ArchitectUC/LV-P1-claimflow-phase1
**Week covered:** Week 4 (15–21 Dec)

---

## 1. My contribution this week

| Deliverable | PR | What I did |
|-------------|-----|------------|
| **Task 1 — Document uploads with required-document gate** | [#13](https://github.com/ArchitectUC/LV-P1-claimflow-phase1/pull/13) | Authored `docs/document-uploads.md` (allowed types, magic bytes, 10 MB limit, required-doc list per claim type — the task's "start here"). New `documents` table via Flyway V8 plus a `claim_type` column on `claim`. Upload endpoint `POST /api/claims/{claimId}/documents` (multipart), list endpoint, and a verify endpoint. Server-side type check by **magic bytes** (JPEG/PNG/PDF signatures) — filename and client Content-Type are never trusted. Size limit enforced twice: `spring.servlet.multipart` config plus the service check. Files stored in Postgres `BYTEA` — Render's disk is ephemeral. Wired the BRD "Mandatory Document Gate" into Week 3's stage service: leaving `ASSESSED` returns **409** until the claim's required documents are uploaded *and verified*. |

Backend test count: **73** (all green), including 12 new document tests + 2 gate tests.

### Team context (for reviewer orientation — not my work)

- **PR #12** — concurrency-safe claim number generation (Task 2) — Palak Pandey
- All Week 3 work (registration validation, security, stage sequence) is merged and live on `main`; my document gate builds on the stage machine from Week 3.

---

## 2. Setup steps (how a reviewer runs the project)

Same as previous weeks — prerequisites: Git, Docker Desktop, JDK 21, Node.js 20+.

```bash
git clone https://github.com/ArchitectUC/LV-P1-claimflow-phase1.git
cd LV-P1-claimflow-phase1
docker compose up -d          # PostgreSQL, Redis, RabbitMQ
cd backend
./mvnw spring-boot:run        # Flyway applies V1–V8
./mvnw test                   # Tests run: 73, Failures: 0, Errors: 0
```

## 3. Task requirements → evidence mapping

| "Done when" | Evidence |
|---|---|
| Allowed file type under the size limit accepted | `DocumentControllerTest.allowedTypeUnderLimitIsAccepted` — JPEG upload returns 200 with detected `image/jpeg`; `DocumentServiceTest` covers PNG and PDF too |
| Wrong type or over-limit file refused | `refusesWrongTypeEvenWithFakeExtension` — a `.txt` renamed `fake.pdf` is rejected **415** (magic-byte check); `refusesFileOverTenMegabytes` / `oversizeFileIsRefused` — **413** |
| Claim cannot move forward until every required doc is uploaded | `assessedToApprovedBlockedWhenRequiredDocsMissing` — `ASSESSED→APPROVED` returns **409** with missing list; `assessedToApprovedSucceedsWhenAllRequiredDocsVerified` — proceeds once satisfied; `missingDocs*` unit tests cover the per-type computation |

## 4. Demo / evidence

### Recorded work process (video)

- **Task 1 — document uploads (manual terminal process):** https://youtu.be/0-3A9tLsUFo
- **Staging verification (Render):** https://youtu.be/0toPBJ-gTRE — final check that the deployed system is up and running: backend `/actuator/health` reporting `db`, `redis`, and `rabbit` all `UP` after the documents merge (Flyway V8 applied), the documents endpoint correctly requiring authentication, and the frontend serving `200 OK`.

### Test evidence

`./mvnw test` — **Tests run: 73, Failures: 0, Errors: 0, Skipped: 0, BUILD SUCCESS**.

---

## 5. What I learned

- **Declare the trust boundary once.** The allowed-type list is a table of magic-byte signatures — same declarative style as security rules or IaC. Checking file *content* (first bytes) instead of filename or client headers means a renamed file can't lie.
- **Two layers of the same rule beat one.** The 10 MB limit lives in `application.yml` (`spring.servlet.multipart`) so the servlet layer rejects early, and again in the service so the rule holds even if config changes — defence in depth, and the yml part is pure config.
- **Storage is an infrastructure decision.** Render's filesystem is wiped on every deploy, so uploaded files go into Postgres `BYTEA` — durable, backed up with the database, zero new services on the free tier.
- **Never serialize the bytes.** Responses return a `DocumentMeta` record — file data stays server-side, which avoids megabyte-sized base64 payloads in JSON.
- **Preconditions belong in the state machine.** Adding the document gate inside `ClaimStageService` (not the controller) means no path can skip it — same pattern as last week's stage rules.

---

## 6. Known gaps / next steps

- **No download endpoint yet** — upload, list and verify exist; `GET /documents/{id}/file` streaming is a natural follow-up.
- **Verify is self-service for now** — any authenticated user of the company can verify; the BRD's role model (Claims Officer verifies, Surveyor uploads) isn't role-enforced yet.
- **Required list covers OWN_DAMAGE only** — the only claim type the system registers (TP policies are rejected at registration). New types add one line to `requiredDocTypes`.
- **The gate also blocks `ASSESSED→REJECTED`** — literal reading of the BRD row; worth confirming with the client whether rejection should need documents too.
