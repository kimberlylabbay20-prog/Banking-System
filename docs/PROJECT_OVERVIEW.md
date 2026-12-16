# K BANK — Project Overview

## Document Control
- Project: K BANK (ITB 152)
- Document: Official project overview (final, as-built)
- Status: **Final documentation based on the verified implementation (2026-12-14)**
- Basis: Read-only audit plus the executed Step 8 QA cycle (`docs/QA_REPORT.md`); no application source changes were made during Step 9 documentation.

## 1. Project Summary
K BANK is a course banking-system project: a secure Java backend API with a native JavaFX desktop client and a PostgreSQL database. The workspace contains three Maven modules and no root aggregator POM:

| Module | Actual Role (verified) | Status |
|---|---|---|
| `kbank-backend/` | Spring Boot REST API + PostgreSQL/Flyway + Spring Security JWT + Thymeleaf web shells/static JS | **Implemented and tested** (88 backend tests) |
| `kbank-ui/` | JavaFX desktop client covering **both customer and admin** flows | **Implemented and tested** (164 UI tests); live launch verified |
| `KBank/` | Legacy JavaFX/JDBC/BCrypt skeleton | **Placeholder only** ("under construction"); not integrated, not a deliverable |

The REST API is the single source of truth for authentication, authorization, validation and banking rules. Both the JavaFX client and the Thymeleaf web pages call the same `/api/**` endpoints.

## 2. Verified Technology Stack
- Java 21 (all active modules; CI/test runs used IntelliJ JBR 21.0.8)
- Spring Boot 4.1.1 (`kbank-backend/pom.xml`)
- Spring Web, Spring JDBC (`NamedParameterJdbcTemplate`), Spring Security, Jakarta Validation, Thymeleaf, Flyway
- Maven (module POMs; **no Maven wrapper and no root aggregator POM**)
- PostgreSQL 17+ (Docker Compose uses `postgres:17-alpine`; verified locally against PostgreSQL 18.1)
- Flyway migrations `V1`–`V5` (users/customers/accounts/transactions/indexes)
- Spring Security (stateless session, JWT filter, role-based admin gate)
- JWT: jjwt 0.13.0, HS256, subject = user id, issuer + audience + expiry validated
- BCrypt (`BCryptPasswordEncoder`); legacy `KBank` module uses jbcrypt 0.4
- SpringDoc OpenAPI 3.1.1 (`/v3/api-docs`, Swagger UI)
- Testcontainers 1.21.3 (`postgres:17-alpine`) with an optional external-PostgreSQL fallback
- JavaFX 21.0.6 (`kbank-ui`), Java `HttpClient`, Jackson 2.18.2, JUnit 5.11.4
- JavaFX CSS (`kbank-ui/src/main/resources/styles/kbank.css`), programmatic screens (no FXML)

## 3. Professor Requirements (Preserved Exactly)
1. Backend API.
2. Native Frontend.
3. SQL/database requirement; exact handwritten note still to be clarified.
4. Online transactions, with fund transfer appearing to be the example.
5. KYC; exact scope still to be clarified.

No requirement is omitted or silently reinterpreted. REQ-003 and REQ-005 remain pending instructor clarification (see `docs/OPEN_QUESTIONS.md`).

## 4. Implemented Capability (Evidence-Based)
- **Auth:** register/login, BCrypt passwords, JWT bearer auth (`/api/auth/*`, `AuthService`, `JwtService`); non-enumerating login errors; expired/wrong-audience/wrong-issuer tokens rejected; disabled/locked users rejected on every request.
- **Customer:** profile get/update (`/api/customers/me`), account create/list/detail/balance, deposit, withdraw, transfer, own transaction history/detail.
- **Admin:** list customers/accounts/transactions, account detail, freeze/unfreeze/close.
- **Data integrity:** PostgreSQL constraints/FKs/CHECKs, `NUMERIC(19,2)` money, transaction immutability trigger, row-locked deposit/withdraw snapshots, ordered row locks for transfers, atomic dual-ledger transfer entries.
- **Native UI (JavaFX):** login; **customer** dashboard, accounts, account details, deposit/withdraw, transfer, transaction history/details, profile; **admin** dashboard, customers, accounts, account details, transactions, transaction details, freeze/unfreeze/close. Role-aware shell selection; in-flight submission guard; confirmations; loading/empty/error states; session-expiry handling.
- **Web UI (Thymeleaf):** customer and admin page shells backed by the same REST API; static assets; output escaping; transfer confirmation.
- **Tests/evidence:** backend 88/0/0, UI 164/0/0, manual API smoke 101/101. Full details in `docs/QA_REPORT.md`.

## 5. Verified Gaps / Risks
- **KYC is not implemented** — no model, migration, API, JavaFX screen or tests. Blocked on instructor clarification (OQ-002).
- **No audit log** for admin actions, money movements or login events (SR-008 not implemented).
- **No login rate limiting/lockout** (SEC-007/OQ-dependent).
- **No server-side JWT revocation/logout**; logout is client-side only and tokens remain valid until expiry (default 24 h).
- **No DB-level `CHECK (balance >= 0)`**; non-negative balances are enforced in service code plus row locks and are covered by concurrency tests (DB-006 remains a target).
- **Close-with-non-zero-balance is allowed by the current API contract** (`Non-closed -> CLOSED`). This can strand funds; it is documented as a financial-integrity risk requiring a product decision.
- **Web UI stores the JWT in `localStorage`**; the JavaFX client keeps it in memory only.
- **Swagger and web page shells are `permitAll`** (pages contain no business data; `/api/**` remains protected). Acceptable for dev/demo; restrict in production.
- **`.env` in the workspace contains non-placeholder secrets** — rotate and never distribute it.
- **Live JavaFX click-through login could not be automated** in the QA environment because another desktop application repeatedly stole foreground focus. App launch, rendering and styling were verified; the login path is covered by API smoke and UI unit tests.
- **No root aggregator POM**; modules must be built individually.
- Browser E2E of the Thymeleaf UI and visual/pixel sign-off are not complete.

## 6. Setup and Execution (Verified)
Prerequisites: Java 21, Maven 3.9.x, PostgreSQL 17+ (or Docker), and a JDK with JavaFX support (the JavaFX Maven plugin pulls the JavaFX runtime).

### 6.1 Database
Option A — Docker Compose (from `kbank-backend/`):
```powershell
docker compose up -d db
```
This exposes PostgreSQL on host port `5433` and creates `banking_system_db` with the credentials from environment/defaults.

Option B — native PostgreSQL:
```sql
CREATE USER bank_user WITH PASSWORD 'change_me';
CREATE DATABASE banking_system_db OWNER bank_user;
```
Flyway applies `V1`–`V5` automatically on backend startup.

### 6.2 Backend
Set environment variables (values are examples only; never commit real secrets):
```powershell
$env:DB_URL="jdbc:postgresql://localhost:5433/banking_system_db"
$env:DB_USERNAME="bank_user"
$env:DB_PASSWORD="change_me"
$env:JWT_SECRET="<at-least-32-byte-random-secret>"
# optional initial admin
$env:ADMIN_BOOTSTRAP_USERNAME="admin"
$env:ADMIN_BOOTSTRAP_PASSWORD="<strong-password>"
$env:ADMIN_BOOTSTRAP_EMAIL="admin@example.com"
```
Build and run (from `kbank-backend/`):
```powershell
mvn -B clean test          # full suite; Docker/Testcontainers by default
mvn -B -DskipTests package
java -jar target/k-bank-0.1.0-SNAPSHOT.jar
```
Backend listens on `http://localhost:8080` (override with `SERVER_PORT`).

If Docker is unavailable, the same suite can run against an external PostgreSQL by setting `KBANK_TEST_DB_URL`, `KBANK_TEST_DB_USERNAME` and `KBANK_TEST_DB_PASSWORD`; the default Testcontainers path is unchanged. See `docs/QA_REPORT.md` §3.

### 6.3 JavaFX client
With the backend running (from `kbank-ui/`):
```powershell
mvn -B test
mvn javafx:run
```
The client defaults to `http://localhost:8080`. Log in as a CUSTOMER or ADMIN account created through registration/bootstrap.

### 6.4 Web UI
Open `http://localhost:8080/login` (or `/register`). Pages are static shells; data is loaded from the REST API. API docs: `http://localhost:8080/swagger-ui.html`.

## 7. Known Limitations
- KYC (REQ-005) is absent pending instructor scope; it must not be described as complete.
- Audit logging, login throttling and token revocation are not implemented.
- The database has no `balance >= 0` check constraint yet.
- Closing an account with a non-zero balance strands those funds.
- The Thymeleaf UI is supplemental; the required native frontend is JavaFX.
- Legacy `KBank/` is a non-integrated skeleton and is not part of the delivered system.
- Automated live UI click-through and browser E2E are not available in the current environment; see `docs/QA_REPORT.md` §9.
