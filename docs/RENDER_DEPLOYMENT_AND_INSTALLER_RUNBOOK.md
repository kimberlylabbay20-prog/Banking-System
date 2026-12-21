# MERIDIAN (K BANK) - Render Deployment & Windows Packaging Runbook

This runbook documents the **safe, manual** steps to deploy the backend to Render and connect the JavaFX desktop client. It reflects prepared workspace state; **no live deployment was performed**.

## 0) Existing Render database (USE THIS - DO NOT CREATE ANOTHER)
- Name: `meridian-db`
- Region: `Singapore` (service must be in same region)
- PostgreSQL: `18`
- Database name: `banking_system_db_w8ox`
- Status: Available (public inbound access blocked)
- Use the **internal** Postgres hostname/port from Render dashboard for `DB_URL`.

## 1) What was prepared (local workspace)
- Production Spring profile: `kbank-backend/src/main/resources/application-prod.properties` (env-driven, no secrets).
- Health checks (Render): Actuator health exposed (`/actuator/health` only). `SecurityConfig` permits health without auth; all other API routes remain protected.
- Security hardening:
  - `prod` profile fails fast if `JWT_SECRET` is missing/weak/default.
  - Container runs as non-root user.
  - HTTPS-forwarded headers enabled (`server.forward-headers-strategy=framework`).
  - Error stack traces/messages hidden in prod profile.
  - Swagger UI/API docs disabled by default in prod profile.
- Docker: `kbank-backend/Dockerfile` builds Spring Boot jar and runs with `SPRING_PROFILES_ACTIVE=prod`.
- Render blueprint (review only): `render.yaml` (`autoDeploy: false`, no database resource, secrets `sync:false`, region `singapore`).
- JavaFX API base URL configurable (no UI/branding changes). Default remains `http://localhost:8080`.
- Canonical safe env template: `kbank-backend/.env.example` (no real secrets). Root `.env.example` was removed upstream for security.

## 2) Preconditions / safety checks (before deploy)
- Confirm repo/branch/remote: `https://github.com/kimberlylabbay20-prog/Banking-System.git`, branch `main`.
- Ensure no secrets/`.env`/DB files/backups/target/KBank are committed.
- Do NOT copy local/demo/personal DB data to production. Production uses existing managed PostgreSQL + Flyway migrations (V1-V6 only; no destructive changes).
- Do NOT use real money or real customer data for tests.

## 3) Render service setup (manual, dashboard)
1. Use existing `meridian-db` (Singapore, PG18). Do not provision another DB.
2. Create/confirm a Docker Web Service from this repo/branch (region: Singapore).
3. Root directory: `kbank-backend`; Dockerfile: `./Dockerfile`.
4. Health check path: `/actuator/health`. Auto-deploy: OFF.

## 4) Environment variables (set in Render dashboard; names only)
Required:
- `SPRING_PROFILES_ACTIVE=prod`
- `DB_URL` = **JDBC internal URL**: `jdbc:postgresql://<INTERNAL_HOST>:5432/banking_system_db_w8ox?sslmode=require`
- `DB_USERNAME` = (from meridian-db)
- `DB_PASSWORD` = (from meridian-db)
- `JWT_SECRET` = strong random secret (>= 32 bytes; not default)

Recommended:
- `JWT_EXPIRATION=86400000`
- `JWT_ISSUER=kbank`
- `JWT_AUDIENCE=kbank-api`

Didit (optional unless verified credentials available):
- `DIDIT_API_BASE_URL=https://verification.didit.me`
- `DIDIT_API_KEY` (secret)
- `DIDIT_WORKFLOW_ID`
- `DIDIT_WEBHOOK_SECRET` (secret)
- `DIDIT_WEBHOOK_SECRET_PREVIOUS` (optional rotation)
- `DIDIT_WEBHOOK_MAX_SKEW_SECONDS=300`
- `DIDIT_CALLBACK_URL` (optional HTTPS URL allowed by Didit)
- `DIDIT_ENVIRONMENT=sandbox` (use production only when explicitly approved)

**Important:** Render UI may show `postgres://...`; Spring requires JDBC `jdbc:postgresql://...` with `sslmode=require`.

## 5) Database migration / safety
- Flyway is enabled and uses existing migrations V1-V6 only. No reset/truncate/drop.
- Flyway runs on app startup against the configured DB. Verify logs show successful migration/validation.

## 6) JavaFX desktop configuration (deployed API)
Default is local dev (`http://localhost:8080`). For Render:
- Config file `meridian-client.properties` (next to exe/working dir or `%USERPROFILE%\.meridian\meridian-client.properties`):
  `api.baseUrl=https://<your-service>.onrender.com`
- Or env var: `MERIDIAN_API_BASE_URL=https://<your-service>.onrender.com`
- Or JVM prop: `-Dmeridian.api.baseUrl=https://<your-service>.onrender.com`
Precedence: JVM prop > env var > config file (cwd) > user-home config > local default.

## 7) Didit sandbox setup (manual, verified credentials only)
1. Set Didit env vars in Render dashboard only.
2. Webhook URL: `https://<your-service>.onrender.com/api/webhooks/didit`
3. Keep sandbox mode unless explicitly approved. Test with sandbox/test data only (no real IDs).

## 8) Verification checklist (safe)
- `/actuator/health` returns UP over HTTPS.
- Flyway applied/validated V1-V6 on `meridian-db` (no destructive ops).
- Auth/JWT works; protected endpoints require token; admin routes require ADMIN.
- Ownership checks enforced.
- Deposit/withdraw/transfer atomic; transaction history recorded.
- KYC: missing creds => clear not-configured error; configured sandbox => session/webhook signature works.
- Desktop connects to deployed HTTPS base URL.

## 9) Database expiration warning
Render database/service plans may expire/sleep depending on plan. Confirm current plan/expiration in Render dashboard before demo/submission; back up only via approved Render tools.
