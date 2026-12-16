# K BANK — System Architecture

## Document Control
- Project: K BANK (ITB 152)
- Status: **Final as-built architecture, verified 2026-12-14**
- Principle: The existing Java architecture is preserved. Documentation reflects what is actually implemented; unimplemented target items are labelled as such.

## 1. Architecture Decision (Preserve)
The existing architecture is viable and aligns with REQ-001/REQ-002/REQ-003/REQ-004:
- **Backend:** Java 21 + Spring Boot 4.1.1 REST API (Spring Web/JDBC/Security/Validation/Thymeleaf/Flyway).
- **Native frontend:** JavaFX 21.0.6 desktop client (`kbank-ui`) calling the backend via Java `HttpClient` + Jackson JSON, with both customer and admin shells.
- **Database:** PostgreSQL with Flyway SQL migrations and plain JDBC repositories (no ORM).
- **Auth:** Stateless JWT Bearer (HS256) + BCrypt.
- **Supplemental web UI:** Thymeleaf page shells + static JS in the backend; the REST API remains the source of truth.

## 2. Component Architecture

```mermaid
flowchart LR
    subgraph Native[Native Frontend - JavaFX kbank-ui]
      UI[JavaFX Screens/Components\ncustomer + admin]
      State[ApplicationState\nin-memory token/user]
      Api[ApiClient\njava.net.http + Jackson]
      UI --> State --> Api
    end

    subgraph Web[Supplemental Web UI]
      Pages[Thymeleaf page shells\nno business data]
      JS[static/js using REST API]
      Pages --> JS
    end

    subgraph Backend[Backend API - Spring Boot kbank-backend]
      Sec[SecurityConfig + JwtAuthenticationFilter]
      Ctl[REST Controllers]
      Svc[Service Layer\n@Transactional business rules]
      Repo[JDBC Repositories\nNamedParameterJdbcTemplate]
      Ex[GlobalExceptionHandler]
      Sec --> Ctl --> Svc --> Repo
      Ctl --> Ex
      Svc --> Ex
    end

    subgraph DB[Database - PostgreSQL]
      Mig[Flyway SQL V1..V5]
      Tbl[(users/customers/accounts/transactions)]
      Trg[(immutability trigger/checks/FKs)]
      Mig --> Tbl
      Tbl --> Trg
    end

    Api -->|HTTP/HTTPS JSON + Bearer JWT| Sec
    JS -->|HTTP/HTTPS JSON + Bearer JWT| Sec
    Repo -->|SQL| Tbl
```

## 3. Frontend Architecture (Native JavaFX)
### As-built
- `KBankUiApplication` launches `MainApp`; `MainApp` swaps `LoginScreen`, `AdminLayout` and `CustomerLayout` and sets role-specific titles.
- **Customer shell** (`CustomerLayout`): Dashboard, My Accounts, Account Details, Deposit/Withdraw, Transfer, Transaction History, Transaction Details, Profile.
- **Admin shell** (`AdminLayout`): Dashboard, Customers, Accounts, Account Details, Transactions, Transaction Details, Freeze/Unfreeze/Close.
- `ApiClient` is the only HTTP boundary; Bearer token, timeouts, safe error mapping (`ApiException`/`UiErrors`).
- `ApplicationState` stores token/user in memory only; cleared on logout/session expiry.
- `Async` runs API calls off the UI thread; screens expose loading, empty, error and retry states.
- Confirmations are shown for transfers, deposits/withdrawals, profile save, account open and freeze/unfreeze/close.
- `SubmissionGuard` disables in-flight actions to prevent duplicate submission.
- Programmatic JavaFX (no FXML); shared components (`Sidebar`, `PageHeader`, `Dialogs`, `StatusBadge`, etc.) and `styles/kbank.css`.

### Not implemented
- No KYC screen/flow (REQ-005 pending clarification).
- No server-driven session revocation; session expiry is detected via 401 and returns to login.

## 4. Backend Architecture
### Implemented layers
- **Controller layer:** request mapping/validation, delegates to services; includes `PageController` for Thymeleaf shells.
- **Service layer:** business rules, ownership checks, money math, `@Transactional` boundaries.
- **Repository layer:** SQL via `NamedParameterJdbcTemplate`; row mappers; no ORM.
- **Security layer:** stateless filter chain, JWT validation, BCrypt, role enforcement.
- **Exception layer:** `GlobalExceptionHandler` maps safe JSON errors (400/401/403/404/405/409/415/500).
- **Validation:** Jakarta Validation on DTOs.
- **Migrations:** Flyway `V1`–`V5`.

### Hardening applied
- Deposit/withdraw now lock the account row (`SELECT ... FOR UPDATE`) and record snapshots from the locked balance.
- Transfers lock both accounts in a deterministic order and update balances conditionally.
- Non-owned transaction lookup returns 404 (existence hiding).
- 415/405 now map to explicit handlers instead of 500.

### Not implemented (documented gaps)
- KYC module (`KycController`/`KycService`/`KycRepository`/DTOs/migration) — blocked on OQ-002.
- Audit logging service/table — not implemented.
- Login request throttling — not implemented.
- Server-side token revocation/blacklist — not implemented.

## 5. Database Architecture
### Implemented schema (V1–V5)
- `users` (auth identity, BCrypt hash, role/status)
- `customers` (1:1 user profile)
- `accounts` (owned by customer, `NUMERIC(19,2)` balance, status/type checks)
- `transactions` (immutable ledger, transfer linkage, amount/balance snapshots)
- Indexes on account/customer/transaction lookup columns.

### Rules
- Forward-only Flyway migrations; applied migrations are never edited.
- Monetary fields remain `NUMERIC(19,2)`.
- Money movements are atomic and ledger rows are immutable at the database level.
- **Not applied:** `CHECK (balance >= 0)` on `accounts`, `audit_events`, KYC tables, revoked-token tables. These remain candidate `V6+` migrations.

## 6. API Communication
- Protocol: JSON over HTTP (local dev) / HTTPS (target deployment).
- Base URL configured in the UI client (`http://localhost:8080` default).
- Auth header: `Authorization: Bearer <JWT>` for protected endpoints.
- Response conventions: DTO JSON; error `{ "message": ... }` (plus `errors[]` for validation).
- Pagination: query `page`, `size` for transaction lists (server-side max size 100).
- UI rule: no direct DB access; business rules are enforced server-side.

## 7. Authentication Flow

```mermaid
sequenceDiagram
    participant U as User (JavaFX/Web)
    participant UI as LoginScreen/ApiClient
    participant API as /api/auth/login + /api/me
    participant SEC as Security/JwtService
    participant DB as PostgreSQL

    U->>UI: Enter username/password
    UI->>API: POST /api/auth/login
    API->>SEC: Authenticate credentials (BCrypt)
    SEC->>DB: Load user
    API-->>UI: 200 {token, tokenType, expiresInMs}
    UI->>API: GET /api/me (Bearer token)
    API->>SEC: Validate JWT + ACTIVE user
    API-->>UI: 200 {id, username, email, role, status}
    UI->>UI: Store token/user in memory (JavaFX) or localStorage (web)
    UI-->>U: Route to Customer or Admin shell
```

Authorization rules (implemented):
- Public: `/api/auth/register`, `/api/auth/login`, static assets, page shells, Swagger/OpenAPI.
- Authenticated: customer/account/transaction/profile endpoints.
- ADMIN role: `/api/admin/**`.
- Ownership: customers can access only their own accounts/transactions/profile; non-owned resources return 404.

## 8. Deployment Architecture
### Local/dev (implemented and verified)
- PostgreSQL via Docker Compose (`localhost:5433`) or native PostgreSQL.
- Backend: `mvn spring-boot:run` or the packaged jar on port 8080.
- JavaFX UI: `mvn javafx:run` from `kbank-ui`.
- Web UI: served by the backend at `http://localhost:8080`.

### Configuration
- Environment variables (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `JWT_EXPIRATION`, `JWT_ISSUER`, `JWT_AUDIENCE`, optional admin bootstrap).
- No secrets in source; `.env` is local only and must not be distributed.
- Production-hardening note (non-course): TLS termination, secret manager, rate limiting, centralized logs/monitoring.

## 9. Architecture Risks and Controls
| Risk | Current Reality | Control / Status |
|---|---|---|
| Dual frontend surfaces (Thymeleaf + JavaFX) | Backend serves Thymeleaf shells; JavaFX is the native client | JavaFX is the REQ-002 native frontend; Thymeleaf is supplemental. Instructor confirmation pending (OQ-004). |
| Deposit/withdraw snapshot race | Previously non-locked read | **Fixed** with row-locked reads; concurrency tests pass. |
| Transfer deadlock/partial writes | Concurrent transfers possible | Ordered row locks + atomic conditional updates; `ConcurrencyIntegrityIntegrationTest` passes. |
| Secret leakage/defaults | Defaults in `application.properties`; local `.env` exists | Env-only configuration; rotate secrets; never distribute `.env`. |
| Scope uncertainty (KYC/SQL note/online tx scope) | OQ-001..OQ-005 unresolved | KYC not implemented; SQL technically satisfied; transfer implemented. |
| No root aggregator build | No root POM | Build modules individually; documented. |
| No audit/rate-limit/token revocation | Confirmed absent | Accepted/documented residual risks; see `SECURITY_REQUIREMENTS.md`. |
| No DB `balance >= 0` constraint | Service-level prevention only | Candidate V6 migration; documented in `DATABASE_DESIGN.md`. |

## 10. Compatibility Statement
The delivered system preserves the Java/Maven/Spring Boot/JavaFX/PostgreSQL/Flyway/JWT architecture. No stack replacement is required. Remaining work is scope clarification (KYC/SQL note/online transactions), optional hardening (DB constraint, audit, throttling, revocation) and manual UI/browser sign-off.
