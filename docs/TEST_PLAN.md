# K BANK — Test Plan

## Document Control
- Project: K BANK (ITB 152)
- Status: **Final Step 8 execution record (2026-12-14)**
- Scope: Unit, integration, security, transaction-integrity, and UI verification for the as-built system
- Evidence report: `docs/QA_REPORT.md`

## 1. Test Strategy
- Test pyramid: unit (fast) > integration (API+DB) > E2E/manual UI smoke.
- Prioritize money movement, authz, and data integrity.
- Every critical defect fixed in Step 8 has a regression test or documented verification.
- Use existing stack: JUnit 5, Spring Boot test, Testcontainers PostgreSQL, JavaFX UI unit tests.
- No destructive/external tests against real systems.

## 2. Current Test Baseline (Executed)

| Suite | Evidence | Status |
|---|---|---|
| Backend tests (13 classes: 12 `*IntegrationTest` + context test) | `kbank-backend/src/test/java/com/kbank/` incl. auth, ownership, transfer, integrity, concurrency, admin, errors | **PASS** — 88 run, 0 failures, 0 errors, 0 skipped (2026-12-14) |
| UI tests (18 classes) | `kbank-ui/src/test/java/com/kbank/ui/` | **PASS** — 164 run, 0 failures, 0 errors, 0 skipped (2026-12-14) |
| Manual API smoke | `kbank-smoke.ps1` against the packaged JAR and fresh DB | **PASS** — 101/101 checks (2026-12-14) |

## 3. Test Matrix by Requirement

| Req | Test Coverage | Result |
|---|---|---|
| REQ-001 Backend API | API contract/integration for all endpoints, validation, error mapping, auth | **Pass** (automated + smoke) |
| REQ-002 Native Frontend | JavaFX UI tests + manual smoke; role routing; no dead actions | **Pass (automated/review)**; live click-through login blocked by desktop focus contention |
| REQ-003 SQL/DB | Flyway migration, constraints, FK/unique/check, immutability trigger | **Pass** for V1–V5; DB-006 (`balance >= 0`) not implemented |
| REQ-004 Online transactions | Transfer happy/edge/concurrency/integrity | **Pass** |
| REQ-005 KYC via Didit | Session creation, webhook HMAC, decision retrieval, UI status/actions, authorization | **Not run** — provider confirmed as Didit on 2026-12-15; implementation not started. Planned cases are in §13. |

## 4. Unit Test Cases (Target/Actual)

| ID | Component | Case | Expected | Actual (2026-12-14) |
|---|---|---|---|---|
| UT-001 | JwtService | valid/expired/malformed/tampered token | accept only valid token | **Covered/Pass** (`AuthSecurityIntegrationTest`: expired, wrong audience; service validation) |
| UT-002 | DTO validation | register/login/transfer/deposit/withdraw invalid fields | 400 with field-safe errors | **Pass** |
| UT-003 | Money rules | zero/negative/over-precision/too-large amounts | rejected | **Pass** |
| UT-004 | Role/ownership rules | customer accessing admin/other account | 403/404 as specified | **Pass** (404 for owned-resource hiding) |
| UT-005 | UI API mapping | JSON/error mapping in `ApiClient` | typed result or user-safe `ApiException` | **Pass** (`ApiClientCustomerHttpTest`, `ApiErrorMappingTest`, `JsonMappingTest`) |
| UT-006 | UI formatters/state | money/date/status rendering; logout clears state | correct display; no token retained | **Pass** (`TransactionDisplayTest`, `SessionRoleTest`, `ApplicationStateTest`, etc.) |

## 5. Integration Test Cases (API + DB)

| ID | Flow | Case | Expected | Actual (2026-12-14) |
|---|---|---|---|---|
| IT-001 | Auth | register success/duplicate/invalid password | 200/201 or 4xx as designed; no duplicate user | **Pass** |
| IT-002 | Auth | login success/wrong password/disabled user | token only on valid active credentials | **Pass** |
| IT-003 | Profile | get/update own profile | 200; validation enforced | **Pass** |
| IT-004 | Accounts | create/list/detail/balance own accounts | correct ownership-scoped data | **Pass** |
| IT-005 | Deposit | valid deposit | balance+ledger updated atomically | **Pass** |
| IT-006 | Withdraw | sufficient/insufficient/frozen/closed | success or 409/4xx; no negative balance | **Pass** |
| IT-007 | Transfer | valid transfer | 2 ledger entries, balances consistent | **Pass** |
| IT-008 | Transfer | same account/insufficient/frozen/closed/not-owned source | rejected; no partial mutation | **Pass** |
| IT-009 | History | pagination/ownership/detail 404-vs-403 policy | own rows only; no existence leak | **Pass** (404 for non-owned) |
| IT-010 | Admin | list/freeze/unfreeze/close/invalid transitions | state machine enforced | **Pass**; 415/405 regression added and passing |

## 6. Database Migration / Schema Tests

| ID | Case | Expected | Actual (2026-12-14) |
|---|---|---|---|
| DB-001 | Flyway clean migrate V1-V5 | migrations apply in order | **Pass** (fresh `kbank_test` and `kbank_manual`) |
| DB-002 | Unique constraints | duplicate username/email/account_number/reference rejected | **Pass** (constraints present; duplicate user/account behavior exercised) |
| DB-003 | Money type | balances/amounts stored as `NUMERIC(19,2)` | **Pass** (schema + tests) |
| DB-004 | FK integrity | orphan customer/account/transaction prevented | **Pass** (FK RESTRICT present) |
| DB-005 | Immutability trigger | UPDATE/DELETE on transactions fails | **Pass** (`TransactionIntegrityIntegrationTest`) |
| DB-006 | Balance non-negative (target V6) | negative balance insert/update rejected | **Not implemented** (service-level prevention only) |
| DB-007 | KYC migration (planned) | applies and enforces status/ownership constraints | **Not run** (no KYC migration; Didit provider confirmed 2026-12-15) |

## 7. Security Test Cases

| ID | Case | Expected | Actual (2026-12-14) |
|---|---|---|---|
| SEC-001 | No token / invalid token | 401 | **Pass** |
| SEC-002 | Customer calls admin endpoint | 403 | **Pass** |
| SEC-003 | Access other customer's account/transaction | 404 (or consistent deny) without data | **Pass** (404) |
| SEC-004 | SQL injection payload in login/transfer fields | treated as data; no SQL error leak | **Pass** (parameterized JDBC + smoke invalid/malformed cases; no injection-specific payload suite) |
| SEC-005 | Error responses | no stack trace/SQL/secrets | **Pass** |
| SEC-006 | Secret/config hygiene | no default JWT secret accepted outside dev; no secrets in logs | **Partial** — JWT service rejects short/missing secret and warns on default; `.env` contains real-looking local secrets and must not be distributed |
| SEC-007 | Login brute-force throttling | rate-limited/locked per policy | **Not implemented** |

## 8. Transaction Integrity / Concurrency Tests

| ID | Case | Expected | Actual (2026-12-14) |
|---|---|---|---|
| TX-001 | Transfer atomicity | debit+credit+ledger commit together or all rollback | **Pass** |
| TX-002 | Concurrent transfers (same source) | no lost update/negative balance | **Pass** (`overlappingCrossTransfersDoNotDeadlockAndKeepBalancesConsistent`) |
| TX-003 | Concurrent withdrawals | only valid withdrawals succeed; balance consistent | **Pass** (`concurrentWithdrawalsCannotMakeBalanceNegative`) |
| TX-004 | Deposit + withdraw race | final balance matches serializable outcome | **Not directly covered** (related atomic/rollback/concurrency tests pass) |
| TX-005 | Duplicate submit | single transaction recorded (UI guard/idempotency) | **Pass (UI guard only)**; no API idempotency key |

## 9. Manual UI Test Cases (JavaFX)

| ID | Case | Expected | Actual (2026-12-14) |
|---|---|---|---|
| UI-001 | Login valid/invalid/locked | correct routing or safe error | **Blocked for live click-through** (desktop focus contention). API smoke + UI tests cover login logic. |
| UI-002 | Customer dashboard/accounts load | real data, loading/empty states | **Review/automated pass**; launch verified |
| UI-003 | Transfer flow | confirmation, success, refreshed balance/history | **Review/automated pass**; live click-through not completed |
| UI-004 | Admin freeze/unfreeze/close | confirmation, status updates, reflected in UI | **Review/automated pass** |
| UI-005 | Invalid form inputs | inline validation, no crash | **Pass (automated)**; visual confirmation pending |
| UI-006 | Logout/session expiry | token cleared, returns to login | **Pass (automated/review)** |
| UI-007 | KYC flow (planned) | Didit start/status/refresh actions in JavaFX | **N/A** (Didit confirmed; KYC not implemented) |

## 10. Test Environment & Execution
- Backend: `cd kbank-backend; mvn test` (Testcontainers/Docker required for integration tests).
- If Docker is unavailable, set `KBANK_TEST_DB_URL`, `KBANK_TEST_DB_USERNAME`, `KBANK_TEST_DB_PASSWORD` to run the same suite against an external PostgreSQL (see `TestDatabase` and `docs/QA_REPORT.md` §3). The default Testcontainers path is unchanged.
- UI: `cd kbank-ui; mvn test`.
- Manual JavaFX smoke: run backend + DB, then `mvn javafx:run` in `kbank-ui`.
- Manual API smoke (recorded): `kbank-smoke.ps1` against packaged JAR on fresh `kbank_manual` DB.
- Evidence to capture: surefire XML/TXT, test summary, screenshots for UI smoke, migration result.

## 11. Exit Criteria
- All REQ-001/REQ-002/REQ-004 critical tests pass. **Met for implemented scope** (with UI live click-through noted as blocked/manual-review).
- REQ-003 deliverable confirmed and DB migration/tests pass. **Partially met** — migrations/tests pass; handwritten-note deliverable format still needs instructor confirmation.
- REQ-005 tests defined and pass. **Not met** — provider confirmed as Didit, tests planned only; no implementation executed.
- No unresolved High security/integrity defect. **Met** (DEF-01 fixed; remaining items are documented risks/gaps).
- Test reports available for submission. **Met** (`docs/QA_REPORT.md` + referenced logs).

## 12. Actual Results (2026-12-14)
- Backend: `Tests run: 88, Failures: 0, Errors: 0, Skipped: 0` (`BUILD SUCCESS`).
- UI: `Tests run: 164, Failures: 0, Errors: 0, Skipped: 0` (`BUILD SUCCESS`).
- Manual API smoke: `SMOKE SUMMARY pass=101 fail=0`.
- Fixed defects: 415/405 mapped to 500 (fixed), JavaFX CSS BOM broke theme (fixed), web transfer missing confirmation (fixed).
- Blocked: live JavaFX click-through login due to desktop focus contention; browser E2E and visual pixel sign-off.
- Not tested/implemented: KYC (REQ-005), TX-004 dedicated mixed-race case, DB-006, SEC-007 rate limiting.

## 13. Planned Didit KYC Tests (added 2026-12-15; not executed)

These cases are **plans only**. They must not be reported as passing until the implementation exists and commands/evidence are recorded in a later dated report.

| ID | Layer | Case | Expected | Status |
|---|---|---|---|---|
| DK-01 | Config | Sandbox key/workflow/webhook secret absent | App starts without exposing or logging secrets; KYC endpoints return safe configuration error | Planned |
| DK-02 | API auth | CUSTOMER starts Didit session for own account only | 200 with hosted URL/session id; token owner bound to `vendor_data` | Planned |
| DK-03 | API auth | Other customer/admin attempts session for another customer | 403/404 with no session created | Planned |
| DK-04 | Idempotency | Repeated session start while unfinished | Reuses existing Didit session; no duplicate pending session | Planned |
| DK-05 | Webhook | Valid `X-Signature-V2` within 5-minute window | 2xx, event recorded idempotently by `event_id` | Planned |
| DK-06 | Webhook | Invalid/stale signature or missing `-Previous` rotation header case | 401; no state change | Planned |
| DK-07 | Webhook | Out-of-order `Approved` then older `In Progress` | Newer status retained; decision re-fetched if needed | Planned |
| DK-08 | Decision | Sandbox `approve` scenario | Customer KYC status becomes VERIFIED via real decision API/webhook | Planned |
| DK-09 | Decision | `decline_aml_hit`, `decline_document_expired`, `review_aml_possible_match` | Statuses DECLINED / IN_REVIEW respectively; no approval | Planned |
| DK-10 | Decision | `Expired`, `Abandoned`, `Kyc Expired`, `Resubmitted` | Correct local state; no premature VERIFIED | Planned |
| DK-11 | UI | Customer dashboard/profile shows status and "Start/Continue verification" action | Real status from backend; no fake success | Planned |
| DK-12 | UI | KYC gate decision | If gate enabled, unverified users cannot create/transfer; if disabled, tests assert documented alternative | Planned |
| DK-13 | Security | No Didit key/secret/session token in logs, UI, repo, or decision text | Secret scan zero; UI shows only safe status fields | Planned |
| DK-14 | Sandbox | Full scenario matrix using Didit sample documents only | No real identity documents or billing used | Planned |
| DK-15 | Regression | Existing backend/UI suites unchanged | Backend 97/0/0 and UI 185/0/0 remain green after KYC merge | Planned |
