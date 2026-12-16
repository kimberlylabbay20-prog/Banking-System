# K BANK — Baseline Report

## Document Control
- Date: 2026-12-12
- Scope: Controlled development preparation (no business logic/schema/build-config changes made)
- Workspace: `C:\Users\Kimberly Labbay\Kbank`

## 1. Backup / Checkpoint Status
- **Git checkpoint:** NOT POSSIBLE (workspace is not a Git repository; `git status` returned “not a git repository”).
- **Backup copy:** NOT CREATED. A safe automatic backup was not created because workspace contains untracked/local files including `kbank-backend/.env` (secrets) and build `target/` artifacts; copying could duplicate secrets and create confusion. No destructive operations performed.
- **Safety note:** Uncommitted/user files were preserved; no files overwritten/discarded.

## 2. Git / Working Tree Status
- Repository present: **No** (`.git` not found in root or modules).
- Current branch: **N/A** (no git repo).
- Uncommitted changes: **N/A (all files untracked relative to no repo)**. Existing workspace contents observed (not modified by this step): `KBank/`, `kbank-backend/`, `kbank-ui/`, `docs/` (created in prior blueprint step), module `.env.example`/`.gitignore` files, and `kbank-backend/.env` (local secrets; preserved).

## 3. Toolchain / Environment (Verified)
| Item | Result |
|---|---|
| OS | Windows 11 (Maven reported `windows 11`, amd64) |
| System Java (`java -version`) | OpenJDK 25.0.2 LTS Temurin-25.0.2+10 |
| Maven (`mvn`) on PATH | Not found |
| Maven used | IntelliJ-bundled Maven: `C:\Program Files\JetBrains\IntelliJ IDEA Community Edition 2025.2.1\plugins\maven\lib\maven3\bin\mvn.cmd` (Apache Maven 3.9.9) |
| Maven default Java (without JAVA_HOME override) | Java 17.0.17 Temurin (from Maven -v) |
| Docker CLI | Docker 29.7.2, Docker Compose v5.4.0 |
| Docker daemon | Not running / not reachable (`docker info` failed to connect to Docker Desktop pipe) |

## 4. Modules and Actual Build Commands

| Module | Purpose | Verified build/test command |
|---|---|---|
| `kbank-backend/` (`com.kbank:k-bank:0.1.0-SNAPSHOT`, Spring Boot 4.1.1, Java 21) | Backend API + DB migrations | Compile: `mvn -B clean compile` (with JDK 25). Tests (requires JDK 21+ and Docker/Testcontainers for runtime): `mvn -B test` |
| `kbank-ui/` (`com.kbank:kbank-ui:0.1.0-SNAPSHOT`, JavaFX 21.0.6, Java 21) | Native JavaFX admin frontend | Test: `mvn -B clean test` (with JDK 25). Run: `mvn javafx:run` |
| `KBank/` (`com.kbank:kbank:0.1.0-SNAPSHOT`, JavaFX 25.0.1, Java 21) | Legacy placeholder desktop module | Compile: `mvn -B -DskipTests clean compile` (with JDK 25) |

**Command note:** Maven was not on PATH; commands used full path to IntelliJ Maven. For modules targeting Java 21, `JAVA_HOME` was set to JDK 25 for successful compilation/test execution.

## 5. Baseline Build/Test Results

| Target | Command (actual) | Result | Evidence |
|---|---|---|---|
| Backend compile | `kbank-backend`: `mvn -B clean compile` (JDK 25) | **PASS** | BUILD SUCCESS; compiled 76 source files |
| Backend tests | `kbank-backend`: `mvn -B test` (JDK 25) | **FAIL (existing test-source compile error)** | Maven compiler error: `TransactionIntegrationTest.java:[155,29] <identifier> expected` |
| Frontend (kbank-ui) tests | `kbank-ui`: `mvn -B clean test` (JDK 25) | **PASS** | BUILD SUCCESS; Tests run: 25, Failures: 0, Errors: 0, Skipped: 0 |
| Frontend (kbank-ui) initial test attempt | `kbank-ui`: `mvn -B test` (Maven default JDK 17, stale target classes) | **FAIL (environment/stale artifact mismatch, not source regression)** | Surefire fork error: class file version 65.0 vs runtime 61.0 |
| Legacy KBank compile | `KBank`: `mvn -B -DskipTests clean compile` (JDK 25) | **PASS** | BUILD SUCCESS; compiled 12 source files |
| Database migration status | Not executed against live DB | **NOT VERIFIED (safe check unavailable)** | Docker daemon not reachable; no live DB connection attempted; no credentials printed |

## 6. Existing Errors / Blockers (Recorded Separately)

### Existing code issue (pre-existing, blocks backend test compile)
- `kbank-backend/src/test/java/com/kbank/TransactionIntegrationTest.java` line ~155 contains `setStatus(accountId. "OPEN");` (dot instead of comma) and appears to be a stray/invalid line in `closedAccountRejectsDepositAndWithdrawal()`.
- Impact: backend test suite cannot compile. This was observed during baseline; no code fix applied (task constraint: do not change business logic; also this is test source and requires deliberate fix).

### Environment constraints
- Maven not on PATH (mitigated by using IntelliJ-bundled Maven).
- Maven default JDK is 17.0.17 while modules target Java 21; using JDK 17 causes compile/test incompatibility. Mitigation: run Maven with JDK 21+ (`JAVA_HOME` pointed to JDK 25).
- Docker Desktop daemon not running; backend integration tests (Testcontainers) and DB migration runtime verification cannot be executed safely/fully right now.

### Previously observed stale-target issue
- `kbank-ui` had prior `target/` classes compiled with newer Java (classfile 65). Clean test with JDK 25 passed.

## 7. Database / Configuration Check (No Secrets Printed)
- Backend config: `kbank-backend/src/main/resources/application.properties` uses env vars with defaults for DB URL/username/password/JWT secret/admin bootstrap (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `JWT_EXPIRATION`, `ADMIN_BOOTSTRAP_*`, `SERVER_PORT`). Password/secret values were not printed.
- Docker Compose: `kbank-backend/docker-compose.yml` provisions `postgres:17-alpine` on host port `5433->5432` with env-substituted DB user/password/db name (defaults present in compose file; no runtime secrets printed).
- Env files present: `kbank-backend/.env` (exists, local; contains set values — not displayed), `kbank-backend/.env.example` (exists), `KBank/.env.example` (exists). `kbank-ui` has no env file (UI base URL is hardcoded in code).
- Missing env files: no root `.env.example`; no `kbank-ui/.env.example` (not needed unless UI config externalized).

## 8. Required Environment Variables (Names Only)
### Backend (`kbank-backend`)
- `DB_URL` (default in config: `jdbc:postgresql://localhost:5433/banking_system_db`)
- `DB_USERNAME`
- `DB_PASSWORD`
- `JWT_SECRET`
- `JWT_EXPIRATION` (ms)
- `ADMIN_BOOTSTRAP_USERNAME` (optional)
- `ADMIN_BOOTSTRAP_PASSWORD` (optional)
- `ADMIN_BOOTSTRAP_EMAIL` (optional)
- `SERVER_PORT` (default 8080)

### Legacy KBank module
- `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`, `DATABASE_URL` (optional), `BCRYPT_ROUNDS`

## 9. Baseline Establishment Summary
- Backend compilation: **Established (PASS)**.
- Backend tests: **Not fully established** (blocked by existing test-source compile error; runtime tests not executed).
- Frontend compilation: **Established** (kbank-ui tests compile+run PASS; KBank compile PASS).
- Frontend tests: **Established for kbank-ui (PASS, 25 tests)**. KBank has no tests.
- Database migration status: **Not safely verifiable** (Docker daemon unavailable; no DB connection attempted).

## 10. Recommended Next Action
1. Fix the existing backend test compile error in `TransactionIntegrationTest.java` (minimal, test-only) after confirming intended assertion.
2. Start Docker Desktop and rerun backend tests with JDK 25 + IntelliJ Maven: `mvn -B clean test` in `kbank-backend` (Testcontainers needs Docker).
3. Re-run baseline after fix and capture surefire reports for backend.
4. Proceed with Phase 1 hardening only after clean baseline (secret handling, deposit/withdraw race, ownership consistency) per roadmap.
