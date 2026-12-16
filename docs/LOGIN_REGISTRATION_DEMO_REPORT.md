# MERIDIAN — Login UX, Registration Entry Point, and Demo Customer Report

## Document control
- Date: 2026-12-15
- Scope: JavaFX login redesign, customer registration entry point, registration-support assessment, and conditional local demo-customer provisioning.
- Rule applied: implementation evidence was verified before documentation. Unsupported or unverified work is not marked complete.
- Safety backup used: `C:\Users\Kimberly Labbay\kbank_backup_meridian_before_opencode`.

## A. Scope and preservation
- Steps 6A–6G and Steps 7–10 were treated as preserved behavior.
- No customer/admin feature, role route, validation rule, ownership check, dialog, loading state, error state, pagination rule, submission guard, model/DTO, utility, or existing test was removed, disabled, weakened, or rewritten without need.
- Backend source, database schema, Flyway migrations, API contracts, authentication/authorization rules, session handling, and the legacy `KBank/` tree were not changed.
- The login flow remains unchanged in substance: `POST /api/auth/login`, then `GET /api/me`, then `SessionRole.destinationFor(...)`, with ADMIN/CUSTOMER routing and DENIED handling. The JWT remains memory-only and is never displayed, logged, or persisted.

## B. Inspection findings
- `AuthController` exposes `POST /api/auth/register` with `@Valid RegisterRequest`.
- `AuthService.register(...)` checks duplicate username/email, encodes the password with the existing BCrypt `PasswordEncoder`, assigns `Role.CUSTOMER` and `UserStatus.ACTIVE`, and creates the linked customer profile.
- `RegisterRequest` requires username (3–50), email (valid, ≤255), password (8–72), first/last name (≤100), and allows optional middle name, phone, and address with their existing length limits.
- `FEATURE_SCOPE.md`, `TEST_PLAN.md`, and `QA_REPORT.md` already record user registration/login as implemented and tested.
- The JavaFX client previously had no registration screen or registration API method; only the supplemental Thymeleaf `/register` page existed.

## C. Registration support decision
- Registration is genuinely supported by the documented backend contract, so a real registration entry point was implemented instead of a fake form or a browser-only placeholder.
- The new JavaFX registration screen calls only the existing `POST /api/auth/register` endpoint.
- On success it returns to sign-in with a neutral message and does **not** install the returned token into `ApplicationState`. Users still complete the unchanged login flow.
- Client-side checks mirror the backend DTO limits for immediate feedback; the backend remains authoritative for validation, hashing, role assignment, and profile creation.

## D. Username and display-name feasibility
- `RegisterRequest.username` has `@NotBlank` and `@Size(min = 3, max = 50)` only; there is no `@Pattern` that forbids spaces.
- `V1__create_users.sql` defines `username VARCHAR(50) NOT NULL` with a uniqueness constraint and role/status checks; it imposes no no-space rule.
- `Kimberly Labbay` is 15 characters including the internal space and is therefore valid under the current rules.
- Login trims leading/trailing whitespace before sending credentials; internal spaces are preserved, so the exact username remains intact.
- The display name can be derived from the existing customer `first_name` / `last_name` fields (`Kimberly` / `Labbay`). No schema or naming rule was changed.

## E. Implemented changes
- Login screen:
  - Two-column layout: left form (username, password, Sign In, registration entry point, validation/error message, small security notice) and right MERIDIAN brand panel (logo, name, subtitle, professional message, burgundy/gold decoration).
  - Username placeholder is a genuine gray placeholder `e.g. Kimberly Labbay`; the field is not prefilled.
  - Validation highlights blank inputs and shows safe messages; API errors remain safe and non-enumerating.
  - Login and registration links are disabled during in-flight requests; a `SubmissionGuard` prevents duplicate submits.
- Password field:
  - The eye control has its own reserved 38 px column and the input has 44 px right padding, preventing text/icon overlap.
  - Masked and revealed states copy the same value both ways; toggling no longer erases the password.
  - The eye button is focusable, has an accessible name/help, updates its tooltip and accessible name, and participates in the parent focus style.
  - JavaFX-compatible gradients, translucent surfaces, borders, and drop shadows were used; no `backdrop-filter` or unsupported web CSS was introduced.
- Registration:
  - Added `RegistrationScreen`, `RegistrationRequest`, `RegistrationInput`, `ApiClient.register(...)`, `MainApp.showRegister()`, and `Brand.REGISTER_TITLE`.
  - The registration form covers every field accepted by the existing backend endpoint and confirms the password before submitting.
- Styling:
  - Added restrained login/brand-panel classes and status styling to `kbank.css` without redesigning other screens.

## F. Files touched
Modified:
- `kbank-ui/src/main/java/com/kbank/ui/screen/LoginScreen.java`
- `kbank-ui/src/main/java/com/kbank/ui/components/PasswordFieldToggle.java`
- `kbank-ui/src/main/java/com/kbank/ui/components/Brand.java`
- `kbank-ui/src/main/java/com/kbank/ui/MainApp.java`
- `kbank-ui/src/main/java/com/kbank/ui/api/ApiClient.java`
- `kbank-ui/src/main/resources/styles/kbank.css`

Added:
- `kbank-ui/src/main/java/com/kbank/ui/screen/RegistrationScreen.java`
- `kbank-ui/src/main/java/com/kbank/ui/model/RegistrationRequest.java`
- `kbank-ui/src/main/java/com/kbank/ui/util/RegistrationInput.java`
- `kbank-ui/src/test/java/com/kbank/ui/util/RegistrationInputTest.java`
- `kbank-ui/src/test/java/com/kbank/ui/api/ApiClientRegistrationHttpTest.java`

No backend, migration, API-contract, legacy-tree, build-file, or existing-test file was modified.

## G. Verification and test evidence
- Baseline UI suite before changes: `Tests run: 177, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`.
- Baseline backend suite before changes: `Tests run: 13, Failures: 0, Errors: 12, Skipped: 0`, `BUILD FAILURE`; all 12 errors were `Could not find a valid Docker environment`, and `KBankApplicationTests` passed.
- Final UI suite after changes: `Tests run: 185, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`.
  - Eight tests were added (`RegistrationInputTest`: 5; `ApiClientRegistrationHttpTest`: 3). No test was deleted or weakened.
- Final backend suite after changes: unchanged baseline result — `Tests run: 13, Failures: 0, Errors: 12, Skipped: 0`, `BUILD FAILURE` from the same Docker/Testcontainers environment blocker, with the context test passing. No backend source changed.
- JavaFX launch: `mvn javafx:run` reached the application; stylesheet warnings/resolution errors were `0`.
- A screenshot was captured to `C:\Users\Kimberly Labbay\AppData\Local\Temp\opencode\login-redesign-check.png` for human review. Pixel-level visual inspection by this agent remains unavailable; no click-through claim is made.
- All modified/added source and CSS files were checked to contain zero non-ASCII/corrupted display bytes.

## H. Security and data-integrity checks
- No authentication or authorization rule was bypassed.
- Registration returns to login instead of granting a session, so role routing and `/me` retrieval remain authoritative.
- The registration token is validated for a well-formed response but never stored in `ApplicationState`.
- No password, password hash, JWT, or server secret is written to source, migrations, logs, documentation, or this report.
- No fake balances, accounts, history, or success state was introduced.
- The backend remains responsible for duplicate detection, BCrypt hashing, CUSTOMER role assignment, customer-profile creation, and all money/business rules.

## I. Demo customer provisioning status
- Requested identity: username `Kimberly Labbay`, display name `Kimberly Labbay`, role `CUSTOMER`.
- Feasibility: valid under current username and name rules (see §D).
- Provisioning preconditions chosen by the owner: use the existing backend/BCrypt path, local-development only, idempotent, never overwrite or reset an existing account, no fake balances/history, and no password persisted or disclosed.
- Current status: **NOT PROVISIONED — environment blocked**.
  - `DB_URL` targets `localhost:5433/banking_system_db`; port `5433` is closed.
  - PostgreSQL on port `5432` rejects the configured user (`password authentication failed`).
  - Docker/Testcontainers is unavailable, so the integration-test database cannot be started.
  - `KBANK_DEMO_PASSWORD` is not set in the process environment.
- No demo SQL script, seed file, hardcoded credential, or account mutation was created.

## J. Final status and pending action
- Login redesign, password-field corrections, and real registration entry point are implemented and verified at the automated-test level.
- Demo provisioning remains pending until the owner makes the configured database available and supplies the demo password through `KBANK_DEMO_PASSWORD` (or another transient secure input), then asks for a retry.
- After those preconditions are met, provisioning must verify existence first, reuse the existing BCrypt registration path, and never report or persist the password.

_End of report._
