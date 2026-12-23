# ClaimFlow

Motor insurance claims platform built for **Sahyadri General Insurance Company Limited** (simulated client).

## Phase 1: Claims Core

Every claim is assessed part by part:

- Depreciation depends on the part's **material** and the **vehicle's age**.
- **Labour is not depreciated.**
- The **excess** (deductible) is deducted **once** per claim.
- Nothing can be approved above the **Insured Declared Value (IDV)**.

## Live deployment (staging)

Deployed on Render (Singapore):

| Service  | URL                                                              |
| -------- | ---------------------------------------------------------------- |
| Frontend | https://claimflow-frontend-3v8o.onrender.com                      |
| Backend  | https://claimflow-backend-q27l.onrender.com/actuator/health       |

**Test account for reviewers** (login = company code + email, no password):

- Company code: `SGI`
- Email: `demo@sgi.test`

Note: the backend is on Render's free tier — the first request after idle may take
~30–60 seconds (cold start) before responding.

## Tech stack

| Layer          | Technology                                   |
| -------------- | -------------------------------------------- |
| Backend        | Java 21, Spring Boot 3, Maven (wrapper incl.) |
| Frontend       | React 18, TypeScript, Vite                   |
| Database       | PostgreSQL 16 (Flyway migrations)            |
| Cache          | Redis 7                                      |
| Messaging      | RabbitMQ 3.13 (with management UI)           |
| Local infra    | Docker Compose                               |

## Repository layout

```
LV-P1-claimflow-phase1/
├── backend/             Spring Boot API (com.sahyadri.claimflow)
├── frontend/            React 18 + TypeScript app (Vite)
├── docker-compose.yml   PostgreSQL, Redis, RabbitMQ
└── .env.example         Default local credentials / ports
```

## Prerequisites

- Git
- Docker Desktop (or Docker Engine + Compose v2)
- JDK 21 (e.g. [Eclipse Temurin 21](https://adoptium.net/temurin/releases/?version=21)) — Maven itself is not required, use `./mvnw`
- Node.js 18+ (20 LTS recommended) and npm

## Getting started

```bash
git clone https://github.com/ArchitectUC/LV-P1-claimflow-phase1.git
cd LV-P1-claimflow-phase1
```

### 1. Start infrastructure

```bash
docker compose up -d
docker compose ps        # all three services should show "healthy"
```

| Service     | Address                   | Credentials           |
| ----------- | ------------------------- | --------------------- |
| PostgreSQL  | `localhost:5432`, db `claimflow` | `claimflow` / `claimflow` |
| Redis       | `localhost:6379`          | none                  |
| RabbitMQ    | `localhost:5672`          | `claimflow` / `claimflow` |
| RabbitMQ UI | http://localhost:15672    | `claimflow` / `claimflow` |

To change ports or credentials, copy `.env.example` to `.env` and edit it.
Stop with `docker compose down` (add `-v` to wipe data).

### 2. Run the backend

```bash
cd backend
./mvnw spring-boot:run          # Windows: mvnw.cmd spring-boot:run
```

- API health: http://localhost:8080/api/health
- Actuator (DB, Redis, RabbitMQ status): http://localhost:8080/actuator/health

Run tests with `./mvnw test`.

### 3. Run the frontend

```bash
cd frontend
npm install
npm run dev                      # or: npm start
```

Open http://localhost:5173. Requests to `/api/*` are proxied to the backend on port 8080,
and the home page shows the backend status.

## Contributing

- Branch from `main`: `feature/<short-description>` or `fix/<short-description>`.
- Open a pull request; CI must pass (backend tests + frontend build) before merging.
- Database changes go in `backend/src/main/resources/db/migration` as new Flyway files (`V2__...sql`); never edit an applied migration.
