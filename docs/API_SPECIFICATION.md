# K BANK — API Specification

## Document Control
- Project: K BANK (ITB 152)
- Status: **Final as-built specification, verified 2026-12-14** (implemented endpoints + clearly labelled unimplemented targets)
- Source of truth: `kbank-backend` controllers/DTOs/services/`GlobalExceptionHandler`
- Evidence: backend 88/0/0 and manual API smoke 101/101 (`docs/QA_REPORT.md`)

## 1. Conventions
- Base URL: `http://localhost:8080` (local)
- Format: JSON request/response
- Auth: `Authorization: Bearer <JWT>` for protected endpoints
- Roles: `CUSTOMER`, `ADMIN`
- Money: decimal values, server-side `BigDecimal` scaled to 2 dp; DB `NUMERIC(19,2)`
- Timestamps: `OffsetDateTime`
- Standard error body: `{ "message": "..." }` (+ optional `errors[]` for validation)

### Common Error Behavior
| Status | Meaning | Source |
|---|---|---|
| 400 | Validation/malformed JSON/invalid param | `GlobalExceptionHandler` |
| 401 | Missing/invalid/expired credentials/token | Security filter/handler |
| 403 | Authenticated but forbidden (role/ownership policy) | Security/handler |
| 404 | Resource not found / hidden owned resource | Services/handler |
| 405 | Unsupported HTTP method | Spring MVC + `GlobalExceptionHandler` |
| 409 | Business conflict (duplicate, insufficient funds, inactive/same/invalid state) | Domain exceptions |
| 415 | Unsupported request content type | Spring MVC + `GlobalExceptionHandler` |
| 500 | Unexpected error (safe generic message) | Handler |

## 2. Implemented Endpoints (Verified)

### Auth
| Method | Path | Auth | Request | Response | Validation / Notes |
|---|---|---|---|---|---|
| POST | `/api/auth/register` | Public | `RegisterRequest` `{username,email,password,firstName,middleName?,lastName,phone?,address?}` | 201 `AuthResponse` `{token,tokenType,expiresInMs}` | username 3-50, valid email, password 8-72, names required; duplicate username/email -> 409 |
| POST | `/api/auth/login` | Public | `LoginRequest` `{username,password}` | 200 `AuthResponse` | invalid credentials -> 401; disabled/locked -> 403 |

### Current User / Profile
| Method | Path | Auth | Request | Response | Validation / Notes |
|---|---|---|---|---|---|
| GET | `/api/me` | Bearer | none | 200 `UserResponse` `{id,username,email,role,status}` | Current authenticated user |
| GET | `/api/customers/me` | Bearer (CUSTOMER profile owner) | none | 200 `CustomerResponse` | 404 if profile missing |
| PUT | `/api/customers/me` | Bearer | `UpdateCustomerRequest` `{firstName,middleName?,lastName,phone?,address?}` | 200 `CustomerResponse` | Names required; size limits |

### Accounts
| Method | Path | Auth | Request | Response | Validation / Notes |
|---|---|---|---|---|---|
| POST | `/api/accounts` | Bearer CUSTOMER | `CreateAccountRequest` `{accountType:SAVINGS|CHECKING}` | 201 `AccountResponse` | Creates ACTIVE zero-balance account with generated `KB` number |
| GET | `/api/accounts` | Bearer CUSTOMER | none | 200 `AccountResponse[]` | Own accounts only |
| GET | `/api/accounts/{accountId}` | Bearer CUSTOMER | path `accountId` | 200 `AccountResponse` | Non-owner/missing -> 404 |
| GET | `/api/accounts/{accountId}/balance` | Bearer CUSTOMER | path `accountId` | 200 `AccountBalanceResponse` | Own account only |
| POST | `/api/accounts/{accountId}/deposit` | Bearer CUSTOMER | `DepositRequest` `{amount,description?}` | 200 `TransactionResponse` | amount > 0; account must be ACTIVE and owned; 409 inactive/invalid |
| POST | `/api/accounts/{accountId}/withdraw` | Bearer CUSTOMER | `WithdrawRequest` `{amount,description?}` | 200 `TransactionResponse` | amount > 0; insufficient -> 409; inactive/not owned rules apply |

### Transfers / Transactions
| Method | Path | Auth | Request | Response | Validation / Notes |
|---|---|---|---|---|---|
| POST | `/api/transfers` | Bearer CUSTOMER | `TransferRequest` `{sourceAccountNumber,destinationAccountNumber,amount,description?}` | 200 `TransferResponse` | source must belong to caller; source!=dest; both ACTIVE; sufficient funds; atomic debit/credit + 2 ledger rows |
| GET | `/api/accounts/{accountId}/transactions?page=0&size=20` | Bearer CUSTOMER | query `page`,`size` | 200 `TransactionPageResponse` | Owned account only; page normalized; size capped (100) |
| GET | `/api/transactions/{transactionId}` | Bearer CUSTOMER | path `transactionId` | 200 `TransactionResponse` | Missing or not-owned -> 404 (ownership hidden to prevent ID enumeration) |

### Admin
| Method | Path | Auth | Request | Response | Validation / Notes |
|---|---|---|---|---|---|
| GET | `/api/admin/customers` | ADMIN | none | 200 `AdminCustomerResponse[]` | Customer/user summary |
| GET | `/api/admin/accounts` | ADMIN | none | 200 `AdminAccountResponse[]` | Includes owner info |
| GET | `/api/admin/accounts/{accountId}` | ADMIN | path | 200 `AdminAccountResponse` | 404 if missing |
| GET | `/api/admin/transactions?page=0&size=20` | ADMIN | query | 200 `TransactionPageResponse` | Paged global ledger |
| PUT | `/api/admin/accounts/{accountId}/freeze` | ADMIN | path | 200 `AdminAccountResponse` | ACTIVE -> FROZEN; invalid state -> 409 |
| PUT | `/api/admin/accounts/{accountId}/unfreeze` | ADMIN | path | 200 `AdminAccountResponse` | FROZEN -> ACTIVE; invalid state -> 409 |
| PUT | `/api/admin/accounts/{accountId}/close` | ADMIN | path | 200 `AdminAccountResponse` | Non-closed -> CLOSED; closed -> 409 |

## 3. Not Implemented — Target Endpoint Additions (Blueprint Only)

> The endpoints in this section do **not** exist in the delivered application. They are recorded as candidates only. KYC must not be implemented before OQ-002 is answered.

### KYC (REQ-005, pending clarification; do not implement before OQ-002)
| Method | Path | Auth | Request (proposed) | Response (proposed) | Validation / Error Behavior |
|---|---|---|---|---|---|
| GET | `/api/customers/me/kyc` | CUSTOMER | none | 200 `KycResponse` | 404 if no submission yet (or 200 empty status; decide in impl) |
| POST | `/api/customers/me/kyc` | CUSTOMER | `KycSubmitRequest` (fields TBD) | 201/200 `KycResponse` | Required KYC fields; reject invalid/duplicate pending rules; 400/409 |
| GET | `/api/admin/kyc` | ADMIN | optional status/page filters | 200 `KycPageResponse` | Paged list |
| GET | `/api/admin/kyc/{kycId}` | ADMIN | path | 200 `KycResponse` | 404 if missing |
| PUT | `/api/admin/kyc/{kycId}/approve` | ADMIN | `{reviewNote?}` | 200 `KycResponse` | Only PENDING -> APPROVED; invalid state 409 |
| PUT | `/api/admin/kyc/{kycId}/reject` | ADMIN | `{reviewNote?}` | 200 `KycResponse` | Only PENDING -> REJECTED; note may be required |

### Hardening/Support Endpoints (optional, only if approved)
| Method | Path | Auth | Purpose | Notes |
|---|---|---|---|---|
| POST | `/api/auth/logout` | Bearer | Server-side token revocation | Only if token blacklist/jti store added; otherwise client-side logout is sufficient |
| GET | `/api/health` | Public/Internal | Ops health check | Nice-to-have; not professor-required |

## 4. DTO Contract Summary (Current)
- `AuthResponse`: `token`, `tokenType`, `expiresInMs`
- `AccountResponse`: id, accountNumber, type, balance, status, timestamps
- `TransferResponse`: source/destination refs+ids+numbers, amount, before/after balances, description
- `TransactionResponse`: id, referenceNumber, accountId, relatedAccountId, type, amount, balanceBefore/After, description, createdAt
- `TransactionPageResponse`: items + page metadata
- `AdminAccountResponse`/`AdminCustomerResponse`: admin list/detail views

## 5. API Non-Functional Requirements
- No endpoint may expose password hashes, JWT secrets, or stack traces.
- All money-moving endpoints must be transactional and idempotency-safe where feasible.
- Ownership checks must not leak other customers' resource existence (normalize 404/403 policy).
- Input validation at DTO boundary; business-rule validation in services.
- Admin endpoints require ADMIN role; customer endpoints require authenticated principal and ownership checks.
- Pagination capped server-side (`MAX_PAGE_SIZE=100` already used).

## 6. Compatibility Notes
- Existing frontend (`kbank-ui`) uses only login/me/admin endpoints; it must be extended for customer transfer/profile/history/KYC flows.
- Existing Thymeleaf web JS uses the same REST API; preserve API compatibility where possible.
- Deposit/withdraw behavior unchanged at API contract level; server now locks account rows during these operations for consistent balance snapshots under concurrency.

## 7. Implementation Status (Step 8 verification)

- All endpoints in �2 are implemented and covered by automated tests and/or the 101-check manual smoke run.
- Endpoints in �3 are **not implemented**. No KYC model, migration, service, controller or UI exists.
- POST /api/auth/logout is not implemented; logout is client-side only.
- The transfer operation requires confirmation in the JavaFX and web UIs; the API remains the authoritative boundary.
- PUT /api/admin/accounts/{accountId}/close is permitted for any non-closed account per current contract (including non-zero balance). This is an intentional contract as-built and is flagged in docs/QA_REPORT.md as a financial-integrity/product risk.

## 8. Dated Didit KYC Planning Clarification (2026-12-15) — NOT IMPLEMENTED

- The instructor confirmed **Didit** as the required KYC provider. The KYC table in §3 remains a historical, superseded candidate blueprint; none of its endpoints exist.
- **No Didit endpoint is implemented.** No controller, DTO, service, migration, account, credential, webhook, session or test was created.
- Authoritative plan: `docs/DIDIT_KYC_INTEGRATION_PLAN.md`.
- Backend-owned integration: the Spring Boot service holds the Didit API key, creates/reuses sessions, verifies webhooks, retrieves decisions, and persists only a minimal local status summary. JavaFX receives only the hosted verification URL and backend status.

### Proposed endpoints (planned only)

| Method | Path | Auth | Purpose / Notes |
|---|---|---|---|
| GET | `/api/kyc/status` | Bearer CUSTOMER | Returns local verification status, session reference, expiry, safe status message; no Didit token or raw decision/PII |
| POST | `/api/kyc/session` | Bearer CUSTOMER | Starts or continues a Didit session; backend derives `vendor_data` from the authenticated immutable user/customer ID and calls `POST https://verification.didit.me/v3/session/` |
| POST | `/api/kyc/refresh` | Bearer CUSTOMER | Backend re-fetches `GET /v3/session/{session_id}/decision/` and reconciles local state |
| GET | `/api/admin/kyc` | Bearer ADMIN | Optional read-only paged status list; no manual approve/reject by default |
| GET | `/api/admin/kyc/{verificationId}` | Bearer ADMIN | Optional read-only detail; no raw Didit decision body or document data |
| POST | `/api/webhooks/didit` | Public, HMAC-verified | Signed Didit webhook receiver; the only planned unauthenticated route |

The older manual `PUT /api/admin/kyc/{kycId}/approve` and `reject` candidates in §3 are **not authorized by this clarification** and remain unimplemented.

### Request/response boundary

- Client-supplied `userId`, `customerId`, role, session ID or Didit status is never trusted.
- `session_token` and `x-api-key` never leave the backend; JavaFX opens only the hosted `url` in the system browser.
- Local status changes only from a verified webhook or backend decision retrieval. A browser redirect or hosted success screen is not authorization.
- Webhook security: require `X-Timestamp` within 300 seconds; prefer `X-Signature-V2` HMAC-SHA256 with constant-time comparison and rotation headers; dedupe by `event_id` and `(session_id, status, webhook_type)`; reject foreign `application_id`; re-fetch decisions to handle out-of-order delivery; return 2xx quickly and never log the body.

### Configuration names only (no values)

`DIDIT_API_KEY`, `DIDIT_WORKFLOW_ID`, `DIDIT_WEBHOOK_SECRET`, `DIDIT_ENVIRONMENT`, `DIDIT_APPLICATION_ID`, `DIDIT_KYC_ENABLED`, `DIDIT_KYC_GATE_ENABLED`, `DIDIT_BASE_URL`, `DIDIT_SESSION_EXPIRATION_SECONDS`, `DIDIT_CALLBACK_URL`, `DIDIT_WEBHOOK_URL`, `DIDIT_SANDBOX_SCENARIO`.

### Test plan reference

Planned cases DK-01..DK-15 are in `docs/TEST_PLAN.md` §13 and `docs/DIDIT_KYC_INTEGRATION_PLAN.md` §9. Sandbox-only: `sk_test_`, sandbox workflow, Didit sample documents and scenarios; no live keys or real identity documents. Existing API contracts remain unchanged; no tests were executed for Didit.