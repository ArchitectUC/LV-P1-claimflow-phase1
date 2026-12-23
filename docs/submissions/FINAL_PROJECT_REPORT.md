# ClaimFlow — Phase 1 Final Project Report

**Project:** ClaimFlow — Motor insurance claims platform
**Client (simulated):** Sahyadri General Insurance Company Limited
**Team:** Team No.2 — Woohyun Cho, Palak Pandey, Paloji Abhiram
**Author of this report:** Woohyun Cho (GitHub: [@ArchitectUC](https://github.com/ArchitectUC))
**Repository:** https://github.com/ArchitectUC/LV-P1-claimflow-phase1
**Live deployment:** https://claimflow-frontend-3v8o.onrender.com
(test account — company code: `SGI`, email: `demo@sgi.test`)

---

## 1. Overview

ClaimFlow replaces a surveyor's Excel sheet with a real system for motor insurance
claims. Staff register claims, move them through an enforced lifecycle
(registered → surveyed → inspected → assessed → approved → repaired → settled →
closed), upload the required documents, and the system guarantees that one insurance
company can never see another company's data. Claim numbers are gapless and
concurrency-safe per branch and year.

## 2. Tech stack

| Layer         | Technology                                        |
|---------------|---------------------------------------------------|
| Backend       | Java 21, Spring Boot 3, Maven, Spring Security    |
| Frontend      | React 18, TypeScript, Vite                        |
| Database      | PostgreSQL 16, Flyway migrations (V1–V8)          |
| Cache/session | Redis 7 (login sessions, 12 h tokens)             |
| Messaging     | RabbitMQ 3.13 (CloudAMQP on staging)              |
| Infra         | Docker Compose locally; Render (Docker service +  |
|               | static site + managed Postgres/Redis) on staging  |
| CI            | GitHub Actions — backend tests + frontend build   |

## 3. Architecture

```
React static site ──/api/* rewrite──> Spring Boot API (Docker, Java 21)
                                        ├── PostgreSQL 16 — claims, users,
                                        │   policies, documents (BYTEA),
                                        │   stage_history (Flyway V1–V8)
                                        ├── Redis — login session tokens
                                        └── RabbitMQ — wired, healthy,
                                            reserved for future stage events
```

Security: every `/api` endpoint requires a Bearer session token except login and
health. All tenant data is company-scoped at the repository layer — cross-company
reads return 404, never 403.

## 4. What the system does (feature map)

- **Registration & numbering** — policy cover validation before registration;
  gapless claim numbers per branch/year via a locked counter
  (Tasks 1–2: Palak Pandey)
- **Stage machine** — only the 10 legal transitions from the BRD are allowed;
  disallowed moves return 409; every move records actor + timestamp in
  stage_history (Task 3: Woohyun Cho)
- **Security & isolation** — Spring Security session auth; a user of one company
  can never read another company's claims (Task 4: Woohyun Cho)
- **Documents** — JPEG/PNG/PDF uploads ≤ 10 MB verified by magic bytes;
  a claim cannot leave ASSESSED until its required documents (Driving Licence,
  RC) are uploaded and verified (Week 4 Task 1: Woohyun Cho)
- **Data foundation** — 22k-row client policy file ingested via CSV loader with
  SHA-256 idempotency (Palak Pandey); login + company-scoped claims slice
  (Paloji Abhiram)

## 5. My contribution (Woohyun Cho — cloud & platform engineering)

- **Week 1:** repository, Docker Compose infra (Postgres/Redis/RabbitMQ with
  healthchecks), CI pipeline, environment onboarding for the team
- **Week 2:** multi-stage backend Dockerfile + .dockerignore; full Render
  staging deployment (backend Docker service, frontend static site, managed
  Postgres/Redis/CloudAMQP, /api rewrite, auto-deploy)
- **Week 3:** Spring Security + company isolation (PR #9); server-enforced
  stage sequence with actor/time recording (PR #10)
- **Week 4:** document uploads with magic-byte type check, 10 MB limit,
  required-document gate (PR #13); staging demo-data setup + deployment
  verification (docs + video)
- **Throughout:** IaC-style work — docker-compose.yml, Dockerfile, CI YAML,
  application.yml config, Render service settings, env-var design

My working method: I design the rules (design docs first — stage list, document
matrix), then implement step by step with test-first verification. 73 backend
tests, all green.

## 6. How it works / how to run

Local: `docker compose up -d` → `cd backend && ./mvnw spring-boot:run` →
`cd frontend && npm run dev` → http://localhost:5173.
Tests: `./mvnw test` (73 tests). Full instructions in README.
Staging auto-deploys from main; demo account seeded for reviewers (see header).

## 7. Evidence

- PRs: #8, #9, #10, #12, #13 (features), #5/#6/#11/#14 (weekly reports)
- Weekly reports with screenshots: `docs/submissions/week1` … `week4`
- Videos:
  - Week 4 manual implementation: https://youtu.be/0-3A9tLsUFo
  - Staging verification: https://youtu.be/0toPBJ-gTRE
  - Demo data seeding: https://youtu.be/YDfwhfiylJs
  - Task 3 process: https://youtu.be/LZbPVn9QYfg
  - Task 4 process: https://youtu.be/GNjcfi3Us0A
- Setup doc: `docs/submissions/STAGING_DEMO_DATA_SETUP.md`

## 8. Conclusion

Phase 1 delivers a working multi-tenant claims platform: registered, secured,
staged, documented — running live on Render with a seeded demo account. Known
limits: the line-by-line payable calculation engine is next phase; some stage
preconditions (mandatory reasons, the 30-day reopen window) are documented but
not yet enforced; RabbitMQ is connected but not yet carrying business events.
