# Testing and Verification (Actual)

## Environment
- OS: Windows (workspace)
- JDK: `C:\Users\Kimberly Labbay\AppData\Local\Programs\Eclipse Adoptium\jdk-21.0.13.10002-hotspot`
- Maven: `C:\apache-maven\bin\mvn.cmd`
- Date: 2026-12-16

## Executed commands and results

### Backend compile/test-compile
- Command: `cd kbank-backend; mvn -q -DskipTests test-compile`
- Result: **PASS** (exit 0)

### Backend targeted Didit/KYC tests
- Command: `mvn "-Dtest=DiditWebhookSignatureVerifierTest,KycServiceMappingTest,KycServiceUnitTest" test`
- Result: **PASS / BUILD SUCCESS**
- Tests: **19 run, 0 failures, 0 errors, 0 skipped**

### Full JavaFX UI test suite
- Command: `cd kbank-ui; mvn test`
- Result: **PASS / BUILD SUCCESS**
- Tests: **185 run, 0 failures, 0 errors, 0 skipped**

### Full backend test suite
- Command: `cd kbank-backend; mvn test`
- Result: **BLOCKED BY ENVIRONMENT (not assertion failure)**
- Tests: **40 run, 0 failures, 14 errors, 0 skipped**
- Cause: Testcontainers could not find Docker environment (`Previous attempts to find a Docker environment failed`). Docker Desktop/Linux engine unavailable (`docker ps` failed; localhost:5433 not open).

## Not executed (blocked)
- `KycWebhookIntegrationTest` (requires Docker/Testcontainers or safe test DB)
- DB migration/runtime smoke against PostgreSQL (no DB runtime available)
- Real Didit sandbox end-to-end (no real `DIDIT_API_KEY` / `DIDIT_WEBHOOK_SECRET` / public webhook registration)

## Evidence boundaries
- **Verified:** compilation, targeted KYC unit/service/signature tests, full JavaFX UI tests.
- **Not verified:** full backend DB integration suite, live PostgreSQL/Flyway runtime, real Didit webhook E2E.
