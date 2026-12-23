# ClaimFlow — Seeding Test Account and Demo Claim on Render PostgreSQL

**Author:** Woohyun Cho (GitHub: [@ArchitectUC](https://github.com/ArchitectUC))

**Video:** https://youtu.be/YDfwhfiylJs

## Why

The final submission requires the live deployment to open "without signing in — or with
a test account in the README". ClaimFlow has a login screen, but the staging database
had no organisations or users — the app starts empty on purpose (no seed data in the
Flyway migrations). This process creates a reviewer test account and one demo claim on
the live Render PostgreSQL instance.

## Steps

### 1. Find the database connection details

Render dashboard → `claimflow-backend` web service → **Environment** tab → the
`POSTGRES_*` variables give the host (`dpg-…-a`), user, password, and database name.

Watch out: the database name uses a lowercase **L** (`claimflow_13lb`), which can be
mistaken for the digit `1` depending on the font.

### 2. Connect with psql over SSL

`psql` is not installed locally, so run it from the Postgres Docker image:

```bash
docker run --rm -it postgres:16-alpine psql \
  "postgresql://<USER>:<PASSWORD>@<HOST>.singapore-postgres.render.com/<DB>?sslmode=require"
```

Two gotchas found along the way:

- `?sslmode=require` is mandatory — the server rejects plain connections.
- The region in the external hostname must match the deployment region (`singapore`).

### 3. Insert the test account (company + user)

Login is **company code + email** (no password — a session token is issued via Redis):

```sql
INSERT INTO organisation (code, name, is_active)
VALUES ('SGI', 'Sahyadri General Insurance', TRUE)
ON CONFLICT (code) DO NOTHING;

INSERT INTO app_user (company_id, full_name, email, is_active)
SELECT company_id, 'Demo User', 'demo@sgi.test', TRUE
FROM organisation WHERE code = 'SGI'
ON CONFLICT (company_id, email) DO NOTHING;
```

### 4. Insert a demo branch and claim

So reviewers see data, not an empty list:

```sql
INSERT INTO branch (company_id, branch_code, branch_name, is_active)
SELECT company_id, 'PUNE1', 'Pune HQ', TRUE
FROM organisation WHERE code = 'SGI'
ON CONFLICT (company_id, branch_code) DO NOTHING;

INSERT INTO claim (company_id, branch_id, claim_number, policy_number,
                   vehicle_reg_no, date_of_loss, current_stage, idv_amount)
SELECT o.company_id, b.branch_id, 'SGI/PUNE1/2026/000001',
       'POL-90001', 'MH12AB1234', '2026-12-01', 'REGISTERED', 450000.00
FROM organisation o
JOIN branch b ON b.company_id = o.company_id AND b.branch_code = 'PUNE1'
WHERE o.code = 'SGI'
ON CONFLICT (company_id, claim_number) DO NOTHING;
```

### 5. Verify end to end

Open https://claimflow-frontend-3v8o.onrender.com and sign in with:

- Company code: `SGI`
- Email: `demo@sgi.test`

The claims list shows **SGI/PUNE1/2026/000001** (stage `REGISTERED`, IDV ₹450,000).

## Result

- The same credentials are documented in the project README for reviewers.
- Everything is company-scoped: the demo data belongs to the `SGI` organisation only,
  so it cannot leak into any other company's view.
