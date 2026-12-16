# K BANK Ã¢Â€Â” Development Log

## 2026-12-12 Ã¢Â€Â” Baseline Preparation (Controlled)

### Objective
Prepare project for controlled development: inspect status/toolchain, identify build commands, run safe baseline checks, and record results without changing business logic/schema.

### Actions Performed
- Checked Git status/branch: workspace is not a Git repository (`git status`/`branch` failed with Ã¢Â€Âœnot a git repositoryÃ¢Â€Â).
- Checked toolchain: system JDK 25.0.2 (Temurin) installed; `mvn` not on PATH; IntelliJ-bundled Maven 3.9.9 found at `C:\Program Files\JetBrains\IntelliJ IDEA Community Edition 2025.2.1\plugins\maven\lib\maven3\bin\mvn.cmd` (Maven default Java 17.0.17). Docker CLI 29.7.2/Compose v5.4.0 present but Docker daemon not reachable.
- Inspected env/config safely (names only; no secret values printed): backend `.env` exists locally; `.env.example` files exist for backend and legacy KBank; no root/kbank-ui env example.
- Ran safe baseline builds/tests:
  - `kbank-backend`: `mvn -B clean compile` with JDK 25 = PASS (76 source files).
  - `kbank-ui`: `mvn -B clean test` with JDK 25 = PASS (25 tests, 0 failures).
  - `KBank`: `mvn -B -DskipTests clean compile` with JDK 25 = PASS (12 source files).
  - `kbank-backend`: `mvn -B test` with JDK 25 = FAIL at test-compile due to existing syntax error in `src/test/java/com/kbank/TransactionIntegrationTest.java` (`<identifier> expected` near line 155; stray `setStatus(accountId. "OPEN");`).
- Did not run DB migrations/live DB checks because Docker daemon was unavailable and no safe DB connection was attempted.

### Changes Made
- Created: `docs/BASELINE_REPORT.md`
- Created: `docs/DEVELOPMENT_LOG.md`
- No application source code, database schema, build configuration, or secrets modified.

### Blockers / Risks
- No Git repo/checkpoint possible in current workspace.
- Backend tests blocked by existing test-source compile error.
- Docker daemon unavailable; Testcontainers/backend integration tests and migration runtime verification not executed.

### Next Action
- Confirm intended fix for `TransactionIntegrationTest.java` (test-only), then rerun backend full test suite with Docker running and JDK 25.

## 2026-12-12 Ã¢Â€Â” Phase 1 Backend Hardening (Minimal, Safe)

### Objective
Implement approved Phase 1 backend hardening from blueprint: fix deposit/withdraw ledger snapshot race and normalize ownership error behavior; keep API contracts stable.

### Changes Made (code/tests)
- `kbank-backend/src/main/java/com/kbank/service/TransactionService.java`
  - Deposit/withdraw now lock the account row (`findByIdForUpdate`) via `requireOwnedActiveAccountForUpdate(...)` before reading balance and writing transaction snapshot.
  - Withdrawal checks insufficient balance against locked balance before conditional update (keeps defensive post-update check).
  - Preserves existing API responses/DTOs and exception types for active/ownership/insufficient cases.
- `kbank-backend/src/main/java/com/kbank/service/TransactionQueryService.java`
  - Non-owned transaction lookup now returns `ResourceNotFoundException` (404) instead of 403 to avoid transaction ID existence leakage.
- `kbank-backend/src/test/java/com/kbank/TransactionIntegrationTest.java`
  - Fixed pre-existing syntax/stray line (`setStatus(accountId. "OPEN");`) that blocked test compilation.
- `kbank-backend/src/test/java/com/kbank/TransactionHistoryIntegrationTest.java`
  - Updated ownership expectation for `GET /api/transactions/{id}` from 403 to 404 (matches safer contract).

### Documentation Updated
- `docs/API_SPECIFICATION.md` (ownership behavior note; deposit/withdraw concurrency note)
- `docs/REQUIREMENTS_TRACEABILITY.md` (REQ-001/REQ-004 status notes)
- `docs/DEVELOPMENT_LOG.md` (this entry)

### Verification
- Backend compile: PASS (`mvn -B -DskipTests clean compile`, JDK 25, IntelliJ Maven) Ã¢Â€Â” BUILD SUCCESS.
- Backend tests: **NOT RUN** (blocked by environment) Ã¢Â€Â” Docker daemon not reachable; Testcontainers integration tests cannot start.
- Frontend tests: not rerun (no frontend code changed).

### Not Done / Risks
- Full backend integration suite not executed in this session (Docker unavailable).
- No schema migration added (not required for this fix).
- KYC remains unimplemented/ambiguous (REQ-005). No KYC fields/endpoints invented.
- `.env`/secrets not modified; no credentials exposed.

### Recommended Next Action
- Start Docker Desktop, then run `kbank-backend` `mvn -B clean test` (JDK 25) and capture surefire reports.
- If green, proceed to next Phase 1 item: login throttling/lockout decision (needs scope/policy confirmation) and audit logging foundation.

## 2026-12-14 Â— Step 8 QA Review (Verification + Targeted Fixes)

### Objective
Complete the Step 8 quality review: exercise authentication, customer/admin operations, financial integrity, security and UI; run automated and manual tests; fix confirmed defects; record actual results.

### Environment / Evidence
- Test environment: Java 21 (IntelliJ JBR 21.0.8), Maven 3.9.9, PostgreSQL 18.1 on localhost:5433 (Docker daemon unavailable), clean DBs kbank_test and kbank_manual.
- Test-only harness: added kbank-backend/src/test/java/com/kbank/TestDatabase.java and switched the 12 *IntegrationTest.java classes to TestDatabase.postgres() so the same suite can run against an external PostgreSQL when KBANK_TEST_DB_URL/USERNAME/PASSWORD are set. Default Testcontainers path remains unchanged. No production DB/security design changed.
- Evidence logs (local temp): ackend-final-test.log, ui-final-test.log, ackend-final-package.log, ackend-final-run.log, smoke-final.log, ui-run-after-css-fix.log.

### Test Results (actual)
- Backend (mvn -B test, clean kbank_test): **Tests run 88, Failures 0, Errors 0, Skipped 0 Â— BUILD SUCCESS**.
- UI (mvn -B test): **Tests run 164, Failures 0, Errors 0, Skipped 0 Â— BUILD SUCCESS**.
- Manual API smoke (final packaged JAR, clean kbank_manual, kbank-smoke.ps1): **pass=101 fail=0**.
- JavaFX launch: window renders (K BANK - Sign In); after CSS fix **0 CSS warnings** (before fix 32 warnings / 22 unresolved lookups). Live click-through login was blocked by desktop focus contention (another app repeatedly stole foreground focus).

### Confirmed Defects Fixed
1. **415/405 returned 500** (GlobalExceptionHandler): added handlers for HttpMediaTypeNotSupportedException (415) and HttpRequestMethodNotSupportedException (405). Regression tests added in ErrorHandlingIntegrationTest; docs/API_SPECIFICATION.md updated.
2. **JavaFX theme disabled by UTF-8 BOM** (kbank-ui/src/main/resources/styles/kbank.css): BOM stripped; verified 0 CSS warnings on launch.
3. **Web transfer missing confirmation** (static/js/customer.js): added confirmation prompt before submit;
ode --check passed and rebuilt JAR serves updated script.

### Not Changed / Not Claimed
- No DB schema change, no security-design rewrite, no KYC implementation.
- Did not weaken tests. Did not claim live JavaFX click-through login passed (blocked by environment).
- Residual risks recorded: close-with-nonzero-balance strands funds (contract as-built), no JWT revocation/rate limiting/audit log, no DB alance >= 0 constraint, web UI stores JWT in localStorage, Swagger/page shells public, REQ-005 KYC pending.

### Artifacts
- docs/QA_REPORT.md (full Step 8 report, evidence index, defect/risk register)
- docs/TEST_PLAN.md baseline updated with actual results

## 2026-12-14 Â— Step 9 Final Documentation & Traceability

### Objective
Update project documentation to match the verified as-built implementation and Step 8 evidence. No application source code changed.

### Documents Updated
- docs/PROJECT_OVERVIEW.md Â— final as-built overview, verified tech stack, setup/run commands, known limitations.
- docs/FEATURE_SCOPE.md Â— implemented vs pending/clarification scope; KYC explicitly not implemented.
- docs/REQUIREMENTS_TRACEABILITY.md Â— REQ-001..REQ-005 mapped to actual code locations, tests, and pass/fail/pending status.
- docs/SYSTEM_ARCHITECTURE.md Â— as-built JavaFX + Spring Boot + PostgreSQL/Flyway/JWT architecture; gaps labelled.
- docs/API_SPECIFICATION.md Â— implemented endpoints verified; target/KYC endpoints clearly marked not implemented; 405/415 documented.
- docs/DATABASE_DESIGN.md Â— V1Â–V5 as implemented; V6+ candidates marked not applied.
- docs/SECURITY_REQUIREMENTS.md Â— implemented controls vs residual risks with evidence.
- docs/UI_UX_SPECIFICATION.md Â— actual JavaFX customer+admin screens and verification notes; KYC marked not implemented.
- docs/TEST_PLAN.md Â— actual executed results (88/164/101) and blocked/untested items.
- docs/IMPLEMENTATION_ROADMAP.md Â— phase status (Phase 3/5 done for scope; Phase 0/2/4 open/blocked).
- docs/OPEN_QUESTIONS.md Â— unresolved instructor decisions retained; OQ-012/OQ-013 added from QA findings.
- docs/DEVELOPMENT_LOG.md Â— this entry.

### Unresolved Instructor Decisions (must remain open)
- OQ-001 REQ-003: exact handwritten SQL/database deliverable format.
- OQ-002 REQ-005: KYC minimum scope/workflow/fields (blocking; KYC not implemented).
- OQ-003 REQ-004: whether transfer alone is sufficient beyond deposit/withdraw already built.
- OQ-004 REQ-002: confirmation that JavaFX customer+admin coverage is sufficient and whether Thymeleaf is required.
- OQ-005: final deliverable module set (exclude legacy KBank/ assumed).
- OQ-012/OQ-013: close-with-nonzero-balance policy; token revocation expectation.

### Notes
- Documentation reflects actual evidence only. No unimplemented feature is marked complete.
- .env contains local secrets and must not be distributed; values are not reproduced in docs.
## 2026-12-15 - Step 6C Customer Dashboard (Completion of Skipped Step)

### Objective
Complete the intentionally skipped Step 6C Customer Dashboard without disturbing the already implemented customer modules (6A, 6B, 6D-6G), admin functionality, backend, database, or legacy KBank project.

### Safety / Baseline
- Project root confirmed: `c:\Users\Kimberly Labbay\Kbank` with `kbank-ui/`, `kbank-backend/`, `docs/`, and legacy `KBank/`. No Git repository; rollback relies on backup only.
- Fresh backup created and verified: `C:\Users\Kimberly Labbay\kbank_backup_step6c_20261215_011800` (kbank-ui with `target`/`bin` excluded: 81 files, 0 failures; docs: 14 files, 0 failures).
- Baseline `mvn test` from `kbank-ui`: **164 run / 0 failures / 0 errors / 0 skipped** (JDK 25 Temurin, Maven 3.9.9 at `C:\apache-maven\bin\mvn.cmd`; `mvn` is not on PATH).
- No live backend or PostgreSQL was reachable during this step, so live/integration claims are not made.

### Existing State Found
Step 6C already had an initial implementation (`CustomerDashboardModel`, `CustomerDashboardScreen`, integrated into `CustomerLayout`) from the Phase 3 native-frontend work. Audit against the approved Step 6C requirements found gaps:
- Available balance summed CLOSED accounts.
- Welcome used the username rather than the real customer profile name.
- A single failed per-account transaction request collapsed the entire dashboard into the error state, hiding successfully loaded accounts.
- Raw transaction types were displayed instead of existing `TransactionDisplay` labels/signing.
- No stale-response protection for rapid refresh.
- No dashboard tests for CLOSED handling, profile names, or transaction type presentation.

### Changes Made (UI only)
- `kbank-ui/src/main/java/com/kbank/ui/screen/CustomerDashboardModel.java`
  - Added real profile state and `displayNameOf(...)` (skips missing/blank middle names; never returns "null").
  - Available balance now excludes CLOSED accounts using BigDecimal only; missing balance on an included account leaves the total unavailable rather than treating it as zero.
  - Added `availableAccountCount()`; CLOSED accounts remain visible in the account list.
- `kbank-ui/src/main/java/com/kbank/ui/screen/CustomerDashboardScreen.java`
  - Welcome uses `GET /api/customers/me` real name, with safe username/generic fallback only when the profile request fails.
  - Independent section loading: profile, accounts, and per-account transactions fail independently; successful sections remain visible with per-section unavailable states and a retry action.
  - Added monotonically increasing request sequence to discard superseded responses.
  - Recent transactions use existing `TransactionDisplay` labels/signing and `Formatters.date`, with honest placeholders for missing optional fields and empty history.
  - Quick actions relabeled to the approved names (My Accounts, Fund Transfer, Transactions, My Profile) and still route through the existing `CustomerLayout` callbacks.
- `kbank-ui/src/main/resources/styles/kbank.css`
  - Added missing `.kb-money`, `.kb-money-credit`, `.kb-money-debit` classes already referenced by dashboard/account/transaction tables (navy/success/danger palette).
- `kbank-ui/src/test/java/com/kbank/ui/screen/CustomerDashboardModelTest.java`
  - Expanded from 9 to 22 tests covering real profile mapping, missing middle names, CLOSED exclusion, BigDecimal precision, incoming/outgoing transaction presentation, missing optional fields, empty states, and session-expiry clearing.

### API Methods Reused (no new HTTP logic or contract changes)
- `getMyProfile(token)` -> GET `/api/customers/me` (newly used by the dashboard for the real name).
- `getMyAccounts(token)` -> GET `/api/accounts` (balance already present in `AccountResponse`, so no per-account balance calls needed).
- `getAccountTransactions(token, accountId, 0, 8)` -> GET `/api/accounts/{accountId}/transactions` (existing pagination behavior, page 0, small recent subset per account).
- No `/api/accounts/{id}/balance` calls were added.

### Verification (actual)
- `mvn test` from `kbank-ui` with JDK 25: **177 run / 0 failures / 0 errors / 0 skipped - BUILD SUCCESS**.
- Admin/session-routing regression tests remain passing (`SessionRoleTest`, `ApplicationStateTest`, `ApiClientCustomerHttpTest`, `ApiErrorMappingTest`).
- Modification audit via backup diff: exactly `CustomerDashboardModel.java`, `CustomerDashboardScreen.java`, `CustomerDashboardModelTest.java`, and `kbank.css` changed. No backend, schema, migration, legacy, or unrelated UI file was modified.
- No tests deleted, weakened, skipped, or marked successful without execution.

### Limitations / Manual Checks
- Live backend and PostgreSQL were unavailable; dashboard was not exercised against real customer data in this step. Unit/HTTP-stub tests are the evidence.
- Live JavaFX click-through remains subject to the previously documented desktop focus contention; the dashboard renders within the existing shell but a live visual click-through was not performed.
- Existing open questions (OQ-001..OQ-005, OQ-012/OQ-013) and the KYC scope decision are unchanged; KYC was not implemented or claimed.
