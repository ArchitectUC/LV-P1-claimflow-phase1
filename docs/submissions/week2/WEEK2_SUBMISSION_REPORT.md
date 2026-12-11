# Week 2 — Individual Progress Report

**Author:** Woohyun Cho (GitHub: [@ArchitectUC](https://github.com/ArchitectUC))
**Project:** ClaimFlow — Motor insurance claims platform (simulated client: Sahyadri General Insurance Company Limited)
**Repo:** https://github.com/ArchitectUC/LV-P1-claimflow-phase1
**Week covered:** Week 2

---

## 1. My contribution this week

| Deliverable | PR | What I did |
|-------------|-----|------------|
| **Backend Dockerfile for Render staging** | [#2](https://github.com/ArchitectUC/LV-P1-claimflow-phase1/pull/2) | Authored `backend/Dockerfile` — a multi-stage build (Maven/JDK build stage → small JRE-only runtime stage running as a non-root user) so the Spring Boot backend can be deployed to Render staging without JDK/Maven installed on the host. Also added `backend/.dockerignore` (`target/`, IDE files, logs) to keep the build context clean. Verified the image builds and runs locally with `docker build` / `docker run`. |
| **Staging deployment on Render** | — | Deployed and verified the full stack on Render (Singapore region): backend as a Docker web service built from `backend/Dockerfile` (Java 21), frontend as a static site, backed by Render Postgres 16 (Flyway V1–V6 applied), Render Key Value (Redis), and CloudAMQP (RabbitMQ). Configured the frontend's `/api/*` rewrite to the backend so the React app needs no `VITE_API_BASE_URL` and no CORS setup. Both services auto-deploy from `main` after CI passes. Verified live: `/actuator/health` reports db, redis, and rabbit all `UP`. |

Merged into `main` via PR #2 (CI: backend tests + frontend lint/build passed).

### Team context (for reviewer orientation — not my work)

For completeness, the following teammate PRs were also merged into `main` this week:

- **PR #3** — client data CSV loader (`SGI_MOTOR_POLICIES_18NOV.csv` ingestion, `loader` Spring profile) — @palak25651
- **PR #4** — login + company-scoped empty claims slice (auth service, `AppUser`/`Organisation` entities, React login screen) — @Paloji Abhiram (AbhiRam4207)

---

## 2. Setup steps (how a reviewer runs the project)

Prerequisites: Git, Docker Desktop, JDK 21, Node.js 20+.

```bash
git clone https://github.com/ArchitectUC/LV-P1-claimflow-phase1.git
cd LV-P1-claimflow-phase1

# 1. Start infrastructure (PostgreSQL, Redis, RabbitMQ)
docker compose up -d
docker compose ps        # all three services should show "healthy"

# 2. Run the backend (Flyway migrations apply automatically on startup)
cd backend
./mvnw spring-boot:run

# 3. Run the frontend (in a second terminal)
cd ../frontend
npm install
npm run dev               # or npm start
```

Open **http://localhost:5173** — the **ClaimFlow Login** screen (teammate's PR #4) appears; signing in with a company code and seeded user email shows the company-scoped Claims view.

### Running my Docker image locally (my deliverable)

```bash
cd backend
docker build -t claimflow-backend .
docker run -p 8080:8080 --env-file ../.env.example claimflow-backend
curl http://localhost:8080/api/health
```

---

## 3. Live demo links (staging, Render Singapore)

| Service | URL | Notes |
|---------|-----|-------|
| Frontend (React) | https://claimflow-frontend-3v8o.onrender.com | Static site; `/api/*` is rewritten to the backend |
| Backend API | https://claimflow-backend-q27l.onrender.com | Docker (Java 21) built from `backend/Dockerfile` |
| Backend health | https://claimflow-backend-q27l.onrender.com/actuator/health | Reports `db`, `redis`, `rabbit` all `UP` |
| API health | https://claimflow-backend-q27l.onrender.com/api/health | Returns `{"status":"UP","javaVersion":"21..."}` |

Managed data services: Render Postgres 16 (Flyway V1–V6 applied), Render Key Value (Redis 7), CloudAMQP (RabbitMQ).

> Note: on Render's free tier the backend spins down when idle — the first request after idle takes ~30–60s (cold start) before responding.

---

## 4. Demo / evidence

### 4.1 Infrastructure running

`docker compose ps` — `claimflow-postgres`, `claimflow-redis`, `claimflow-rabbitmq` all `healthy`/`Up`.

![Infrastructure running](screenshots/1%20infrastructure%20running%201.png)
![Infrastructure running](screenshots/1%20infrastructure%20running%202.png)
![Infrastructure running](screenshots/1%20Infrastrcuture%20running%203.png)

### 4.2 Backend started locally

`./mvnw spring-boot:run` log ending in `Started ClaimFlowApplication`, with Flyway migrations applied.

![Backend started](screenshots/2%20Backend%20started.png)

### 4.3 Docker image build (my deliverable)

`docker build -t claimflow-backend .` — both stages of `backend/Dockerfile` completing.

![Docker build](screenshots/3%20My%20Docker%20build.png)
![Docker build](screenshots/3%20My%20Docker%20build%202.png)

### 4.4 Container running and healthy (my deliverable)

`docker run` / `docker logs` output plus `curl http://localhost:8080/api/health` and `/actuator/health` returning `UP` for db, redis, rabbit.

![Container running](screenshots/4%20My%20container%20running%20-1.png)
![Container running](screenshots/4%20My%20container%20running%20-2.png)
![Container running](screenshots/4%20My%20container%20running.png)

### 4.5 CI passing

GitHub Actions — green checks for the `backend` and `frontend` jobs on PR #2 (and merged PRs).

![CI passing](screenshots/5%20CI%20passing%20Github%20Repo%20Back%20and%20Front%20running.png)

### 4.6 Render staging dashboard

Render dashboard showing `claimflow-backend` and `claimflow-frontend` services as "Live".

![Render dashboard](screenshots/6%20Render%20dashboard.png)

### 4.7 Live deployed app

Browser showing the deployed frontend (login screen) and/or `https://claimflow-backend-q27l.onrender.com/actuator/health` returning all components `UP`.

![Live URLs](screenshots/7%20Live%20URLs.png)

---

## 5. What I learned

- **Multi-stage Docker builds** let the image build with the full JDK/Maven toolchain but ship only a small JRE runtime as a non-root user — no local toolchain needed to deploy.
- **`.dockerignore` matters**: excluding `target/`, IDE files, and logs keeps the build context small and avoids copying stale build output into the image.
- Containerizing the backend surfaced that all config is already externalized via env vars (`application.yml` `${...:default}` pattern), so the same image runs locally and on Render with only env differences.
- Keeping PRs small and single-purpose (one Dockerfile + `.dockerignore`) made review and CI fast.

---

## 6. Known gaps / next steps

- Staging is live on Render, but it's on the **free tier** — services spin down when idle, so the first request after idle has a cold-start delay (~30–60s).
- Frontend is deployed as a **static site** (not a container) — fine for now, but if it needs server-side logic later it would need the same Docker treatment as the backend.
- Teammates' features (CSV loader, login/claims) are merged but the claims list is still empty by design — no claim records seeded yet.
- RabbitMQ is connected and healthy on staging but not yet used by any business workflow (claims stage events come later).
