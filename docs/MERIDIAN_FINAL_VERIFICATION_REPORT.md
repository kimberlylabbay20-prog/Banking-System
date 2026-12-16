# MERIDIAN — Final Comprehensive Verification Report

## Document control
- Date: 2026-12-15
- Workspace: `C:\Users\Kimberly Labbay\Kbank`
- Scope: Existing MERIDIAN academic banking simulation; no rebuild, no real-money/payment integration, no legacy rewrite.
- Rule applied: baseline first, fresh backup first, no destructive database actions, no secret disclosure, no test deletion or weakening.
- Status labels: **PASS** = verified by executed test or safe read-only inspection; **BLOCKED** = environment/input precondition missing; **FAIL** = verified defect.

---

## 1. Project architecture reviewed

- `kbank-backend/`: Spring Boot REST API, Spring Security, BCrypt, stateless JWT, Flyway/PostgreSQL, JDBC repositories, customer/admin services, DTO validation, global error handling.
- `kbank-ui/`: JavaFX desktop client with shared login/registration, customer shell, admin shell, API client, in-memory session, BigDecimal money models, validation utilities, and unit tests.
- `docs/`: requirements, roadmap, API/security/UI specifications, test plan, QA and traceability reports.
- `KBank/`: legacy project; inspected only for presence/timestamps and **not modified**.
- Backup baseline was taken before any source edit in this task.

## 2. Backup locations

- Verified recovery backup, unchanged: `C:\Users\Kimberly Labbay\kbank_backup_meridian_before_opencode` (620 files).
- New timestamped backup created before edits: `C:\Users\Kimberly Labbay\kbank_meridian_final_backup_20261215_180313` (288 source/config/doc files; `target/` excluded).
- The new backup contains the pre-existing local `.env`; handle the backup as sensitive. No secret value was added to it by this task.
- Workspace has no Git repository, so file-hash comparison against the timestamped backup was used for change review.

## 3. Toolchain and baseline

- Backend Java: JBR 21.0.8 (`C:\Program Files\JetBrains\IntelliJ IDEA Community Edition 2025.2.1\jbr`).
- UI Java: Temurin 25.0.2 (`C:\Program Files\Eclipse Adoptium\jdk-25.0.2.10-hotspot`).
- Maven: 3.9.9.
- Baseline UI suite: **185 tests, 0 failures, 0 errors, 0 skipped — PASS** (`BUILD SUCCESS`).
- Baseline backend suite after Docker was available: **88 tests, 0 failures, 0 errors, 0 skipped — PASS**.
- Earlier backend run without Docker showed 12 Testcontainers environment errors; that result is superseded by the Docker-available baseline and is not an application failure.
- Baseline source/doc inspection found no conflicting business rule for the requested admin username.

## 4. Database configuration and connection status — PASS

Safe, redacted summary:

| Item | Verified value |
|---|---|
| Target host | `localhost` |
| Target port | `5433` |
| Database | `banking_system_db` |
| Username | `bank_user` |
| Password/token/secret | Not displayed; compared only as a boolean |
| Docker container | `kbank-postgres`, image `postgres:17-alpine`, healthy |
| Port mapping | host `5433` → container `5432` |
| Config vs container | database name, username and password all matched without printing values |
| Authentication | Verified real JDBC login: **AUTH=PASS** |
| Server | PostgreSQL 17.11 |
| Flyway history | V1 create users, V2 create customers, V3 create accounts, V4 create transactions, V5 create indexes; all `success=true` |

Read-only integrity checks:

| Check | Result |
|---|---|
| Duplicate usernames / emails / account numbers / transaction references | 0 / 0 / 0 / 0 |
| Negative balances | 0 |
| Orphan account customers / orphan transaction accounts | 0 / 0 |
| Transfers without counterparty | 0 |
| Money columns `NUMERIC(19,2)` | 4 of 4 |
| Transaction immutability trigger | 1 |
| Account status counts | 2 ACTIVE, 0 FROZEN, 2 CLOSED |
| Transaction rows | 4 |
| Users | 8 total: 3 ADMIN, 5 CUSTOMER |
| Required `kbank_master` | Absent — no conflicting role |
| `Kimberly Labbay` demo identity | Absent |

No reset, drop, truncate, credential change, migration, or customer-data mutation was performed.

## 5. Admin provisioning status — BLOCKED

Required identity: username `kbank_master`, role `ADMIN`, password source `KBANK_ADMIN_PASSWORD`.

Implemented in this task:
- Added `MasterAdminProvisioner.java`:
  - reads the password **only** from the process environment variable `KBANK_ADMIN_PASSWORD`;
  - validates presence without displaying the value;
  - creates `kbank_master` as `ADMIN` + `ACTIVE` only when the username is absent;
  - uses the existing `PasswordEncoder` (BCrypt) bean;
  - never overwrites an existing password, never promotes a CUSTOMER, and leaves an existing ADMIN untouched after verifying/reporting its status only;
  - stops and logs a conflict if the username exists with a non-ADMIN role;
  - is annotated `@Profile("!prod")` so it is not exposed in production mode;
  - handles duplicate-insert races without overwrite.
- Added `@Profile("!prod")` to the existing `AdminBootstrap`, which previously had no production-mode gate.
- Added 7 focused unit tests for these rules.

Execution result:
- **BLOCKED**: `KBANK_ADMIN_PASSWORD` is not present in the OpenCode process environment.
- `kbank_master` remains absent in the configured database; no account was created.
- No password was requested in chat, written to source/config/docs/tests/logs, or printed.
- To unblock: set `KBANK_ADMIN_PASSWORD` in the backend process environment from your own secret store, then start/restart the backend in the default or development profile. The provisioner will create the account only if absent.

## 6. Customer authentication and dashboard — PASS (automated/code review)

- `POST /api/auth/login` → `GET /api/me` → `SessionRole.destinationFor(CUSTOMER)` → `MainApp.showCustomer()` is preserved.
- CUSTOMER identity comes from the backend `/me` response; no client-side role input is used.
- Customer dashboard uses real profile/account/transaction endpoints; no fabricated balances or history.
- CLOSED accounts are excluded from available-balance totals by `CustomerDashboardModel`, with a separate unavailable-account indication.
- Money remains `BigDecimal`; no `double`/`float` money calculation was introduced.
- Evidence: `AuthIntegrationTest`, `CustomerDashboardModelTest`, `CustomerAccountsModelTest`, `CustomerTransactionsModelTest`, `CustomerProfileModelTest`, `SessionRoleTest`, `ApplicationStateTest`, plus full suite results below.
- Live JavaFX click-through with real credentials: **BLOCKED** (no supplied customer credentials and no automated screen driver); launch/render only is verified.

## 7. Admin authentication and dashboard — PASS (automated/code review)

- Same login/`/me` path routes `ADMIN` to `MainApp.showAdmin()`.
- Admin endpoints require `ROLE_ADMIN` through `/api/admin/**`; customer tokens receive 403.
- Admin screens call real endpoints for customer/account/transaction listing, details, freeze/unfreeze/close, pagination and refresh.
- Evidence: `AdminIntegrationTest`, `SessionRoleTest`, `ApiClientCustomerHttpTest`, admin model/API code review, plus full suite results below.
- Live login as `kbank_master`: **BLOCKED** by the missing password environment variable described in §5.
- Live JavaFX click-through as an existing ADMIN: **BLOCKED** (no supplied admin credentials/screen driver).

## 8. Role-based access security — PASS

| Case | Result | Evidence |
|---|---|---|
| Valid CUSTOMER routes to customer dashboard | PASS | `SessionRoleTest`, `LoginScreen` code path, `CustomerLayout` |
| Valid ADMIN routes to admin dashboard | PASS | `SessionRoleTest`, `LoginScreen` code path, `AdminLayout` |
| Invalid password rejected | PASS | `AuthIntegrationTest` |
| Unknown username rejected | PASS | New `AuthIntegrationTest.loginWithUnknownUsernameReturnsUnauthorizedWithoutToken` |
| CUSTOMER cannot access admin-only endpoints | PASS | `AuthIntegrationTest`, `AdminIntegrationTest` (403) |
| ADMIN can access permitted admin endpoints | PASS | `AdminIntegrationTest` |
| Typing `kbank_master` without valid credentials does not grant admin | PASS | New `AuthIntegrationTest.typingMasterAdminUsernameWithoutValidCredentialsDoesNotGrantAdmin`; required account is also absent from DB |
| Changing client-side role information does not grant admin | PASS | Registration hardcodes CUSTOMER; admin self-assign test in `AdminIntegrationTest`; UI role sourced from `/me` |
| Expired/invalid JWT rejected | PASS | `AuthSecurityIntegrationTest`, `AuthIntegrationTest` (401) |
| Logout clears authenticated session | PASS | `ApplicationStateTest`; `ApplicationState.clear()`; customer/admin logout code review |
| Non-ACTIVE user denied on login and on token reuse | PASS | `AuthIntegrationTest`, `JwtAuthenticationFilter` |

Client-side changes cannot alter backend authority. Server-side `/api/admin/**` remains the enforcement point.

## 9. Backend test results — PASS

Command used:

```powershell
$env:JAVA_HOME='C:\Program Files\JetBrains\IntelliJ IDEA Community Edition 2025.2.1\jbr'
& "C:\Program Files\JetBrains\IntelliJ IDEA Community Edition 2025.2.1\plugins\maven\lib\maven3\bin\mvn.cmd" -B test
```

Result: **Tests run: 97, Failures: 0, Errors: 0, Skipped: 0; BUILD SUCCESS**.

Increase from baseline 88 is entirely additive:
- 7 `MasterAdminProvisionerTest` tests.
- 2 `AuthIntegrationTest` tests for unknown username and `kbank_master` without credentials.

No existing backend test was deleted or weakened. Integration tests used disposable Testcontainers databases; no existing customer record was mutated by tests.

## 10. UI test results — PASS

Command used:

```powershell
$env:JAVA_HOME='C:\Program Files\Eclipse Adoptium\jdk-25.0.2.10-hotspot'
& "C:\Program Files\JetBrains\IntelliJ IDEA Community Edition 2025.2.1\plugins\maven\lib\maven3\bin\mvn.cmd" -B test
```

Result: **Tests run: 185, Failures: 0, Errors: 0, Skipped: 0; BUILD SUCCESS**.

No test was deleted. Seven existing UI test files had expected display-text literals updated from `K BANK` to `MERIDIAN` after the intentional branding correction; assertions remained intact. No new UI test was added in this task; the earlier approved login/registration work contributed 8 tests to the 185 baseline.

## 11. Build and launch results — PASS / BLOCKED

- Backend build: `mvn -B -DskipTests package` → **BUILD SUCCESS**, jar produced at `kbank-backend/target/k-bank-0.1.0-SNAPSHOT.jar`.
- UI build: `mvn -B -DskipTests package` → **BUILD SUCCESS**, jar produced at `kbank-ui/target/kbank-ui-0.1.0-SNAPSHOT.jar`.
- JavaFX launch: `mvn -B javafx:run` reached the JavaFX runtime.
- Window title verified from the OS process list: **`MERIDIAN - Sign In`**.
- CSS parse/resolution warnings: **0**.
- Screenshot captured at `C:\Users\Kimberly Labbay\AppData\Local\Temp\opencode\final-login-screen.png`.
- Visual pixel inspection and live click-through by this agent: **BLOCKED** (no image-input capability in this run and no screen driver); no click-through success is claimed.

## 12. Feature test matrix

| Feature | Test method | Expected | Actual | Status | Evidence |
|---|---|---|---|---|---|
| Customer login → customer dashboard | Integration + role unit + code path | CUSTOMER routed to customer shell | CUSTOMER accepted; route verified in code/tests | PASS | `AuthIntegrationTest`, `SessionRoleTest`, `LoginScreen` |
| Admin login → admin dashboard | Integration + role unit + code path | ADMIN routed to admin shell | ADMIN accepted; route verified in code/tests | PASS | `AdminIntegrationTest`, `SessionRoleTest`, `LoginScreen` |
| Invalid password | API integration | 401, no token | 401, no token | PASS | `AuthIntegrationTest` |
| Unknown username | Added API integration | 401, no token | 401, no token | PASS | `AuthIntegrationTest` |
| CUSTOMER → admin endpoint | API integration | 403 | 403 | PASS | `AuthIntegrationTest`, `AdminIntegrationTest` |
| ADMIN → admin endpoints | API integration | 200/expected status | Expected statuses | PASS | `AdminIntegrationTest` |
| `kbank_master` typed without credentials | Added API integration | 401, no token/role | 401, no token/role | PASS | `AuthIntegrationTest` |
| Client-side role tampering | API + code review | No privilege gain | Role hardcoded CUSTOMER on register; `/me` authoritative | PASS | `AuthIntegrationTest`, `AdminIntegrationTest`, `LoginScreen` |
| Expired/invalid JWT | API integration | 401 | 401 | PASS | `AuthSecurityIntegrationTest`, `AuthIntegrationTest` |
| Logout/session clear | UI unit + code review | Token/user cleared | Cleared | PASS | `ApplicationStateTest`, `MainApp.handleSessionExpired` |
| Customer profile view/update | API integration/model tests | Own profile only | Own profile only | PASS | `AuthIntegrationTest`, `CustomerProfileModelTest` |
| Account list/details/balance/create | API integration/model tests | Ownership-scoped real data | Ownership enforced | PASS | `AccountIntegrationTest`, `AccountOwnershipIntegrationTest`, `CustomerAccountsModelTest` |
| Deposit/withdraw validation | API integration | Atomic balance/ledger, rules enforced | Passed | PASS | `TransactionIntegrationTest`, `ConcurrencyIntegrityIntegrationTest` |
| Transfer workflow | API integration + UI validation | Atomic debit/credit, 2 ledger rows | Passed | PASS | `TransferIntegrationTest`, `TransferInputTest` |
| Transaction history/details/pagination | API integration + UI model | Own rows; paged | Passed | PASS | `TransactionHistoryIntegrationTest`, `CustomerTransactionsModelTest` |
| CLOSED excluded from available balance | UI model tests + code review | Excluded, shown unavailable | Excluded | PASS | `CustomerDashboardModelTest`, `CustomerDashboardModel` |
| BigDecimal money | Code review + tests | No float/double money | No float/double in UI main | PASS | Model/validator tests; source scan |
| Admin customer/account/transaction listing | API integration | 200, paged, real data | Passed | PASS | `AdminIntegrationTest` |
| Freeze/unfreeze/close | API integration | State machine enforced | Passed | PASS | `AdminIntegrationTest` |
| Search/filter/refresh behavior | Code review + API model tests | Real endpoints; no fake data | Verified where implemented | PASS | Admin screens, `ApiClientCustomerHttpTest` |
| Loading/empty/error states | UI model tests | Defined state transitions | Passed; visual sign-off pending | PASS (visual BLOCKED) | `*ModelTest` classes |
| Registration entry point | HTTP stub + validation unit | Existing `/api/auth/register`, no auto-session | Verified | PASS | `ApiClientRegistrationHttpTest`, `RegistrationInputTest` |
| Password masking/show-hide | Code review + launch | No overlap; text preserved | Structure/CSS verified; no JavaFX driver | PASS (live BLOCKED) | `PasswordFieldToggle`, `kbank.css`, launch logs |
| JavaFX click-through | Manual GUI | Real end-to-end clicks | Not executed | BLOCKED | No screen driver/credentials |
| KYC | Requirements/scope | Defined workflow | Not implemented by design | BLOCKED | `FEATURE_SCOPE.md`, `OPEN_QUESTIONS.md` |

## 13. UI and branding changes

- Two-column MERIDIAN login with real registration entry point was already present at task start and remains intact.
- This task corrected remaining visible `K BANK` text to `MERIDIAN` across 19 JavaFX main-source files (dialog titles, logout confirmations, admin/customer page text, status and error messages).
- Internal package/class names, artifact IDs, account-number format (`KB` prefix), endpoints and API contracts were not renamed.
- `pom.xml` display name/description still use legacy non-visible metadata; visible UI is consistently MERIDIAN.
- JavaFX-compatible glass styling only: gradients, translucent surfaces, borders and subtle shadows; no `backdrop-filter`.
- Password field uses a separate 38 px toggle column and 44 px input right padding; show/hide copies text both ways and preserves focus/accessibility labels.
- Launch confirmed zero CSS parse/resolution warnings.

## 14. Security review

- Password storage: existing BCrypt encoder retained.
- JWT: existing HS256 issuer/audience/expiry validation retained; short/missing secret rejected at startup.
- Authorization: `/api/admin/**` remains ADMIN-only; ownership checks remain in services.
- No auth/ownership/account/business rule was bypassed or weakened.
- No fake balances, accounts, history or success states were introduced.
- No destructive migration, schema change, API-contract change or credential reset was made.
- No hardcoded admin password, BCrypt hash, JWT, DB password or JWT secret was found in project source/docs/tests outside the pre-existing local `.env`; scan results were zero for secret values and token/hash patterns.
- Existing accepted risks remain documented: stateless JWT has no server-side revocation; logout is client-side; no login throttling; no DB `balance >= 0` constraint; web shells use `localStorage`; local HTTP/dev defaults exist in configuration examples.

## 15. Changes reviewed for unintended modification

Hash comparison against the fresh backup found:
- 28 modified source/test files:
  - Backend: `AdminBootstrap.java`, `AuthIntegrationTest.java`.
  - UI: 19 main-source text files and 7 test expectation files listed in §13; all changes are brand-text only.
- 2 added backend files:
  - `src/main/java/com/kbank/config/MasterAdminProvisioner.java`
  - `src/test/java/com/kbank/config/MasterAdminProvisionerTest.java`
- 0 files missing.
- This report is the only new documentation file added after the comparison.
- Legacy `KBank/` contains 34 files; newest timestamp is 2026-12-12, before this task's backup. **PASS — untouched.**

## 16. Remaining limitations

1. Required admin provisioning is **BLOCKED** until `KBANK_ADMIN_PASSWORD` is set in the backend process environment; `kbank_master` was not created.
2. `Kimberly Labbay` demo customer also remains unprovisioned; no password was supplied and no fake account was created.
3. Live JavaFX click-through/visual pixel sign-off is **BLOCKED**; only launch, window title and CSS-warning checks were executable.
4. No TestFX screen-level tests exist for login, password toggle, navigation or logout dialogs; coverage is unit/API/model/code-review level.
5. KYC (REQ-005) remains unimplemented because its scope is undefined; nothing was invented.
6. Older docs contain stale UI counts (164/177); this report records the verified current counts (185 UI, 97 backend).
7. Existing accepted operational risks in `SECURITY_REQUIREMENTS.md` remain out of scope for this task.

## 17. Exact steps to run the application

1. Start the configured database from `kbank-backend`:
   ```powershell
   docker compose up -d db
   ```
   Verify `kbank-postgres` is healthy and maps host `5433` to container `5432`.

2. Set backend environment variables from your own secret store in the same shell that starts the backend. Do not paste secrets into chat or source files:
   - `DB_URL=jdbc:postgresql://localhost:5433/banking_system_db`
   - `DB_USERNAME` = configured database user
   - `DB_PASSWORD` = configured database secret
   - `JWT_SECRET` = strong local secret
   - optional: `SERVER_PORT`, `JWT_EXPIRATION`, `ADMIN_BOOTSTRAP_*`
   - required for `kbank_master` in dev/default profile: `KBANK_ADMIN_PASSWORD`

3. Start the backend (JDK 21):
   ```powershell
   $env:JAVA_HOME='C:\Program Files\JetBrains\IntelliJ IDEA Community Edition 2025.2.1\jbr'
   & "C:\Program Files\JetBrains\IntelliJ IDEA Community Edition 2025.2.1\plugins\maven\lib\maven3\bin\mvn.cmd" -B spring-boot:run
   ```
   Alternatively run the packaged jar in `kbank-backend/target/` with the same environment.

4. Start the JavaFX client (JDK 25) from `kbank-ui`:
   ```powershell
   $env:JAVA_HOME='C:\Program Files\Eclipse Adoptium\jdk-25.0.2.10-hotspot'
   & "C:\Program Files\JetBrains\IntelliJ IDEA Community Edition 2025.2.1\plugins\maven\lib\maven3\bin\mvn.cmd" -B javafx:run
   ```

5. Sign in with a real backend-issued CUSTOMER or ADMIN account. Registration is available from the login screen and creates only CUSTOMER accounts through the existing API.

6. Re-run verification with the commands in §9 and §10.

_End of historical verification record._

## Appendix A — Dated clarification (2026-12-15): Didit KYC requirement confirmed

- This appendix was added after the verification record above and does **not** alter any PASS/BLOCKED result recorded for the work performed at that time.
- The instructor has now explicitly identified the required KYC provider as **Didit**. The earlier statements in §12 and §16 that KYC scope was undefined are therefore **outdated only with respect to provider/scope**, not implementation status: KYC remains **NOT IMPLEMENTED** and no Didit calls, credentials, schema, sessions, or accounts have been created.
- Confirmed project requirements now read: backend API, native JavaFX frontend, SQL/T-SQL (any relational SQL deliverable), online transaction, and KYC via **Didit**.
- Planning-only artifact: `docs/DIDIT_KYC_INTEGRATION_PLAN.md`.
- No source files, database schema, migrations, accounts, or secrets were modified or created as part of this clarification.

_End of clarification appendix._
