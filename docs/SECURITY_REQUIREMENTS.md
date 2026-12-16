# K BANK — Security Requirements

## Document Control
- Project: K BANK (ITB 152)
- Status: **Final as-built security review, verified 2026-12-14**, plus dated Didit planning clarification 2026-12-15 (implemented controls + residual risks; Didit not implemented)
- Scope: Application/API/database/UI security requirements and controls

## 1. Security Objectives
- Protect customer accounts and funds.
- Enforce identity, role, and ownership boundaries.
- Preserve transaction integrity and auditability.
- Prevent secret leakage and unsafe defaults.
- Provide clear, safe error behavior (no sensitive internals).

## 2. Implemented Controls (Verified)
| Area | Control | Evidence |
|---|---|---|
| Password storage | BCrypt hashing | `AuthService`, `AdminBootstrap`, `SecurityConfig.passwordEncoder()` |
| Authentication | Stateless JWT Bearer, HS256; issuer/audience/expiry/subject validated | `JwtService`, `JwtAuthenticationFilter`, `SecurityConfig` |
| Authorization | `/api/admin/**` requires ADMIN; other `/api/**` routes authenticated | `SecurityConfig` |
| Account ownership | Ownership checks bind to authenticated principal; most mismatches return 404 | `AccountService`, `TransactionQueryService`, smoke 6 IDOR checks |
| SQL injection | Parameterized JDBC SQL | `Jdbc*Repository` classes |
| Transaction integrity | `@Transactional`, row locks, conditional debit/credit, DB immutability trigger | `TransferService`, `TransactionService`, `JdbcAccountRepository`, V4 migration |
| Error safety | Generic JSON messages, no stack traces to client; 400/401/403/404/405/409/415 handled | `GlobalExceptionHandler`, smoke, `ErrorHandlingIntegrationTest` |
| Input validation | Jakarta Validation on DTOs; amount/field rules | controllers/DTOs, tests |
| JWT secret guard | Startup rejects missing/short secret; warns on default secret | `JwtService` |
| Disabled/locked users | Re-checked per request; non-ACTIVE users denied | `JwtAuthenticationFilter` |

## 3. Findings / Residual Risks
| Priority | Finding | Evidence | Status |
|---|---|---|---|
| High | Secrets/default credentials exposure risk | `application.properties` contains defaults; local `.env` exists in workspace | **Open operational action** — rotate secrets, remove `.env` from distribution, enforce strong `JWT_SECRET` outside dev |
| High | Deposit/withdraw ledger snapshot race | `TransactionService` previously read without lock | **Fixed** — row-locked reads/consistent snapshots; concurrency/integrity tests pass |
| Medium | No login brute-force/rate limiting | `/api/auth/login` public, no throttling | **Open / accepted risk** |
| Medium | Ownership error inconsistency leaked existence | `TransactionQueryService.getById()` returned 403 for non-owner | **Fixed** — returns 404 |
| Medium | JWT lifecycle limited (no revocation/jti) | Stateless JWT only; logout is client-side | **Open / accepted risk**; non-ACTIVE users blocked on each request but token theft not revoked |
| Medium | No DB-level non-negative balance constraint | Service-level validation only | **Open** (candidate V6 `CHECK (balance >= 0)`) |
| Medium | Web UI stores JWT in `localStorage` | `static/js/api.js` / `auth.js` | **Accepted dev/demo risk**; JavaFX keeps token in memory only |
| Low | Public Swagger/web shells | PermitAll for swagger and UI pages | **Accepted dev/demo**; pages contain no business data and `/api/**` remains protected |
| Low | Missing audit log | No audit table/service | **Open / accepted risk** |
| Low | Close-with-non-zero balance strands funds | `AdminService` allows non-closed -> CLOSED | **Open product/integrity risk** (contract as-built) |

## 4. Security Requirements — Status

### SR-001 Authentication
- Passwords hashed with BCrypt; never logged or returned in plaintext. **Implemented.**
- JWT signed with HS256; missing/short secret rejected; default secret logs warning. **Implemented.** Strong env secret is required for non-dev.
- Token expiry enforced; expired/invalid token -> 401. **Implemented.**
- Inactive/locked users cannot authenticate or use existing tokens. **Implemented.**

### SR-002 Authorization
- Deny by default for protected APIs. **Implemented.**
- ADMIN-only endpoints under `/api/admin/**`. **Implemented.**
- CUSTOMER endpoints require ownership checks in service layer. **Implemented.**
- UI hides unauthorized actions, but backend remains authoritative. **Implemented.**

### SR-003 Account Ownership / IDOR Prevention
- Every account/transaction/customer-profile read/write is bound to authenticated principal. **Implemented.**
- Non-owned resource access returns 404 (preferred) to avoid existence leakage. **Implemented (normalized).**
- No customerId/userId is accepted from the client for ownership decisions. **Implemented.**

### SR-004 Input Validation
- DTOs validated with Jakarta validation (`@Valid`, size/range). **Implemented.**
- Malformed JSON, invalid types, invalid enums and out-of-range pagination rejected. **Implemented.**
- Money amounts: required, > 0, max scale 2. **Implemented.**
- Description fields are bounded; UI rendering avoids untrusted HTML. **Implemented.**

### SR-005 Session / Token Security
- JavaFX stores JWT in memory only; never persisted to disk/logs/clipboard by default. **Implemented.**
- State is cleared on logout, auth failure, or role denial. **Implemented.**
- HTTPS is required for non-local deployments. **Operational requirement.**
- Web shells store JWT in `localStorage` (dev/demo tradeoff). **Risk accepted/documented.**
- CSRF disabled only because the API uses stateless Bearer auth (no cookie auth). **Implemented.**

### SR-006 Transaction Integrity
- Money operations run in DB transactions. **Implemented.**
- Row locking/atomic conditional updates used for balance mutations. **Implemented.**
- Immutable ledger entries written for every successful money movement. **Implemented.**
- Deposit/withdraw record balance snapshots from consistent locked reads. **Implemented.**
- Transfers are atomic and deadlock-safe (ordered locks). **Implemented.**
- Duplicate submissions prevented in UI by disable-in-flight; **API idempotency key not implemented**.

### SR-007 Secret Management
- Secrets via environment/secret manager only. **Required; partially met** (defaults exist in properties for local dev convenience).
- `.env` must never be committed/distributed; `.env.example` is placeholder-only. **Required.**
- Rotate DB/JWT/admin bootstrap secrets if exposed. **Open action.**
- No hardcoded credentials in source, tests, screenshots or docs. **Met.**

### SR-008 Audit Logging
- Log security/admin events (login outcomes, admin actions, money operations). **Not implemented.**
- Audit records should include actor, action, entity, timestamp, result; exclude secrets. **Not implemented.**

### SR-009 Data Protection / Privacy
- Least-privilege DB user. **Deployment requirement.**
- KYC provider confirmed as Didit on 2026-12-15; integration **not implemented**. Planned controls: backend-only key, minimal status storage, no raw documents/PII, HMAC-signed webhooks and decision reconciliation. See §7.
- No sensitive data in URLs beyond required IDs; avoid logging auth/KYC request bodies. **Partially met by design.**

### SR-010 Error Handling / Observability
- Safe client errors; detailed server logs. **Implemented.**
- No stack traces, SQL, or internal class names in API responses. **Implemented/verified.**
- Monitoring/alerts for repeated auth failures and transaction anomalies. **Operational target, not implemented.**

## 5. Security Test Requirements — Results
- Unit/UI: validation, money validation, error mapping, session/role, submission guard. **Pass.**
- Integration: 401/403/404 ownership, admin-only access, transfer atomicity, deposit/withdraw concurrency, immutability trigger, safe errors. **Pass.**
- Manual smoke: no secret/hash leakage in sampled responses; unsupported method/type safely handled. **Pass.**
- Manual: token cleared on logout/session expiry in code/UI tests; TLS config check for deployment. **Code review + UI tests; deployment TLS not applicable to local run.**

## 6. Residual Risks (Accepted/Needs Decision)
- No MFA/password reset (scope decision).
- Swagger and web page shells public in current profile.
- Web UI token in `localStorage`.
- No login throttling, no audit log, no server-side revocation.
- No DB `balance >= 0` constraint.
- Local HTTP acceptable only for development.
- KYC document handling risk: Didit provider is confirmed, but no documents are handled locally; risk remains open until implementation and sandbox evidence exist.

## 7. Dated Didit KYC Security Clarification (2026-12-15) — PLANNED ONLY

- Didit is the confirmed KYC provider. **Nothing in this section is implemented or tested.**
- Secret boundary: `DIDIT_API_KEY`, `DIDIT_WEBHOOK_SECRET` and any future live credential stay in the backend process environment/secret manager. JavaFX, logs, tests, docs, UI and source must never contain values. Names only are recorded in `docs/DIDIT_KYC_INTEGRATION_PLAN.md` §7.
- Authentication boundary: customer KYC endpoints require the existing JWT; identity comes from the token. Admin read endpoints require ADMIN. The only new unauthenticated route is the signed webhook receiver.
- Hosted flow: JavaFX opens the Didit-hosted URL in the system browser and reads status from the backend. The client never receives `session_token`, raw decision data, document images, MRZ, MRZ-like fields or signed media URLs.
- Webhook verification: require `X-Timestamp` within 300 seconds; prefer `X-Signature-V2` HMAC-SHA256 over sorted-key compact JSON with constant-time comparison; support documented `-Previous` rotation headers; reject foreign `application_id`; dedupe by `event_id` and `(session_id, status, webhook_type)`; ignore events older than stored state; return 2xx fast and process heavy work asynchronously; never log the raw body.
- Decision reconciliation: Didit webhook delivery order is not guaranteed and decisions can be mutable before terminal. Re-fetch `GET /v3/session/{session_id}/decision/` before applying terminal status; never trust a redirect/success screen.
- Data minimization: persist only a local status summary, session/workflow references, timestamps and a safe decision outcome. Do not persist raw identity documents, document images, MRZ data or full Didit decision blobs without a separate approved retention design.
- Sandbox-only development: `DIDIT_ENVIRONMENT=sandbox`, `sk_test_...`, sandbox workflow and Didit sample data only. No live key, real identity document, or real PII.
- Feature flags: start with `DIDIT_KYC_ENABLED` observational and `DIDIT_KYC_GATE_ENABLED=false`; any account/transfer gate must be an explicit, backend-only policy change with regression tests.
- Existing security controls (BCrypt, JWT role authority, ownership checks, row locks, atomic money movement, 404 normalization) remain authoritative and unchanged.
