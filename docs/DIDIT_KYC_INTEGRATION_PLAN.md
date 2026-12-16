# MERIDIAN — Didit KYC Alignment and Implementation Plan

## Document control
- Date: 2026-12-15
- Status: **INSPECTION AND PLANNING ONLY — NOT IMPLEMENTED**
- Workspace: `C:\Users\Kimberly Labbay\Kbank`
- Confirmed requirements: Backend API; Native Frontend; SQL (current deployment PostgreSQL/Flyway; instructor separately clarified Microsoft SQL Server/T-SQL for the database requirement); Online Transaction; **KYC via Didit**.
- Preservation note: this task does not migrate, stop, recreate or alter the PostgreSQL database or any backup.
- Relationship to prior report: This is a new planning artifact. It does not overwrite `docs/MERIDIAN_FINAL_VERIFICATION_REPORT.md`; that report's historical PASS/BLOCKED results remain intact, with a dated appendix noting the clarified provider.
- Strict boundary: No source file, build file, database schema, migration, account, credential, or secret was created or modified while preparing this plan. No Didit API call was made. No live/sandbox credential was requested or shown.

---

## 1. Executive status

| Item | Status |
|---|---|
| Existing registration/onboarding inspected | **DONE (read-only)** |
| Existing authentication/account creation architecture inspected | **DONE (read-only)** |
| Existing schema and status fields inspected | **DONE (read-only)** |
| Official Didit developer documentation reviewed | **DONE** |
| Didit confirmed as required provider | **YES (instructor clarification, 2026-12-15)** |
| Didit integration implemented | **NO — NOT IMPLEMENTED** |
| Didit sandbox exercised | **NO — blocked on credentials and public webhook destination** |
| Source/schema/account changes made by this task | **NONE** |

**Do not claim Didit is implemented.** Every item below is a proposal or an observed current-state fact.

---

## 2. Official Didit contract reviewed

Sources consulted (official):

- Developer portal: https://didit.me/developers/
- Documentation index: https://docs.didit.me/llms.txt
- API authentication: https://docs.didit.me/getting-started/api-authentication
- Create session: https://docs.didit.me/sessions-api/create-session
- Retrieve decision: https://docs.didit.me/sessions-api/retrieve-session
- Webhooks and HMAC: https://docs.didit.me/integration/webhooks
- Verification statuses: https://docs.didit.me/integration/verification-statuses
- Sandbox test data: https://docs.didit.me/integration/sandbox-testing
- Workflows: https://docs.didit.me/management-api/workflows/create
- Webhook destinations: https://docs.didit.me/management-api/webhook/create-destination
- Agent integration guidance: https://docs.didit.me/integration/integration-prompt

### 2.1 Credentials and transport

| Item | Contract |
|---|---|
| Verification API base | `https://verification.didit.me` |
| Auth header | `x-api-key: <DIDIT_API_KEY>` — **not** Bearer |
| Key placement | Backend only. Never JavaFX, browser bundles, logs, docs, tests, or source. |
| Sandbox key prefix | `sk_test_...` |
| Live key prefix | `sk_live_...` — must not be used for development tests |
| Read/write scopes | Session creation needs `write:sessions`; decision retrieval needs `read:sessions`; scoped keys are preferred. |
| Error basics | 401 = bad/expired key; 403 = missing/insufficient key or IP restriction; 429 = rate limit with backoff. |

### 2.2 Workflow configuration

- Create or reuse a **KYC/User Verification** workflow in the Didit sandbox application.
- Workflow ID is a stable UUID from `GET /v3/workflows/` or the `POST /v3/workflows/` response.
- Simple linear workflow features are sent in execution order, e.g. `OCR`, `LIVENESS`, `FACE_MATCH`, and optionally `AML`.
- Use `OCR` for document capture; do not invent an `ID_VERIFICATION` feature name in workflow creation.
- `POST /v3/workflows/` is for simple linear workflows; branching/conditional flows require the graph API/console. Not needed for the first MERIDIAN slice.
- Store only the workflow UUID and non-sensitive label in runtime config. Do not hardcode a workflow UUID in source.

### 2.3 Session creation

- Endpoint: `POST /v3/session/`
- Required body field: `workflow_id` (UUID).
- Strongly recommended: `vendor_data` — a stable internal identifier derived by the backend from the authenticated user/customer, never from a request body.
- Optional: `callback`, `callback_method`, `metadata`, `tags`, `session_expiration_time`, `expected_details`, `sandbox_scenario`.
- Response fields to keep server-side: `session_id`, `status`, `workflow_id`, `vendor_data`, `expires_at`; the response `url` is opened by the user, and `session_token` is short-lived and must not be logged or persisted.
- For a User Verification workflow, repeating create with the same unfinished `(workflow_id, vendor_data)` returns the existing session rather than creating a duplicate. Use that idempotency rather than inventing a local duplicate-check algorithm.
- A redirect/status screen is **not** authorization. Only a verified webhook or decision API result can change local KYC status.

### 2.4 Decision retrieval

- Endpoint: `GET /v3/session/{session_id}/decision/`
- Header: `x-api-key`.
- Read `session_kind` and branch on it; for this project only `session_kind: "user"` should be accepted.
- Top-level V3 feature arrays include `id_verifications[]`, `liveness_checks[]`, `face_matches[]`, `aml_screenings[]`, etc.; webhook payloads nest the same decision under `decision`.
- Status strings are exact and case-sensitive: `Not Started`, `In Progress`, `Approved`, `Declined`, `In Review`, `Awaiting User`, `Resubmitted`, `Expired`, `Abandoned`, `Kyc Expired`.
- Decision payloads are mutable until terminal; re-fetch when a webhook arrives and cache only with webhook-driven invalidation.
- Store a minimal local decision summary; do not persist document images, MRZ data, raw identity documents, or full decision blobs containing PII unless a separate approved data-retention design exists.

### 2.5 Webhook validation

- Register a destination with `POST /v3/webhook/destinations/`:
  - `label`
  - public HTTPS `url`
  - `webhook_version: "v3"`
  - `subscribed_events`, e.g. `["status.updated", "data.updated"]`
- The create response returns `secret_shared_key`; store it as `DIDIT_WEBHOOK_SECRET`. Never print it.
- Verify before trusting the body:
  1. Require `X-Timestamp`; reject if `abs(now - X-Timestamp) > 300` seconds.
  2. Prefer `X-Signature-V2`: HMAC-SHA256 over sorted-key, compact JSON with Unicode preserved, compared in constant time.
  3. Accept the matching `-Previous` header during the documented 24-hour rotation window.
  4. `X-Signature` over exact raw bytes is acceptable only if the raw body is available; `X-Signature-Simple` is deprecated and authenticates only the envelope, so if used, re-fetch the decision before acting.
  5. Reject events whose `application_id` is not the configured application and ignore events older than stored state.
  6. Dedupe on `event_id` and on `(session_id, status, webhook_type)`; out-of-order delivery is expected.
  7. Return 2xx quickly; do heavy work asynchronously.
- Never log the webhook body: it can contain identity decisions and signed media URLs. Log only verification metadata and a safe outcome.
- Didit blocks webhook delivery to private/localhost URLs. A public HTTPS receiver or an approved tunnel is required for real webhook delivery; console "Try Webhook" is available for configured destinations.

### 2.6 Sandbox

- Use a sandbox-mode application key (`sk_test_...`); sandbox is free and allows 500 session creates per 24 hours.
- Sandbox scenarios are deterministic and use sample data/magic values from `GET /v1/sandbox/scenarios/`.
- Useful scenarios for MERIDIAN: `approve`, `decline_aml_hit`, `decline_document_expired`, `review_aml_possible_match`, plus TTL-driven `Expired`/`Abandoned` cases.
- Hosted sandbox screens show a "Sandbox. No real checks run." strip and sample documents. Use **only** Didit sample documents and synthetic identities. No real identity documents or PII.
- Live mode, live keys, top-ups, and production webhooks require separate explicit approval and are out of scope for this plan.

---

## 3. Current MERIDIAN state (inspected; unchanged)

### 3.1 Registration and onboarding

- Real registration exists: JavaFX `RegistrationScreen` → `ApiClient.register(...)` → `POST /api/auth/register`.
- Registration creates a CUSTOMER through the existing backend; it does not install a session or grant ADMIN.
- The login screen links to registration; there is no fabricated registration workflow.
- Customer profile fields already exist (first/middle/last name, phone, address, username/email/role/status read-only).
- No KYC status, Didit session, webhook, review state, or document workflow exists today.
- Read-only evidence: `AuthController.java:15-33`, `RegisterRequest.java:7-38`, `AuthService.java:44-86`, `JwtService.java:44-56`, `AuthResponse.java:5-40`.

### 3.2 Authentication and account creation

- Login flow: `POST /api/auth/login` → `GET /api/me` → `SessionRole.destinationFor(role)` → customer or admin shell.
- Role authority comes from the backend `/me` response; client-side role changes cannot grant access.
- Registration auto-assigns CUSTOMER; user status must be ACTIVE to authenticate.
- Customers can create accounts through the existing account API; money movement uses backend ownership checks and atomic services.
- Read-only evidence: `MeController.java:15-24`, `SecurityConfig.java:41-85`, `JwtAuthenticationFilter.java:30-63`, `AccountController.java:37-42`, `AccountService.java:36-58`, `TransactionService.java:97-108`, `TransferService.java:45-97`, `LoginScreen.java:205-250`, `SessionRole.java:21-42`, `ApplicationState.java:12-64`.
- Existing user `ACTIVE` status means "login allowed", not "KYC verified". Do not overload it without an explicit policy decision.

### 3.3 Database/schema

- Existing Flyway migrations V1–V5 create `users`, `customers`, `accounts`, `transactions`, and indexes.
- Existing status fields are on `users`, `customers`, and `accounts`; there is no KYC table, verification session table, or webhook-event table.
- Money columns are `NUMERIC(19,2)` and transaction writes are protected by an immutability trigger.
- Any future KYC migration must be new, forward-only, and preceded by a fresh backup. This plan does **not** change the schema.
- Exact migrations inspected: `V1__create_users.sql:11-25`, `V2__create_customers.sql:9-23`, `V3__create_accounts.sql:12-27`, `V4__create_transactions.sql:12-46`, `V5__create_indexes.sql:13-22`. Status enums: `UserStatus.java:3-6` (`ACTIVE/INACTIVE/LOCKED`) and `AccountStatus.java:3-6` (`ACTIVE/FROZEN/CLOSED`). No KYC column/table/review state exists.

### 3.4 JavaFX touchpoints

- Customer: login, registration, dashboard, accounts/account details, transfer, transactions, profile, and customer layout/sidebar.
- Admin: admin layout/sidebar, dashboard, customer list/details, account list/details, transactions.
- Shared: API client, errors/status labels, brand/components/dialogs, stylesheet.
- Money remains `BigDecimal`; no `double`/`float` should be introduced for KYC amounts (KYC has no money values).

### 3.5 Current business-rule conflicts with a KYC gate

These are observed facts, not changes:

- Registration creates `Role.CUSTOMER` + `UserStatus.ACTIVE` and a customer profile immediately (`AuthService.java:53-70`). A "must verify before active access" policy would conflict with this unless the KYC state is separate or registration behavior is explicitly changed.
- JWT filtering admits any ACTIVE user with a valid token (`JwtAuthenticationFilter.java:48-59`); non-admin APIs are authenticated-only (`SecurityConfig.java:60-61`). There is no KYC check.
- `AccountService.createAccount` only requires an existing customer profile and creates an ACTIVE zero-balance account (`AccountService.java:36-58`).
- Deposit/withdraw require an owned ACTIVE account (`TransactionService.java:97-108`); transfer requires owned source, active accounts, sufficient funds, and distinct accounts (`TransferService.java:45-97`). KYC is not part of those rules.
- JavaFX registration/login routes CUSTOMER directly into the customer shell (`RegistrationScreen.java:170-176`, `LoginScreen.java:242-249`), and account/transfer actions are visible based on account state rather than verification state.

This is why the safest first slice is an independent KYC status table plus observational UI; any gate must be an explicit, backend-only policy change.

---

## 4. Safest integration point

**Recommendation:** add KYC as a separate, backend-owned onboarding status beside the existing customer profile, not as a change to login or role.

Proposed flow:

1. Customer registers or signs in as today. No behavior changes to ADMIN login or existing customer/admin screens.
2. Backend exposes "my KYC status" and "start/continue verification" endpoints for the authenticated CUSTOMER only.
3. Backend derives `vendor_data` from the authenticated user/customer immutable ID and creates the Didit session server-side.
4. JavaFX opens the returned hosted `url` in the system browser. The app does not receive the Didit API key or session token.
5. Signed Didit webhook updates local KYC state. A manual "Refresh verification status" action calls the backend, which re-fetches the decision from Didit. This avoids depending on a desktop deep-link callback.
6. Only verified backend state can affect any future KYC gate. The UI never flips KYC status locally.

### Gate policy — decision required before implementation

Two safe options preserve existing functionality:

- **Option A (recommended first slice):** observational KYC. Show real Didit status and actions; do not block accounts or transfers. Lowest regression risk.
- **Option B:** enforcement gate. After KYC status is VERIFIED, allow account creation and/or transfers; block or restrict until then. Must be implemented in backend services only, behind configuration, with tests proving existing admin functionality and ownership rules are unchanged.

Do not silently choose Option B. A gate changes business behavior and must be explicitly approved.

Do not implement admin manual approve/reject unless the instructor requires it beyond Didit's decision workflow. If needed, it must be a separately authorized ADMIN action with audit history and must not override ownership rules.

---

## 5. Proposed architecture

```text
JavaFX customer
  -> authenticated backend: GET /api/kyc/status
  -> authenticated backend: POST /api/kyc/session  (start/continue)
  <- hosted Didit URL only (no API key/session token in JavaFX)
  -> system browser: Didit hosted KYC flow
  -> Didit signed webhook -> backend /api/webhooks/didit (public HTTPS, HMAC verified)
  -> backend stores minimal KYC session/status summary
  -> JavaFX refresh/status reads backend state only

Backend KycService / DiditClient
  -> POST https://verification.didit.me/v3/session/
  -> GET  https://verification.didit.me/v3/session/{id}/decision/
  <- x-api-key from process environment/secret store only
```

Security invariants:

- `/api/webhooks/didit` is the only unauthenticated route added, protected by signature verification rather than a JWT.
- All customer KYC routes require the existing JWT and derive identity from the token.
- All admin KYC read routes require ADMIN.
- Unknown `session_id` or `vendor_data` that does not match the authenticated owner creates no local state.
- No client-supplied role, username, customer id, or session id is trusted for ownership.
- No Didit credential or raw decision/PII is placed in logs, UI, tests, docs, backups, or source.

---

## 6. Affected files (planning estimate; no edits made)

### 6.1 Backend — existing files likely to change

- `kbank-backend/src/main/java/com/kbank/security/SecurityConfig.java`: permit only the signed webhook route; keep `/api/admin/**` ADMIN-only.
- `kbank-backend/src/main/java/com/kbank/controller/AuthController.java` and `kbank-backend/src/main/java/com/kbank/service/AuthService.java`: registration/login behavior remains unchanged; any KYC state hook requires explicit approval.
- `kbank-backend/src/main/java/com/kbank/controller/CustomerController.java` and `kbank-backend/src/main/java/com/kbank/service/CustomerService.java`: customer-scoped KYC status/start/refresh endpoints, or a dedicated new controller/service pair.
- `kbank-backend/src/main/java/com/kbank/controller/MeController.java`: potential source of an authenticated identity summary for KYC ownership; do not trust client-supplied IDs.
- `kbank-backend/src/main/java/com/kbank/controller/AdminController.java` and `kbank-backend/src/main/java/com/kbank/service/AdminService.java`: optional read-only admin KYC status/list fields.
- `kbank-backend/src/main/java/com/kbank/config/` (alongside `AdminBootstrap.java` / `MasterAdminProvisioner.java`): add typed Didit properties with validation and `@Profile("!prod")` guards for sandbox-only settings.
- `kbank-backend/src/main/java/com/kbank/util/` or a new `integration/` package: parse env-backed config and assert required variables without printing values.
- `kbank-backend/src/main/resources/application.properties:13-31`: add typed, env-backed Didit settings with safe defaults.
- `kbank-backend/src/main/java/com/kbank/exception/GlobalExceptionHandler.java:31-143`: map provider/webhook errors to safe API responses.
- Gate points only if Option B is approved: `service/AccountService.java:36-58`, `service/TransactionService.java:97-108`, `service/TransferService.java:45-97`.

### 6.2 Backend — new files expected

- `controller/KycController.java` — customer and admin KYC endpoints.
- `controller/DiditWebhookController.java` — public signed webhook receiver.
- `service/KycService.java` — ownership checks, status transitions, idempotency, decision reconciliation.
- `integration/DiditClient.java` — `x-api-key` session creation and decision retrieval.
- `integration/DiditWebhookVerifier.java` — timestamp, HMAC `X-Signature-V2`/raw fallback, constant-time compare, rotation headers.
- `config/DiditProperties.java` — env-backed config with no secrets in source.
- `dto/` — request/response DTOs: `KycStatusResponse`, `StartKycResponse`, webhook envelope/decision summary DTOs.
- `repository/` — JDBC repositories for KYC sessions/events.
- `src/test/java/.../Kyc*` — unit, webhook, ownership, and sandbox-contract tests (new files only).
- `src/main/resources/db/migration/V6__create_kyc_tables.sql` — exact number must be chosen after checking the latest applied migration at implementation time; no schema action is taken by this plan.

### 6.3 Database — new objects expected

- `kyc_verifications`: one row per internal user/customer verification session; columns for internal owner ID, `session_id` (unique), `vendor_data`, `workflow_id`, local status, last Didit status, decision summary, timestamps, `last_event_id`/version.
- `kyc_webhook_events`: dedupe key `event_id`, plus session/status/webhook type and received timestamp.
- Indexes on owner ID and `session_id`; FK to existing `users`/`customers` as appropriate.
- Do not alter `users.status`, `customers`, role, or account schema just to represent KYC unless the approved gate policy explicitly requires it.

### 6.4 JavaFX — existing files likely to change

- `kbank-ui/src/main/java/com/kbank/ui/screen/LoginScreen.java` — optional informational KYC status after login; no role change.
- `kbank-ui/src/main/java/com/kbank/ui/screen/RegistrationScreen.java` — disclosure that KYC is required; no fake verification result.
- `kbank-ui/src/main/java/com/kbank/ui/screen/CustomerDashboardScreen.java` — KYC status card and start/continue/refresh action.
- `kbank-ui/src/main/java/com/kbank/ui/screen/CustomerProfileScreen.java` — read-only identity/KYC status summary.
- `kbank-ui/src/main/java/com/kbank/ui/screen/CustomerAccountsScreen.java` (`99-136`, `233-276`) — account-opening CTA/gate messaging if Option B is approved.
- `kbank-ui/src/main/java/com/kbank/ui/screen/CustomerAccountDetailsScreen.java` (`33-35`, `219-235`) — deposit/withdraw entry points if Option B is approved.
- `kbank-ui/src/main/java/com/kbank/ui/screen/CustomerTransferScreen.java` (`35-40`, `80-106`, `143-153`, `188-239`) — transfer form/gate messaging; no client-side authorization.
- `kbank-ui/src/main/java/com/kbank/ui/screen/CustomerLayout.java` / `Sidebar.java` — optional navigation entry for a dedicated KYC screen.
- `kbank-ui/src/main/java/com/kbank/ui/screen/CustomersScreen.java` (`66-96`) / `CustomerDetailsScreen.java` (`65-106`) — optional admin read-only KYC status column/detail.
- `kbank-ui/src/main/java/com/kbank/ui/screen/AdminLayout.java` / `DashboardScreen.java` — optional future aggregate KYC review-count display; no review actions by default.
- `kbank-ui/src/main/java/com/kbank/ui/api/ApiClient.java` — KYC status/start/refresh HTTP methods.
- `kbank-ui/src/main/java/com/kbank/ui/util/UiErrors.java` — safe KYC error/message mapping.
- `kbank-ui/src/main/java/com/kbank/ui/components/Brand.java`, `StatusBadge.java`, `Dialogs.java` — MERIDIAN status presentation.
- `kbank-ui/src/main/resources/styles/kbank.css` — JavaFX-compatible states only; no `backdrop-filter`.

### 6.5 JavaFX — new files expected

- `screen/CustomerKycScreen.java` (or `KycVerificationScreen.java`) — status, hosted-flow launch, refresh, retry, and plain-language pending/review/declined/expired states.
- `util/KycStatus.java` / model DTOs — map backend status strings only.
- New UI tests in new files for status mapping and API HTTP contract.

### 6.6 Existing extension points that minimize change

- Env/config/bootstrap pattern: `config/AdminBootstrap.java:17-65`, `config/MasterAdminProvisioner.java:28-103`, `resources/application.properties:13-31`.
- Central JavaFX HTTP/DTO mapping: `ui/api/ApiClient.java:38-413`, `ApiException.java`, `Json.java`.
- Async UI/error handling: `ui/util/Async.java:19-44`, `ui/util/UiErrors.java:19-115`, `util/SubmissionGuard.java`.
- Reusable presentation: `components/StatusBadge.java:14-37`, `Dialogs.java`, `KButton.java`, `PageHeader.java`, `SummaryCard.java`, `Sidebar.java`.
- Navigation/session: `MainApp.java:56-93`, `SessionRole.java:34-42`, `ApplicationState.java:12-64`.
- Data access: JDBC repositories with explicit SQL row mappers plus transactional services (`JdbcUserRepository`, `JdbcCustomerRepository`, `JdbcAccountRepository`, `JdbcTransactionRepository`).

---

## 7. Required environment variables

All values must come from the process environment or a secret manager. **No value should be pasted into chat, committed, or written to `.env` files during this task.**

| Variable | Required? | Purpose | Notes |
|---|---:|---|---|
| `DIDIT_API_KEY` | Yes, when KYC enabled | Backend-only `x-api-key` | Sandbox `sk_test_...` for development; live key only after explicit approval. |
| `DIDIT_WORKFLOW_ID` | Yes | Published KYC workflow UUID | Sandbox workflow for development; not a secret but environment-specific. |
| `DIDIT_WEBHOOK_SECRET` | Yes, for webhook mode | Per-destination `secret_shared_key` for HMAC verification | Secret. Never log. Rotation `-Previous` headers must be supported. |
| `DIDIT_ENVIRONMENT` | Yes | `sandbox` or `live` guard | Development must be `sandbox`; `sandbox_scenario` rejected at runtime when live. |
| `DIDIT_KYC_ENABLED` | Recommended | Feature flag | Start `false` or observational so existing functionality is preserved. |
| `DIDIT_KYC_GATE_ENABLED` | Recommended | Gate flag | Start `false`; enable only after explicit approval of Option B. |
| `DIDIT_BASE_URL` | Optional | API base URL | Default `https://verification.didit.me`; allow a test double only in tests, never a fake success path. |
| `DIDIT_SESSION_EXPIRATION_SECONDS` | Optional | Session TTL override | Valid range 3600–2419200; otherwise workflow default applies. |
| `DIDIT_CALLBACK_URL` | Optional | Post-flow redirect | Custom schemes are accepted by Didit, but JavaFX deep-link handling is not implemented; manual refresh is the planned first slice. |
| `DIDIT_WEBHOOK_URL` | Optional | Destination registration URL | Public HTTPS only; localhost/private URLs are blocked by Didit. Configure in console if not registered programmatically. |
| `DIDIT_APPLICATION_ID` | Recommended | Webhook `application_id` allowlist | Reject webhooks from another application. |
| `DIDIT_SANDBOX_SCENARIO` | Test only | Deterministic sandbox outcome | Never set in live; use only from test configuration/sample data. |

Existing backend environment variables (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `KBANK_ADMIN_PASSWORD`, etc.) remain unchanged. Do not reuse them for Didit.

---

## 8. Implementation stages (future work; not started)

### Stage 0 — Authorization and configuration gate
- Confirm provider = Didit, choose Option A or B, approve schema/config changes.
- Obtain sandbox credentials/workflow/webhook destination from the owner through a secret store; do not paste values.
- Take a fresh timestamped backup before any source/schema change.
- Exit: written approval, backup path, no secrets in workspace.

### Stage 1 — Backend plumbing without behavior change
- Add typed config, `DiditClient`, secure HTTP error mapping, and health/config validation.
- Add schema migration for KYC session/event storage; no changes to existing `users.status` semantics.
- Add tests with a local HTTP stub; never call Didit from unit tests.
- Exit: existing backend suite remains green; migration applies to a disposable DB; no secret values in logs/source.

### Stage 2 — Customer endpoints and ownership
- Add `/api/kyc/status`, `POST /api/kyc/session`, and `POST /api/kyc/refresh` for authenticated CUSTOMER only.
- Derive owner from JWT; bind `vendor_data` to immutable internal ID.
- Reuse unfinished Didit sessions; never trust client-supplied session IDs.
- Exit: ownership tests pass for own vs other customer vs admin; no state created on unknown session.

### Stage 3 — Webhook receiver and reconciliation
- Add public signed webhook route; verify `X-Signature-V2`, timestamp, application allowlist, idempotency, and out-of-order protection.
- Re-fetch decision from Didit before applying terminal status.
- Return 2xx quickly; process asynchronously; never log body.
- Exit: synthetic HMAC tests pass; invalid/stale/foreign events change nothing.

### Stage 4 — JavaFX status/actions
- Add customer KYC screen/status card/action wired to real backend endpoints.
- Open the hosted URL in the system browser; do not expose session token or API key.
- Add refresh/retry/pending/review/declined/expired/resubmitted states using MERIDIAN styling.
- Exit: UI unit/HTTP tests pass; launch with zero CSS warnings; no fake success.

### Stage 5 — Optional enforcement/admin views
- Only if Option B approved: enforce gate in backend services with configuration and tests.
- If required: add read-only admin KYC status/list/detail; no client-side approve button unless explicitly authorized.
- Exit: regression tests prove admin/customer existing functionality unchanged.

### Stage 6 — Sandbox verification
- Run the scenario matrix in §9 using sample documents only.
- Validate webhook signature delivery via public HTTPS/tunnel or console Try Webhook; use decision polling locally where webhook delivery is unavailable.
- Exit: evidence recorded with no secrets, no live key, no real documents.

### Stage 7 — Final verification and documentation
- Re-run backend and UI suites, package both modules, launch JavaFX, update reports with actual dated evidence.
- Do not mark KYC implemented until every stage has evidence.
- Exit: final report uses PASS/FAIL/BLOCKED honestly.

### Rollback
- Feature flags disable KYC routes/UI; schema migration is forward-only, so restore from a fresh pre-migration backup if rollback is required.
- Existing customer/admin routing and API contracts remain the safety baseline.

---

## 9. Sandbox test plan

| ID | Case | Expected |
|---|---|---|
| DK-01 | Missing sandbox config with KYC enabled | Safe startup error/message; no secret printed; no fake KYC state |
| DK-02 | CUSTOMER starts session | Real Didit `session_id`/hosted URL; owner-bound `vendor_data` |
| DK-03 | Other CUSTOMER or ADMIN tries owner's session | 403/404; no session created |
| DK-04 | Repeat start while unfinished | Existing Didit session reused |
| DK-05 | Valid `X-Signature-V2` | 2xx; event deduped by `event_id` |
| DK-06 | Invalid/stale signature or foreign `application_id` | 401/4xx; no state change |
| DK-07 | Out-of-order webhook events | Newer status retained; older event ignored |
| DK-08 | Sandbox `approve` | Local status VERIFIED only after verified decision |
| DK-09 | `decline_aml_hit`, `decline_document_expired` | DECLINED; no approval |
| DK-10 | `review_aml_possible_match` | IN_REVIEW; no approval until authorized decision |
| DK-11 | `Expired`, `Abandoned`, `Kyc Expired`, `Resubmitted` | Correct local states; no premature VERIFIED |
| DK-12 | JavaFX status/action | Real backend status; refresh works; no fake success |
| DK-13 | Gate flag (if approved) | Unverified user restrictions enforced backend-side only |
| DK-14 | Secret scan | Zero Didit key/webhook secret/session token in repo/logs/UI/docs |
| DK-15 | Regression | Backend 97/0/0 and UI 185/0/0 remain green; builds/launch pass |

Sandbox rules: use `sk_test_`, sandbox workflow, Didit sample documents and scenario magic values only; no real ID documents, no live key, no live charges.

---

## 10. Blockers and decisions required

1. **Credentials:** no `DIDIT_API_KEY`, `DIDIT_WORKFLOW_ID`, `DIDIT_WEBHOOK_SECRET`, or `DIDIT_APPLICATION_ID` was supplied. This task did not request or expose them.
2. **Workflow:** no Didit workflow was created or selected; implementation needs a published sandbox KYC workflow and its UUID.
3. **Webhook delivery:** Didit blocks localhost/private URLs. A public HTTPS destination or approved tunnel is needed; otherwise local verification must use decision polling plus synthetic webhook tests.
4. **Gate policy:** Option A vs Option B must be chosen. No business-rule change is authorized by this plan alone.
5. **Admin review:** confirm whether Didit decisions are sufficient or an ADMIN manual review/override screen is required.
6. **SQL dialect:** the instructor separately clarified the database requirement as Microsoft SQL Server/T-SQL. The current deployed database remains PostgreSQL/Flyway, and a read-only compatibility audit was performed. No migration was authorized or performed. The KYC migration dialect must be decided before implementation; this task preserves PostgreSQL and all backups.
7. **Schema approval:** no migration may be applied until a fresh backup exists and the change is explicitly authorized.
8. **Desktop callback:** JavaFX deep-link handling is not implemented. The proposed first slice uses manual refresh after the hosted flow; a callback/deep-link design would be a later decision.

---

## 11. Explicit non-claims

- Didit is **not** implemented, configured, called, tested, or provisioned.
- No KYC account, session, webhook, migration, table, screen, credential, or secret was created by this task.
- Existing customer/admin authentication, account, transaction, and test results are unchanged.
- The previous final verification report remains historically valid for the work it described; only its "scope undefined" statement is superseded by this dated provider clarification.

_End of plan._
