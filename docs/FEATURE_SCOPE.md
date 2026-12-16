# K BANK — Feature Scope

## Document Control
- Project: K BANK (ITB 152)
- Status: **Final scope (as-built) verified against the implementation, 2026-12-14**
- Inputs: Instructor requirements (REQ-001..REQ-005), audit findings, Step 8 QA evidence (`docs/QA_REPORT.md`)

## 1. Confirmed Mandatory Features
These are mandatory by explicit requirement or by direct evidence of the stated example.

| Scope Item | Req | Status | Rationale / Evidence | Remaining Work |
|---|---|---|---|---|
| Backend REST API for banking operations | REQ-001 | **Implemented** | `kbank-backend` controllers/services/repos; 88 backend tests pass; 101/101 API smoke checks | None for current scope |
| Native desktop frontend | REQ-002 | **Implemented (JavaFX, customer + admin)** | `kbank-ui` ships customer and admin shells, wired to the real API; 164 UI tests pass | Instructor confirmation of role coverage; live click-through sign-off |
| SQL/database persistence | REQ-003 | **Implemented; deliverable format pending clarification** | PostgreSQL + Flyway `V1`–`V5` + JDBC SQL repositories; `NUMERIC(19,2)`; constraints/FKs/immutability trigger | Produce whatever artifact the handwritten note requires (ERD/scripts/report) |
| Online transaction: fund transfer | REQ-004 | **Implemented** | `POST /api/transfers`, atomic ordered-lock debit/credit, dual ledger rows, UI (JavaFX + web), tests | Confirm whether additional online transaction types are required |
| KYC capability via Didit | REQ-005 | **Confirmed requirement — not implemented** | Provider confirmed as Didit on 2026-12-15; no schema/API/UI/tests found, and none were invented | Approve and execute `docs/DIDIT_KYC_INTEGRATION_PLAN.md` |
| Authentication and role-based access | REQ-001/REQ-002 | **Implemented** | BCrypt, stateless JWT, issuer/audience/expiry validation, `/api/admin/**` ADMIN gate, 401/403 behaviour | Token revocation and login throttling remain open |
| Transaction integrity and history | REQ-001/REQ-004 | **Implemented** | Row-locked deposit/withdraw snapshots, ordered transfer locks, immutable ledger, history/pagination | Optional DB `balance >= 0` constraint |

## 2. Supporting Features (Implemented)
| Feature | Req Support | Status | Evidence |
|---|---|---|---|
| User registration/login | REQ-001/002 | Implemented | `/api/auth/*`, `AuthIntegrationTest`, smoke |
| Logout | REQ-001/002 | Implemented client-side only | UI clears in-memory/local state; no server revocation |
| Customer profile view/update | REQ-001 | Implemented | `/api/customers/me` GET/PUT, smoke |
| Account create/list/detail/balance | REQ-001/004 | Implemented | `/api/accounts*`, `AccountIntegrationTest`, smoke |
| Deposit/withdraw | REQ-004 support | Implemented | `TransactionService` (row-locked), `TransactionIntegrationTest`, smoke |
| Transfer | REQ-004 | Implemented | `TransferService`, `TransferIntegrationTest`, smoke |
| Transaction history (customer/admin) | REQ-004 support | Implemented | `/api/accounts/{id}/transactions`, `/api/admin/transactions`, `TransactionHistoryIntegrationTest` |
| Admin account status management | REQ-001 support | Implemented | freeze/unfreeze/close, `AdminIntegrationTest`, smoke |
| Admin customer/account monitoring | REQ-001 support | Implemented | admin list/detail endpoints |
| Validation/error handling | REQ-001/002 | Implemented | `GlobalExceptionHandler` incl. 400/401/403/404/405/409/415, regression tests |
| Immutable transaction ledger | REQ-001/004 | Implemented | DB trigger; `TransactionIntegrityIntegrationTest` |
| Concurrency safety | REQ-004 support | Implemented | `ConcurrencyIntegrityIntegrationTest` |
| JavaFX customer flows | REQ-002/004 | Implemented | dashboard/accounts/details/deposit/withdraw/transfer/history/profile screens |
| JavaFX admin flows | REQ-002 | Implemented | dashboard/customers/accounts/transactions/status actions |
| Web UI (supplemental) | Support | Implemented | Thymeleaf shells + static JS using the same API |
| Audit logging (admin/money/security events) | Security/support | **Not implemented** | No audit table/service |
| Login throttling/lockout | Security | **Not implemented** | No rate limiter; accepted risk |
| Server-side token revocation | Security | **Not implemented** | Stateless JWT; client-side logout only |

## 3. Optional Features (Not Implemented — Only If Time/Confirmation Allows)
| Feature | Why Optional | Status |
|---|---|---|
| Password change/reset flow | Not stated by instructor | Not implemented |
| Email/SMS notifications | Not stated; external dependency | Not implemented |
| Account statements/export (PDF/CSV) | Not stated | Not implemented |
| Dashboard analytics charts | Not stated; avoid fake charts | Not implemented |
| Profile avatar/photo | Not stated | Not implemented |
| Dark mode/theme switch | Not stated; conflicts with navy/white direction | Not implemented |
| Dockerized full-stack one-command demo | Helpful | DB Compose exists; full-stack packaging not provided |

## 4. Features Requiring Instructor Clarification (Unresolved)
| Item | Req | Clarification Needed | Current Impact |
|---|---|---|---|
| SQL handwritten note exact meaning | REQ-003 | Deliverable type (plain SQL/JDBC proof, ERD, SQL scripts, DBMS choice, normalization) | Implementation is present; the formal artifact is not confirmed |
| KYC implementation scope | REQ-005 | Didit workflow features, KYC gate policy, webhook actions and JavaFX status UX | KYC remains unimplemented; provider is confirmed; no fake KYC added. See `docs/DIDIT_KYC_INTEGRATION_PLAN.md` |
| "Online transactions" scope beyond transfer | REQ-004 | Transfer only or additional types (bill pay, scheduled transfer, etc.) | Transfer, deposit and withdraw are implemented; broader scope unconfirmed |
| Native frontend coverage | REQ-002 | Must JavaFX cover customer + admin; is Thymeleaf acceptable/required as supplemental? | Both roles are implemented in JavaFX; instructor sign-off still pending |
| Final deliverable modules | Project scope | Include legacy `KBank/` or only `kbank-backend` + `kbank-ui`? | Active deliverables are backend + UI; legacy module is excluded in practice |

## 5. Explicitly Excluded Features
- Rewriting the system into a different stack/framework (Node, .NET, web SPA).
- Third-party KYC providers other than the now-required Didit integration; credit scoring and government ID verification outside the Didit workflow remain excluded.
- Real payment rails, card processing, interbank settlement or external core-banking integration.
- Cryptocurrency/wallet features.
- AI chatbot/financial advice features.
- Fake dashboards/charts/notifications/data.
- Destructive data-reset/admin "god mode" operations that are not audited.
- MFA/biometrics/SMS OTP unless explicitly requested (future recommendation only).

## 6. Scope Boundaries / Assumptions
- Fund transfer is the confirmed REQ-004 deliverable; deposit/withdraw are also implemented.
- REQ-003 is technically satisfied by SQL/PostgreSQL/Flyway/JDBC, but not formally closed until the handwritten note is clarified.
- REQ-005 is mandatory and its provider is confirmed as **Didit**, but it is **not implemented**; implementation must follow the dated plan in `docs/DIDIT_KYC_INTEGRATION_PLAN.md`.
- The native frontend is the JavaFX client. The Thymeleaf web UI is supplemental and is not counted as the native frontend.
- Legacy `KBank/` is not the delivery vehicle.
- "Implemented" in this document means code exists and passing automated tests or manual smoke evidence exist; see `docs/QA_REPORT.md` for the evidence index.

## 7. Dated Clarification (2026-12-15) — Didit Is Confirmed

- REQ-005 now has a confirmed provider: **Didit**. Earlier references to "KYC scope undefined" are historical and are superseded only on the provider/scope question.
- This document remains an as-built record: KYC is still **not implemented**, and no KYC screens, endpoints, migrations, accounts, credentials, or test results are claimed.
- The approved planning artifact is `docs/DIDIT_KYC_INTEGRATION_PLAN.md`. No implementation was performed while preparing it.
