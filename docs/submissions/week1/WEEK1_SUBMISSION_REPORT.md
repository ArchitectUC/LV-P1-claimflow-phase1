# Week 1 — Individual Progress Report

**Author:** Woohyun Cho (GitHub: [@ArchitectUC](https://github.com/ArchitectUC))
**Project:** ClaimFlow — Motor insurance claims platform (simulated client: Sahyadri General Insurance Company Limited)
**Repo:** https://github.com/ArchitectUC/LV-P1-claimflow-phase1
**Week covered:** Week 1

---

## 1. Task

> **Create the GitHub repo with Java 21 Spring Boot 3 backend, React 18 TypeScript frontend, Docker Compose with PostgreSQL, Redis and RabbitMQ running locally**
>
> **Done when**
> - The GitHub repo exists and every team member can clone it
> - Running `docker compose up` starts PostgreSQL, Redis and RabbitMQ with no errors
> - The backend starts on Java 21 and the React app starts with `npm start` or `npm run dev`
>
> *Start here: Create an empty GitHub repository and add a README. Then create a `docker-compose.yml` file with PostgreSQL, Redis and RabbitMQ services.*

---

## 2. What was delivered

| Deliverable | Evidence |
|-------------|----------|
| GitHub repository created and cloneable by all team members | Repo: https://github.com/ArchitectUC/LV-P1-claimflow-phase1 (collaborators added via Settings → Collaborators) |
| `docker-compose.yml` with PostgreSQL 16, Redis 7, RabbitMQ 3.13 (management UI) | All three services reach `healthy` status on `docker compose up -d` |
| Spring Boot 3 backend on Java 21 | `./mvnw spring-boot:run` → `/api/health` returns `javaVersion: 21.x`; `/actuator/health` shows db/redis/rabbit `UP` |
| React 18 + TypeScript frontend (Vite) | `npm run dev` / `npm start` serves the app on http://localhost:5173, proxying `/api/*` to the backend |
| CI pipeline | `.github/workflows/ci.yml` — backend `./mvnw test` + frontend `npm run lint` / `npm run build` on every push/PR |
| Setup documentation | `README.md` with prerequisites, service ports/credentials, and step-by-step run instructions; `ClaimFlow-manual-setup-guide.md` (step-by-step manual build guide, no AI) |

### My contributions (Woohyun Cho)

- Set up and verified the local environment end-to-end: Docker Desktop, JDK 21 (Temurin), Node.js 20, Git.
- Ran `docker compose up -d` and verified all three services (`claimflow-postgres`, `claimflow-redis`, `claimflow-rabbitmq`) report `healthy`.
- Started the backend with `./mvnw spring-boot:run` and confirmed `/api/health` and `/actuator/health` respond with all components `UP` on Java 21.
- Started the frontend with `npm run dev` and verified the app loads and reaches the backend through the Vite `/api` proxy.
- Authored the CI workflow (`.github/workflows/ci.yml`) — backend tests + frontend lint/build — and confirmed green runs on GitHub Actions.
- Fixed the README repository URL after the repo was renamed, and verified teammates can clone the repo.

### Team context (for reviewer orientation — shared work)

- Initial project scaffold (Spring Boot 3 backend, React 18 + TS frontend, `docker-compose.yml`, Flyway baseline) — generated via a Devin-assisted session and committed to the repo.
- `MODULE_OWNERSHIP.md`, `OPEN_QUESTIONS.md`, and core Flyway migrations (V2–V6) — teammates.

---

## 3. Setup steps (how a reviewer reproduces this)

Prerequisites: Git, Docker Desktop, JDK 21, Node.js 20+.

```bash
git clone https://github.com/ArchitectUC/LV-P1-claimflow-phase1.git
cd LV-P1-claimflow-phase1

# 1. Start infrastructure
docker compose up -d
docker compose ps        # postgres, redis, rabbitmq all "healthy"

# 2. Backend
cd backend
./mvnw spring-boot:run   # http://localhost:8080/api/health

# 3. Frontend (second terminal)
cd ../frontend
npm install
npm run dev              # http://localhost:5173
```

| Service | Address | Credentials |
|---------|---------|-------------|
| PostgreSQL | `localhost:5432`, db `claimflow` | `claimflow` / `claimflow` |
| Redis | `localhost:6379` | none |
| RabbitMQ | `localhost:5672` | `claimflow` / `claimflow` |
| RabbitMQ UI | http://localhost:15672 | `claimflow` / `claimflow` |

---

## 4. Demo / evidence

> Screenshots to be attached — drop PNGs into `screenshots/` next to this file using the names below.

### 4.1 Tool installation / environment check

Terminal output showing installed versions: `git --version`, `docker compose version`, `java -version` (21), `node -v` (20+).

![Tool versions](screenshots/1%20tool%20versions.png)

### 4.2 Infrastructure up

`docker compose up -d` output followed by `docker compose ps` showing all three services `healthy`/`Up`. RabbitMQ management UI at http://localhost:15672 (`claimflow` / `claimflow`).

![Docker compose ps](screenshots/2%20infra-healthy.png)
![RabbitMQ](screenshots/RabbitMQ.png)
![CloudAMQP](screenshots/Cloud%20AMQ.png)

### 4.3 Backend running on Java 21

`./mvnw spring-boot:run` log ending in `Started ClaimFlowApplication`, plus `curl http://localhost:8080/api/health` and `/actuator/health` showing `javaVersion: 21` and db/redis/rabbit `UP`.

![Backend started](screenshots/3%20backend%20started-java21.png)

### 4.4 Frontend running

`npm run dev` output (Vite ready on port 5173) and browser showing the ClaimFlow app with backend status "UP".

![Frontend running](screenshots/4%20frontend%20webpage%20running.png)

### 4.5 CI pipeline green

GitHub repo → Actions tab showing the `backend` and `frontend` jobs passing on the initial scaffold commit.

![CI green](screenshots/5%20ci-green.png)

### 4.6 Repo cloneable by team

GitHub repo page showing collaborators, or a teammate's terminal successfully running `git clone`.

![Repo collaborators](screenshots/Git%20Repo.png)

---

## 5. What I learned

- Docker Compose healthchecks (`pg_isready`, `redis-cli ping`, `rabbitmq-diagnostics ping`) are what make `docker compose ps` a reliable "is it ready?" signal — services report `healthy` only after real readiness, not just process start.
- The Maven wrapper (`./mvnw`) removes the "works on my machine" Maven version problem — anyone with just a JDK can build.
- Pinning versions matters: `postgres:16-alpine`, `redis:7-alpine`, `rabbitmq:3.13-management-alpine`, JDK 21, Node 20 — the whole stack is reproducible from `.env.example` defaults.
- GitHub Actions CI on day one catches broken builds before teammates pull — cheap insurance.
- `.gitignore` discipline (`.env`, `node_modules/`, `target/`) keeps secrets and build output out of the repo from the first commit.

---

## 6. Known gaps / next steps (carried into Week 2+)

- Infra runs locally only at this point — no staging deployment yet (addressed in Week 2).
- Frontend is a single health-check page; no real UI features yet.
- Backend has health/actuator endpoints only; no business logic or database schema beyond the Flyway baseline.
- RabbitMQ and Redis are running and health-checked but not yet used by application code.
