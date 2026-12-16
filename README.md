# K BANK / MERIDIAN

K BANK / MERIDIAN is an academic banking system prototype with a **Spring Boot (Java 21) backend API**, a **JavaFX native desktop frontend**, and a **PostgreSQL** database. It includes customer/admin authentication, account management, online fund transfers/transaction history, and an additive **Didit sandbox KYC** verification flow.

> Status note: this project is implemented and partially verified in this environment. See `docs/K_BANK_FINAL_ACCEPTANCE_REPORT.md` and `docs/TESTING_VERIFICATION_REPORT.md` for actual executed evidence and blockers.

## Instructor requirements (target)

| Requirement | Implementation | Verification status |
|---|---|---|
| Backend API | Spring Boot REST API (`kbank-backend`) | PARTIAL (compile + targeted tests passed; full integration suite blocked by no Docker/DB) |
| Native Frontend | JavaFX desktop app (`kbank-ui`) | PASS for automated UI tests (185/0/0/0) |
| Database | PostgreSQL + Flyway migrations V1-V6 | PARTIAL (migrations/config inspected; DB runtime unavailable) |
| Online Transaction | Transfer service with DB transaction + row locks + balance checks | PARTIAL (code audited; Testcontainers integration tests blocked) |
| KYC | Didit sandbox hosted verification + webhook + status tracking | PARTIAL (unit tests passed; real sandbox/E2E blocked by missing credentials/webhook setup) |

## Architecture

- `kbank-backend/` - Spring Boot API, Spring Security JWT auth, Spring JDBC repositories, Flyway, PostgreSQL, Didit KYC integration.
- `kbank-ui/` - JavaFX desktop client (admin/customer screens) calling backend APIs.
- `docs/` - project docs, plans, audit/testing reports.
- `KBank/` - legacy directory (untouched; do not use/modify).

Main runtime flow:
1. JavaFX UI authenticates against backend (`/api/auth/*`) and stores JWT in-memory.
2. UI calls protected `/api/**` endpoints with Bearer token.
3. Backend enforces role/ownership checks and uses PostgreSQL via JDBC/Flyway-managed schema.
4. Fund transfers run in a DB transaction with locked account rows, balance/status validation, debit/credit, and transaction records.
5. KYC is additive: backend creates Didit session (server-side API key), UI opens hosted URL, Didit webhook is signature-verified and deduped, backend fetches authoritative decision and stores KYC status separately from account/user status.

## Tech stack

- Java 21
- Spring Boot 4.1.1 (backend)
- Spring Security + JWT (jjwt)
- Spring JDBC + Flyway
- PostgreSQL
- JavaFX 21 (frontend)
- Maven
- Didit Verification API (sandbox workflow)

## Prerequisites

- JDK 21 (project verified with Eclipse Adoptium JDK 21)
- Maven (`mvn` or `C:\apache-maven\bin\mvn.cmd`)
- PostgreSQL (local install or Docker container) reachable by backend config
- For Didit sandbox E2E only: Didit sandbox API key + webhook secret + public HTTPS webhook URL

## Environment variables

See `.env.example` (safe template, no secrets). Important values:

- `DB_URL` (default `jdbc:postgresql://localhost:5433/banking_system_db`)
- `DB_USERNAME`, `DB_PASSWORD`
- `JWT_SECRET` (use a strong random secret outside local dev)
- `DIDIT_API_BASE_URL` (default `https://verification.didit.me`)
- `DIDIT_API_KEY` (secret, backend only)
- `DIDIT_WORKFLOW_ID` (default sandbox workflow `c86a81e4-5230-4b86-9f1a-d2a5d06dc4c0`)
- `DIDIT_WEBHOOK_SECRET` (secret)
- `DIDIT_WEBHOOK_SECRET_PREVIOUS` (optional rotation window)
- `DIDIT_WEBHOOK_MAX_SKEW_SECONDS` (default 300)
- `DIDIT_CALLBACK_URL` (optional)
- `DIDIT_ENVIRONMENT` (`sandbox`)

Never commit real secrets. Never put Didit keys in `kbank-ui`.

## Run (Windows PowerShell)

### 1) Start PostgreSQL
Use your existing PostgreSQL setup. Default backend config expects:
- URL: `jdbc:postgresql://localhost:5433/banking_system_db`
- user/password from env (`DB_USERNAME`/`DB_PASSWORD`)

Do **not** reset/drop existing data.

### 2) Start backend
```powershell
$env:JAVA_HOME="C:\Users\Kimberly Labbay\AppData\Local\Programs\Eclipse Adoptium\jdk-21.0.13.10002-hotspot"
$env:Path="$env:JAVA_HOME\bin;$env:Path"
cd "C:\Users\Kimberly Labbay\Kbank\kbank-backend"
# set DB/JWT/DIDIT env vars as needed
& "C:\apache-maven\bin\mvn.cmd" spring-boot:run
```

### 3) Start JavaFX UI
```powershell
$env:JAVA_HOME="C:\Users\Kimberly Labbay\AppData\Local\Programs\Eclipse Adoptium\jdk-21.0.13.10002-hotspot"
$env:Path="$env:JAVA_HOME\bin;$env:Path"
cd "C:\Users\Kimberly Labbay\Kbank\kbank-ui"
& "C:\apache-maven\bin\mvn.cmd" javafx:run
```

## Tests

### Backend (actual commands)
```powershell
$env:JAVA_HOME="C:\Users\Kimberly Labbay\AppData\Local\Programs\Eclipse Adoptium\jdk-21.0.13.10002-hotspot"
$env:Path="$env:JAVA_HOME\bin;$env:Path"
cd "C:\Users\Kimberly Labbay\Kbank\kbank-backend"
& "C:\apache-maven\bin\mvn.cmd" "-Dtest=DiditWebhookSignatureVerifierTest,KycServiceMappingTest,KycServiceUnitTest" test
& "C:\apache-maven\bin\mvn.cmd" test
```

### UI
```powershell
$env:JAVA_HOME="C:\Users\Kimberly Labbay\AppData\Local\Programs\Eclipse Adoptium\jdk-21.0.13.10002-hotspot"
$env:Path="$env:JAVA_HOME\bin;$env:Path"
cd "C:\Users\Kimberly Labbay\Kbank\kbank-ui"
& "C:\apache-maven\bin\mvn.cmd" test
```

## Demo flow (safe)

1. Start PostgreSQL + backend + JavaFX UI.
2. Login as admin/customer.
3. Show customer dashboard/accounts/transactions.
4. Perform transfer only in a safe demo/test account context (do not disturb real records).
5. Show admin dashboard/customer/account management.
6. Show KYC section status; if sandbox credentials/webhook are configured, start verification and refresh after webhook.
7. Show PostgreSQL KYC tables with read-only queries.

## Known limitations / blockers

- Docker Desktop/Testcontainers unavailable in this environment: DB integration tests and full backend suite could not complete.
- Real Didit sandbox E2E not executed (no credentials/webhook/public HTTPS configured).
- Didit `X-Signature-V2` canonicalization is implemented by sorted-key JSON reserialization (Unicode preserved) and unit-tested, but not proven against Didit live payload edge cases.

## Safety notes

- PostgreSQL preserved; no destructive DB operations.
- `KBank/` and E-Bili untouched.
- Didit workflow kept in Sandbox; not published.
- No real identity documents/selfies/biometrics used for testing.
