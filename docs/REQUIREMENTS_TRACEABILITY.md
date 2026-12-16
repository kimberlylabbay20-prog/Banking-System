# K BANK — Requirements Traceability

## Document Control
- Project: K BANK (ITB 152)
- Status: **Final traceability (as-built), verified 2026-12-14**
- Rule: No requirement is omitted or silently reinterpreted. "Implemented" means code exists **and** passing evidence exists. REQ-003 remains open; REQ-005 provider is confirmed as **Didit**, but implementation has not started.
- Dated clarification (2026-12-15): the instructor confirmed Didit as the required KYC provider. See §6 below and `docs/DIDIT_KYC_INTEGRATION_PLAN.md`. Historical implementation evidence above is preserved.
- Evidence baseline: backend 88/0/0, UI 164/0/0, manual API smoke 101/101 (`docs/QA_REPORT.md`).

## Traceability Matrix

| ID | Requirement (as stated) | Description / Interpretation Boundary | Verified Implementation Evidence | Status | Implementation Location | Acceptance Criteria | Tests / Results (actual) |
|---|---|---|---|---|---|---|---|
| REQ-001 | Backend API | Separate backend service exposing banking operations over REST/JSON; no unverified protocols invented. | Spring Boot app; controllers `AuthController`, `MeController`, `CustomerController`, `AccountController`, `TransactionController`, `TransferController`, `AdminController`, `PageController`; services/repos/DTOs; Flyway/PostgreSQL. | **Implemented** | `kbank-backend/src/main/java/com/kbank/{controller,service,repository,security,dto}/*`; `application.properties` | All required actions available via authenticated/authorized REST endpoints; consistent JSON errors; no stack traces/secrets leaked; runs against PostgreSQL. | Backend suite **88 run / 0 failures / 0 errors / 0 skipped**; smoke **101/101** incl. 400/401/403/404/405/409/415 and no-leakage checks. |
| REQ-002 | Native Frontend | Native desktop frontend; JavaFX is the chosen native client. Role coverage needs instructor sign-off. | JavaFX 21.0.6 app (`KBankUiApplication`/`MainApp`) with `LoginScreen`, **customer** `CustomerLayout` (dashboard, accounts, details, deposit/withdraw, transfer, history, profile) and **admin** `AdminLayout` (dashboard, customers, accounts, transactions, details, status actions); `HttpClient` `ApiClient`; in-memory session. | **Implemented (customer + admin)** | `kbank-ui/src/main/java/com/kbank/ui/*` | Native app launches, authenticates against the API, supports required role flows, handles loading/empty/error states, no fake actions. | UI suite **164 run / 0 failures / 0 errors / 0 skipped**; app launches and renders with 0 CSS warnings; live click-through blocked by desktop focus contention (documented, not claimed as passed). |
| REQ-003 | SQL/database requirement; handwritten note to be clarified | SQL database is required; the exact deliverable format is unclear. Do not assume beyond SQL/PostgreSQL/JDBC/Flyway. | PostgreSQL + Flyway SQL migrations `V1`–`V5`; JDBC `NamedParameterJdbcTemplate` repositories; `NUMERIC(19,2)`; constraints/FKs/CHECKs/indexes/immutability trigger; `docker-compose.yml` (`postgres:17-alpine`). | **Technically implemented / NEEDS CLARIFICATION** | `kbank-backend/src/main/resources/db/migration/*`, `repository/Jdbc*Repository.java`, `application.properties`, `docker-compose.yml` | Instructor-confirmed SQL deliverable is present; schema enforces integrity; migrations reproducible; app persists through SQL. | Integration tests exercise DB behaviour incl. constraints, rollback, immutability and concurrency; fresh DBs migrated V1–V5 in automated and manual runs. Formal SQL artifact (ERD/report) still pending clarification (OQ-001). |
| REQ-004 | Online transactions, with fund transfer appearing to be the example | Fund transfer is the explicit example and mandatory minimum; broader "online transactions" scope unconfirmed. | `POST /api/transfers` + `TransferService` (ownership, amount rules, ordered `FOR UPDATE` locks, conditional debit/credit, dual ledger rows); row-locked deposit/withdraw; JavaFX + web transfer UIs. | **Implemented (transfer, deposit, withdraw)** | `controller/TransferController.java`, `service/TransferService.java`, `service/TransactionService.java`, `repository/JdbcAccountRepository.java`, `repository/JdbcTransactionRepository.java`, JavaFX `CustomerTransferScreen`/`MoneyOperationDialog` | Authenticated customer can move funds with atomic debit/credit, insufficient-balance/invalid-state handling, immutable records, confirmation and visible history. | `TransferIntegrationTest`, `TransactionIntegrationTest`, `TransactionIntegrityIntegrationTest`, `ConcurrencyIntegrityIntegrationTest` pass; smoke covers transfer/deposit/withdraw and rollback scenarios. Broader online transaction types pending OQ-003. |
| REQ-005 | KYC via Didit; workflow/gate decisions pending | Instructor confirmed **Didit** as the required provider on 2026-12-15. Scope is no longer provider-undefined, but workflow selection, gate policy and admin-review policy remain decisions. No silent reinterpretation and no fake KYC. | No KYC entities, fields, endpoints, templates, JavaFX screens or migrations exist. Integration is planned only in `docs/DIDIT_KYC_INTEGRATION_PLAN.md`. | **Not implemented / provider confirmed** | None | Didit-backed user verification in sandbox: backend-owned key/session/webhook/decision handling, hosted verification URL opened by JavaFX, verified local status, authorization preserved, and planned tests passed. | **No Didit tests executed**; no API call, session, webhook, migration, account, credential or screen created. Planned matrix: `docs/TEST_PLAN.md` §13 and plan §9. |

## Supporting Evidence Index
- Backend stack/config: `kbank-backend/pom.xml`, `kbank-backend/src/main/resources/application.properties`
- Security: `SecurityConfig.java`, `JwtService.java`, `JwtAuthenticationFilter.java`, `SecurityUserDetails.java`
- Core money flows: `AccountService.java`, `TransactionService.java`, `TransferService.java`, `JdbcAccountRepository.java`, `JdbcTransactionRepository.java`
- Schema: `db/migration/V1__create_users.sql` … `V5__create_indexes.sql`
- Native UI: `kbank-ui/pom.xml`, `kbank-ui/src/main/java/com/kbank/ui/*` (customer and admin screens)
- Legacy placeholder (not delivered): `KBank/src/main/java/com/kbank/Main.java`
- Tests: `kbank-backend/src/test/java/com/kbank/*` (13 classes), `kbank-ui/src/test/java/com/kbank/ui/*` (18 classes)
- Execution evidence: `docs/QA_REPORT.md`, `docs/TEST_PLAN.md`

## Requirement Status Summary
| Requirement | Status | Blocking Item |
|---|---|---|
| REQ-001 Backend API | Implemented | — |
| REQ-002 Native Frontend | Implemented (customer + admin) | Instructor confirmation of role coverage; manual click-through sign-off |
| REQ-003 SQL/database | Technically implemented | OQ-001 deliverable format |
| REQ-004 Online transactions (transfer) | Implemented | OQ-003 broader scope |
| REQ-005 KYC via Didit | Not implemented; provider confirmed 2026-12-15 | OQ-002 workflow/gate/admin-review decisions; sandbox credentials |

## Open Traceability Gaps
- REQ-003 deliverable format (exact handwritten note) — OQ-001.
- REQ-005 provider answered: **Didit** (2026-12-15). Remaining OQ-002 decisions: workflow features, KYC gate policy, and whether admin manual review is required.
- REQ-004 scope beyond transfer/deposit/withdraw — OQ-003.
- REQ-002 role coverage and whether Thymeleaf is required as supplemental — OQ-004.
- Final deliverable module set (including whether legacy `KBank/` is required) — OQ-005.
## Step 6C Dashboard Evidence (2026-12-15)
- Requirement linkage: REQ-002 native customer frontend (dashboard/navigation) and REQ-004 visible recent online transactions. No new requirement or KYC scope was introduced.
- Implemented evidence: `CustomerDashboardScreen`/`CustomerDashboardModel` show real profile identity, real account list, CLOSED-aware available balance, and merged recent transactions; navigation reuses `CustomerLayout` callbacks to My Accounts, Fund Transfer, Transactions, and My Profile.
- API evidence: existing `ApiClient.getMyProfile`, `getMyAccounts`, and `getAccountTransactions` only; no new HTTP logic, endpoint, or backend contract change.
- Test evidence: `kbank-ui` suite **177 run / 0 failures / 0 errors / 0 skipped** (up from baseline 164). `CustomerDashboardModelTest` 22 tests.
- Not verified: live backend/PostgreSQL rendering and JavaFX click-through (environment limitations unchanged from Step 8).

## 6. Dated Didit KYC Planning Clarification (2026-12-15)

- REQ-005 now has a confirmed provider: **Didit**. Earlier "scope undefined" text is historical and superseded only on the provider question.
- **Implementation status remains NOT IMPLEMENTED.** No Didit API call, workflow, session, webhook, migration, screen, account, credential or secret was created.
- Authoritative plan: `docs/DIDIT_KYC_INTEGRATION_PLAN.md`. This matrix links REQ-005 to that plan and to `docs/TEST_PLAN.md` §13.
- Planned architecture: backend owns `DIDIT_API_KEY` and all `x-api-key` calls; JavaFX receives only the hosted verification URL and displays backend-sourced status. The desktop app never receives an API key or session token.
- Planned API surface: `GET /api/kyc/status`, `POST /api/kyc/session`, `POST /api/kyc/refresh`, optional admin read routes, and public HMAC-verified `POST /api/webhooks/didit`.
- Planned database additions: a KYC verification/session table and a webhook-event dedupe table in a new forward-only migration after V5; no change to `users.status`, roles, accounts, or transaction schema without explicit approval.
- Sandbox-only: use `DIDIT_ENVIRONMENT=sandbox`, a sandbox workflow, `sk_test_...`, Didit sample documents and deterministic scenarios; no live keys or real identity documents.
- Remaining decisions: workflow features, observational vs enforced KYC gate, admin manual-review need, webhook destination, and KYC migration dialect (current deployed DB is PostgreSQL; a separate instructor clarification mentioned SQL Server/T-SQL).
