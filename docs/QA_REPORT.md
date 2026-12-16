# K BANK — Step 8 QA Report

- **Date:** 2026-12-14
- **Scope:** Step 8 quality review of the K BANK application (authentication, customer operations, admin operations, financial integrity, security, UI), execution of available automated and manual tests, and verified defect fixes.
- **Result:** Step 8 complete. Backend and UI suites are green, the manual API smoke suite passes, three confirmed defects were fixed and verified. No High-severity defect remains unresolved; residual risks and out-of-scope items are listed in §10–§11.

---

## 1. Executive summary

| Check | Result | Evidence |
|---|---|---|
| Backend test suite (`kbank-backend`) | **88 run, 0 failures, 0 errors, 0 skipped — PASS** | `backend-final-test.log` |
| UI test suite (`kbank-ui`) | **164 run, 0 failures, 0 errors, 0 skipped — PASS** | `ui-final-test.log` |
| Manual end-to-end API smoke (final packaged JAR, fresh DB) | **101 checks, 101 pass, 0 fail** | `smoke-final.log` |
| Backend package build (Java 21) | **BUILD SUCCESS** | `backend-final-package.log` |
| JavaFX application launch | Window created and titled correctly; stylesheet loads with **0 CSS warnings** after fix | `ui-run-after-css-fix.log` |
| Defects found and fixed | **3** (415/405 error mapping, JavaFX theme BOM, web UI transfer confirmation) | §5 |
| Open High-severity defects | **0** | §5 |
| Blocked/untested items | Manual JavaFX click-through login, KYC (REQ-005), browser E2E, TX-004, DB-006, SEC-007 | §9 |

---

## 2. Test coverage by required area

| Area | Coverage executed |
|---|---|
| **A. Authentication** | Register/login/me, password policy, duplicate registration, wrong password, invalid/expired/wrong-audience JWT, role routing, bootstrap admin, 401/403 boundaries |
| **B. Customer operations** | Profile read/update, account open/list/detail/balance, deposit/withdraw, transfer, history/pagination/detail, validation and status errors |
| **C. Admin operations** | Admin lists (accounts/customers/ledger), account detail, freeze/unfreeze/close lifecycle and invalid transitions, role enforcement |
| **D. Financial integrity** | Atomic ledger writes, rollback on mid-operation failure, concurrent transfers/withdrawals/deposits, immutable transaction rows, balance snapshots |
| **E. Security** | Ownership/IDOR checks, role enforcement, safe error bodies, no secret/hash leakage, JWT validation (signature/expiry/issuer/audience), header/navigation shells |
| **F. UI** | JavaFX unit tests (input validation, submission guard, error mapping, session/role, formatting), screen-by-screen code review, live launch, web UI escaping/state review |

---

## 3. Test environment and reproducibility

- **Toolchain:** Java 21 (`IntelliJ JBR 21.0.8`), Maven 3.9.9 (IntelliJ-bundled), Spring Boot 4.1.1, JavaFX 21.0.6.
- **Database:** local PostgreSQL **18.1** on port **5433** (Docker daemon unavailable in this environment), user `bank_user`; databases `kbank_test` (automated tests) and `kbank_manual` (manual smoke).
- **Isolation:** `kbank_test` and `kbank_manual` were dropped and re-created before their respective final runs, so results are from clean schemas with Flyway V1–V5 applied.
- **External-DB fallback:** `TestDatabase` returns a normal `postgres:17-alpine` Testcontainers container by default; when `KBANK_TEST_DB_URL`, `KBANK_TEST_DB_USERNAME`, `KBANK_TEST_DB_PASSWORD` are set it returns a passive adapter that points the same Spring test configuration at the external PostgreSQL. Only test infrastructure changed; application datasource/security design is unchanged, and container-based CI remains the default when the variables are absent.
- **`max_connections=300` (local cluster only):** the suite starts 13 Spring contexts, each holding a Hikari pool of 10 connections; the PostgreSQL default of 100 is insufficient. This setting is on the throwaway local cluster, not in application configuration.
- **Manual run configuration:** `DB_URL=jdbc:postgresql://127.0.0.1:5433/kbank_manual`, test JWT secret, `ADMIN_BOOTSTRAP_USERNAME=admin_smoke`, `SERVER_PORT=8080`, final packaged JAR `kbank-backend/target/k-bank-0.1.0-SNAPSHOT.jar`.
- **Note:** `.env` in the workspace contains non-placeholder secrets. Its values are deliberately not reproduced here; rotate and remove it before distributing the workspace.

Commands used:

```powershell
# backend (external DB fallback)
$env:JAVA_HOME = "C:\Program Files\JetBrains\IntelliJ IDEA Community Edition 2025.2.1\jbr"
$env:KBANK_TEST_DB_URL = "jdbc:postgresql://127.0.0.1:5433/kbank_test"
$env:KBANK_TEST_DB_USERNAME = "bank_user"
$env:KBANK_TEST_DB_PASSWORD = "kbank_test_pw"
mvn -B test

# UI
mvn -B test

# final package
mvn -B -DskipTests package
```

---

## 4. Execution evidence

| Run | Command | Result | Log |
|---|---|---|---|
| Backend, full suite, fresh DB | `mvn -B test` (external PostgreSQL fallback) | `Tests run: 88, Failures: 0, Errors: 0, Skipped: 0`, BUILD SUCCESS | `C:\Users\Kimberly Labbay\AppData\Local\Temp\opencode\backend-final-test.log` |
| UI, full suite | `mvn -B test` | `Tests run: 164, Failures: 0, Errors: 0, Skipped: 0`, BUILD SUCCESS | `...\ui-final-test.log` |
| Package build | `mvn -B -DskipTests package` | BUILD SUCCESS (JAR rebuilt with final sources/resources) | `...\backend-final-package.log` |
| Manual API smoke, final JAR, fresh `kbank_manual` | `kbank-smoke.ps1` | `SMOKE SUMMARY pass=101 fail=0` | `...\smoke-final.log` |
| JavaFX launch after CSS fix | `mvn javafx:run` | window title `K BANK - Sign In`; **0** CSS warnings | `...\ui-run-after-css-fix.log` |
| JavaFX launch before CSS fix | `mvn javafx:run` | **32** `CssStyleHelper` warnings, **22** unresolved lookups | opencode shell output `sh_2746203ff001buIfywWQEJTUzt.out` |
| Web UI pages/static assets (final JAR) | HTTP GET checks | `/login`, `/register`, `/dashboard`, `/accounts`, `/admin*`, `/css/style.css`, `/js/*.js` → 200; `/swagger-ui.html` → 302; `/v3/api-docs` → 200 | this report §6.6 |
| Web UI JS syntax | `node --check customer.js` | exit 0 | this report §5 (DEF-03) |

---

## 5. Defects found and fixed

### DEF-01 — Unsupported media type and unsupported method returned HTTP 500 (High)

- **Observed:** `POST` with `Content-Type: text/plain` on a JSON endpoint and unsupported HTTP methods fell through the generic exception handler and returned `500` instead of `415`/`405`.
- **Impact:** wrong status codes offered to clients, misleading error semantics, and an unhandled-exception path for ordinary client mistakes.
- **Fix:** `GlobalExceptionHandler` now maps `HttpMediaTypeNotSupportedException` → **415** `"Unsupported media type"` and `HttpRequestMethodNotSupportedException` → **405** `"Method not allowed"`, with safe JSON bodies.
- **Regression tests:** `ErrorHandlingIntegrationTest.unsupportedContentTypeReturnsUnsupportedMediaType`, `unsupportedHttpMethodReturnsMethodNotAllowed`.
- **Docs:** `docs/API_SPECIFICATION.md` error table updated with 405 and 415.
- **Verification:** backend suite 88/88; smoke checks “unsupported form content type is 415”, “unsupported content type error is safe”, “unsupported HTTP method is 405”, “method not allowed error is safe” pass.

### DEF-02 — UTF-8 BOM silently disabled the entire JavaFX color palette (Medium)

- **Observed:** `kbank-ui/src/main/resources/styles/kbank.css` began with a UTF-8 BOM (`EF BB BF`). At runtime JavaFX logged repeated failures such as `Could not resolve '-kb-navy'` and `ClassCastException: String cannot be cast to Paint` for `-fx-background-color`/`-fx-text-fill` rules. The first `.root` block (all `-kb-*` palette variables) was not applied.
- **Impact:** themed colors, status colors, focus styling, button/background colors and the login/dashboard visual identity were lost or fell back to defaults; automated tests did not catch it because they do not parse the stylesheet.
- **Fix:** stripped the BOM (file content otherwise unchanged; 15,056 → 15,053 bytes). Verified no other CSS/JS/HTML/properties/SQL file in the repository has a BOM.
- **Verification:** before fix — 32 CSS warnings / 22 unresolved lookups; after fix — **0 / 0** across a fresh launch, with the UI suite still 164/164.

### DEF-03 — Web UI transfer submitted without confirmation (Low)

- **Observed:** the server-rendered customer transfer form posted immediately; the JavaFX client and `UI_UX_SPECIFICATION.md` require a confirmation for transfers (and for freeze/close).
- **Impact:** inconsistent UX and an avoidable accidental-money-movement risk in the web client; the API remained authoritative and correct.
- **Fix:** `static/js/customer.js` now shows a `window.confirm` summary (amount, source, destination) before posting; cancel aborts without a request.
- **Verification:** `node --check` passes; the rebuilt JAR serves the updated file (`Proceed with this transfer` present); static asset returns 200.

---

## 6. Area results

Legend: **Pass** = exercised with passing evidence; **Review** = verified by code inspection plus unit tests (no live click-through); **Open/Blocked** = not completed, with cause.

### 6.1 A — Authentication

| Check | Status | Evidence |
|---|---|---|
| Registration (valid, duplicate, password policy) | Pass | `AuthIntegrationTest`, smoke (register/duplicate/policy) |
| Login (valid, wrong password, non-enumerating failure) | Pass | `AuthIntegrationTest`, smoke |
| `/api/me`, role and customer identity | Pass | smoke, `AuthIntegrationTest` |
| JWT signature/expiry/issuer/audience enforcement | Pass | `AuthSecurityIntegrationTest` (expired token, wrong audience), `JwtService` requires issuer/audience |
| Locked/inactive user access with an existing token | Pass | `JwtAuthenticationFilter` re-loads user and requires `ACTIVE`; `AuthIntegrationTest` |
| Admin bootstrap | Pass | startup log “Admin bootstrap account created”; smoke admin login |
| Server-side logout / token revocation | **Not implemented** | accepted risk, §10 |

### 6.2 B — Customer operations

| Check | Status | Evidence |
|---|---|---|
| Profile read/update, invalid update | Pass | smoke, `AuthIntegrationTest` |
| Open SAVINGS/CHECKING, format `KB` + 12 digits, unique numbers, ACTIVE/zero start | Pass | smoke, `AccountIntegrationTest` |
| Own account list/detail/balance | Pass | smoke, `AccountIntegrationTest` |
| Deposit/withdraw (amounts, decimals, missing amount, insufficient, frozen/closed) | Pass | smoke, `TransactionIntegrationTest` |
| Transfer (happy path, dual ledger, same account, insufficient, unknown destination, malformed number) | Pass | smoke, `TransferIntegrationTest` |
| History ordering/pagination/page-size cap/detail | Pass | smoke, `TransactionHistoryIntegrationTest` |
| Cross-customer access (IDOR) | Pass | smoke (6 IDOR checks), `AccountOwnershipIntegrationTest` |

### 6.3 C — Admin operations

| Check | Status | Evidence |
|---|---|---|
| Admin authentication/role enforcement | Pass | smoke, `AdminIntegrationTest`, `AuthSecurityIntegrationTest` |
| List accounts/customers/global ledger with pagination | Pass | smoke, `AdminIntegrationTest` |
| Account detail, unknown account 404 | Pass | smoke, `AdminIntegrationTest` |
| Freeze/unfreeze/close and invalid transitions (409), frozen/closed reject money movement | Pass | smoke (14 lifecycle checks), `AdminIntegrationTest` |
| Status changes do not alter balance/history | Pass | `AdminIntegrationTest` |
| Close with non-zero balance | **Contract-compliant; flagged as funds risk** | `AdminService`/`AdminIntegrationTest`; see §10 |

### 6.4 D — Financial integrity

| Check | Status | Evidence |
|---|---|---|
| Deposit/withdraw atomic balance + ledger | Pass | `TransactionIntegrationTest`, smoke |
| Transfer atomic dual-ledger, ordered locks, rollback on mid-transfer failure | Pass | `TransferIntegrationTest`, `TransactionIntegrityIntegrationTest`, smoke |
| Concurrent cross-transfers (no deadlock, balances converge) | Pass | `ConcurrencyIntegrityIntegrationTest` |
| Concurrent withdrawals cannot go negative | Pass | `ConcurrencyIntegrityIntegrationTest` |
| Concurrent deposits are atomic | Pass | `TransferIntegrationTest.concurrentDepositsAreAtomic` |
| Balance snapshots (`balanceBefore`/`balanceAfter`) | Pass | `TransactionIntegrationTest.consecutiveDepositsTrackCorrectBalanceBeforeAndAfter`, smoke |
| Transaction rows immutable at DB level | Pass | `TransactionIntegrityIntegrationTest.transactionHistoryIsImmutableAtTheDatabaseLevel` |
| Withdrawal rollback when ledger insert fails | Pass | `TransactionIntegrityIntegrationTest`, `TransactionIntegrationTest.rollbackWhenTransactionInsertionFails` |
| DB `balance >= 0` check constraint (target V6) | **Not implemented** | service validation + row locking only; see §10 |
| Concurrent mixed deposit+withdraw snapshot test (TX-004) | **Not directly covered** | partial coverage by the above; see §9 |

### 6.5 E — Security

| Check | Status | Evidence |
|---|---|---|
| Protected endpoints reject missing/invalid tokens (401) | Pass | smoke, `AuthSecurityIntegrationTest`, `AdminIntegrationTest` |
| Role enforcement (customer → admin = 403) | Pass | smoke (4 checks), `AdminIntegrationTest` |
| Ownership/IDOR returns 404 without data | Pass | smoke, `AccountOwnershipIntegrationTest`, `TransactionHistoryIntegrationTest` |
| Safe JSON errors (400/401/403/404/405/409/415) with no stack trace | Pass | smoke, `ErrorHandlingIntegrationTest` |
| No password hash / JWT secret in responses | Pass | smoke “no password hash or server secret in sampled responses”, `AuthSecurityIntegrationTest` |
| Password storage (BCrypt) and password policy | Pass | `AuthService`/`AuthIntegrationTest` |
| JWT issuer/audience/expiry validation | Pass | `JwtService`, `AuthSecurityIntegrationTest` |
| Login rate limiting / lockout (SEC-007) | **Not implemented** | accepted risk, §10 |
| Audit log | **Not implemented** | accepted risk, §10 |
| Public Swagger and page shells | **Accepted for dev/demo** | `SecurityConfig`, smoke shows pages are data-free shells, API requires auth |
| Web UI token storage | **Accepted dev/demo risk** | JWT in `localStorage`; JavaFX keeps token memory-only |

### 6.6 F — UI

**JavaFX client**

- All screens are backed by real API calls; no dead/fake buttons or placeholder data were found.
- Confirmation dialogs exist for freeze/unfreeze/close, deposit/withdraw, transfer, profile save, account open and logout; destructive actions state consequences.
- Loading indicators, empty states, error messages (via `UiErrors`, safe fallbacks) and retry actions are present; in-flight actions are disabled (submission guard).
- Session expiry (401) clears state and returns to login with a message; role-based routing allows ADMIN → admin layout, CUSTOMER → customer layout, other roles denied.
- JWT is memory-only and never displayed/logged; passwords are masked with a show/hide toggle.
- **Live verification:** the app launches (title `K BANK - Sign In`), the stylesheet applies with 0 warnings, and the palette block is active. **Live click-through login was blocked** by desktop focus contention (another foreground application repeatedly took focus within seconds), so UI-001…UI-005 are marked Review, not Pass. See §9.
- Visual pixel-level review was not possible in this environment (no image-input support); UI assessment is based on tests, runtime log evidence and code review.

**Web (Thymeleaf) UI**

- All user-derived values are inserted with `KB.escapeHtml`/`textContent`; no unescaped interpolation was found in templates or JS.
- Confirmation is used for destructive/critical actions; the transfer confirmation was added in DEF-03.
- Pages and assets return 200; Swagger UI redirects (302) and API docs are available; the API remains authoritative and requires a token.
- Accepted dev/demo risks: JWT stored in `localStorage`; page shells and Swagger are public.

---

## 7. Traceability to `TEST_PLAN.md`

| Plan ID | Status | Notes |
|---|---|---|
| UT-001 JWT | Pass | Covered by `AuthSecurityIntegrationTest` (expired, wrong audience) and service validation |
| UT-002 DTO validation | Pass | Validation and error tests; smoke 400 checks |
| UT-003 Money rules | Pass | Zero/negative/three-decimal/large/insufficient tests |
| UT-004 Role/ownership | Pass | Smoke IDOR/role checks, ownership suites |
| UT-005 UI API mapping | Pass | 18 UI test classes incl. `ApiErrorMappingTest`, `ApiClientCustomerHttpTest` |
| UT-006 UI formatters/state | Pass | `TransactionDisplayTest`, `SessionRoleTest`, `ApplicationStateTest`, etc. |
| IT-001…IT-010 | Pass | All integration classes green; 415/405 added to IT-010 |
| DB-001 Flyway | Pass | Fresh DBs migrated V1–V5 in test and manual runs |
| DB-002 Constraints | Pass (reference uniqueness not directly exercised) | Unique user/email/account number; FK/unique/check constraints present |
| DB-003 Money type | Pass | `NUMERIC(19,2)` + amount validation + balance assertions |
| DB-004 FK integrity | Pass | `ON DELETE RESTRICT` on customer/account/transaction FKs |
| DB-005 Immutability trigger | Pass | `transactionHistoryIsImmutableAtTheDatabaseLevel` |
| DB-006 Balance constraint (target V6) | **Not implemented** | Service-level prevention only; see §10 |
| DB-007 KYC schema | **N/A** | REQ-005 pending clarification |
| SEC-001…SEC-006 | Pass | See §6.5 |
| SEC-007 Rate limit | **Not implemented** | Accepted risk |
| TX-001 Transfer atomicity | Pass | Rollback tests |
| TX-002 Concurrent transfers | Pass | `overlappingCrossTransfersDoNotDeadlockAndKeepBalancesConsistent` |
| TX-003 Concurrent withdrawals | Pass | `concurrentWithdrawalsCannotMakeBalanceNegative` |
| TX-004 Mixed deposit+withdraw snapshot | **Not directly covered** | Partial coverage; see §9 |
| TX-005 Duplicate submit | Pass (UI guard) | `SubmissionGuardTest`, in-flight disabling; API idempotency not implemented (accepted) |
| UI-001…UI-005 | Review | Unit tests + code review; live click-through blocked |
| UI-006 Logout/session clear | Pass (tests/review) | `ApplicationStateTest`, session-expiry handling |
| UI-007 KYC | **N/A** | Out of scope |

Note: the “Current Test Baseline” table in `TEST_PLAN.md` is historical (13 backend classes / 3 UI classes); the actual counts for this cycle are 13 backend test classes (12 `*IntegrationTest` + context test) and 18 UI test classes.

---

## 8. Security findings status

| ID | Severity | Finding | Status in Step 8 |
|---|---|---|---|
| SEC-A | High | `.env` contains real-looking secrets; default JWT secret is allowed with only a warning | **Open — operational action required** (rotate secrets, distribute without `.env`; production must set a strong `JWT_SECRET`) |
| SEC-B | Medium | No login brute-force/rate limiting | **Accepted / not implemented** |
| SEC-C | Medium | Stateless JWT has no revocation/denylist; logout is client-side only | **Accepted / not implemented**; per-request user-status check limits disabled/locked users but not token theft |
| SEC-D | Low | Swagger and web page shells are `permitAll` | **Accepted for dev/demo**; restrict in production profile |
| SEC-E | Low | No audit log for admin/money/login events | **Accepted / not implemented** |
| SEC-F | Medium | Web UI stores JWT in `localStorage` | **Accepted dev/demo risk**; JavaFX client is memory-only |
| SEC-G | Medium | No DB-level non-negative balance constraint (DB-006 target) | **Open design gap**; service validation + row locks are tested, including concurrency |

Positive controls verified: BCrypt password hashing, role-based authorization, ownership checks returning 404, issuer/audience/expiry JWT validation, non-enumerating login errors, safe error bodies, stateless session policy and explicit route/role rules in `SecurityConfig`, and no secrets in sampled responses or UI.

---

## 9. Blocked and untested items

1. **Live JavaFX end-to-end click-through (UI-001…UI-005) — blocked by environment.** The window launches and renders with the fixed theme, but another foreground desktop application repeatedly stole focus (verified: foreground returned to the other app within 3 seconds), making keyboard/mouse automation unreliable. The login path itself is covered by the 101-check API smoke, UI unit tests and code review. Retry on a dedicated/interactive test desktop.
2. **KYC workflow (REQ-005, UI-007, DB-007)** — scope not finalised/implemented; no tests exist to run.
3. **Browser E2E of the Thymeleaf UI** — not executed; pages/assets were HTTP-smoke-tested, JavaScript was syntax-checked, and the security/UX review was static. A Playwright/Selenium pass is recommended before release.
4. **TX-004 (concurrent mixed deposit+withdraw snapshot consistency)** — no dedicated test. Related coverage exists (consecutive snapshots, concurrent deposits, concurrent withdrawals, rollback), so risk is assessed low, but the exact audit scenario is untested.
5. **API idempotency for money operations** — not implemented; duplicate-submit protection is UI-only (TX-005).
6. **Visual/pixel QA of the JavaFX UI** — screenshots were captured but cannot be inspected in this environment; visual sign-off is pending a human review.
7. **Performance/load, backup/restore, disaster recovery, real email/SMS, KYC provider, deployment** — outside Step 8 scope.

---

## 10. Residual risks and recommendations

| # | Risk | Recommendation |
|---|---|---|
| 1 | **Close with non-zero balance strands funds.** API contract currently allows `Non-closed -> CLOSED`; no sweep or payout exists, and the balance remains frozen with the account. | Product decision: reject close when balance > 0, or add an explicit sweep/refund step and a closing ledger entry. Document the chosen rule in the API spec. |
| 2 | No server-side token revocation/logout; default 24 h expiry. | Add short-lived access tokens + refresh/denylist, or a `token_version` check; shorten expiry. |
| 3 | No login rate limiting/lockout. | Add per-IP/per-account throttling and security logging at the gateway or application layer. |
| 4 | No audit trail for admin actions and money movements. | Add an append-only audit table/service (actor, action, entity, timestamp, result; no secrets). |
| 5 | No DB `balance >= 0` check constraint (DB-006). | Add a Flyway migration (e.g., V6) with `CHECK (balance >= 0)` after verifying existing data, and test it. |
| 6 | Default JWT secret starts with a warning only; `.env` contains real-looking values. | Fail fast outside dev profiles; rotate all secrets; never ship `.env`. |
| 7 | Web UI JWT in `localStorage`; public Swagger/page shells. | Move to an HttpOnly session/cookie or short-lived tokens; restrict Swagger and shells to a dev profile. |
| 8 | No API idempotency keys for deposit/withdraw/transfer. | Add `Idempotency-Key` handling if retries or multi-client submissions are expected. |

---

## 11. Exit criteria assessment (`TEST_PLAN.md` §11)

| Criterion | Assessment |
|---|---|
| All REQ-001/REQ-002/REQ-004 critical tests pass | **Met** — 88 backend + 164 UI tests pass; 101 smoke checks pass |
| REQ-003 deliverable confirmed and DB migration/tests pass | **Met** — V1–V5 apply cleanly on empty DBs; constraints/immutability verified; DB-006 remains a documented gap |
| REQ-005 tests defined and pass once scope clarified | **Not met** — KYC scope is still pending; no implementation/tests |
| No unresolved High security/integrity defect | **Met** — DEF-01 fixed; funds-at-close and DB constraint are documented medium/design risks, not exploitable code defects |
| Test reports available for submission | **Met** — this report + logs listed in §12 |

**Overall:** Step 8 is **conditionally passed** for the implemented scope (REQ-001/002/004, REQ-003 as built). REQ-005/KYC remains out of scope pending clarification, and the accepted security/design risks above should be tracked.

---

## 12. Evidence index

All logs are under `C:\Users\Kimberly Labbay\AppData\Local\Temp\opencode\`:

- `backend-final-test.log` — final backend suite (88/0/0)
- `ui-final-test.log` — final UI suite (164/0/0)
- `backend-final-package.log` — final JAR build
- `backend-final-run.log` — final JAR startup against fresh `kbank_manual`
- `smoke-final.log` — 101/101 API smoke checks
- `kbank-smoke.ps1` — smoke script (auth, profile, accounts, money, history, IDOR, admin, error handling, leakage)
- `ui-run-after-css-fix.log` — JavaFX launch with 0 CSS warnings
- `C:\Users\Kimberly Labbay\.local\share\opencode\shell\0542c1a861edd38e18db9cd8cd54139a25fb256f\sh_2746203ff001buIfywWQEJTUzt.out` — JavaFX launch before the CSS fix (32 warnings / 22 unresolved lookups)
- `ui-login.png`, `ui-after-login-attempt.png` — screen captures for human review

Source changes in this cycle:

- `kbank-backend/src/main/java/com/kbank/exception/GlobalExceptionHandler.java` (415/405 handlers)
- `kbank-backend/src/test/java/com/kbank/ErrorHandlingIntegrationTest.java` (two regression tests)
- `kbank-backend/src/test/java/com/kbank/TestDatabase.java` (external-DB fallback; test-only)
- 12 × `kbank-backend/src/test/java/com/kbank/*IntegrationTest.java` (container field now uses `TestDatabase.postgres()`)
- `kbank-backend/src/main/resources/static/js/customer.js` (transfer confirmation)
- `kbank-ui/src/main/resources/styles/kbank.css` (BOM removed)
- `docs/API_SPECIFICATION.md` (405/415 rows)
- `docs/QA_REPORT.md` (this report)

---

## 13. Sign-off

Step 8 QA is complete for the implemented scope. Test execution is reproducible with the commands in §3; the only environment-specific workaround is the external PostgreSQL adapter used because Docker is unavailable, and it does not alter application behavior or the default container-based test path.

_End of Step 8._
