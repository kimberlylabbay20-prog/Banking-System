# Didit KYC Integration (MERIDIAN / K BANK)

## Status
- **Implemented in code (sandbox-ready):** Yes, backend + JavaFX integration is present.
- **Verified by automated tests:** Partially (unit/mocked tests passed; DB/Testcontainers integration tests not executed in this environment).
- **Live/sandbox end-to-end with real Didit credentials:** **BLOCKED / NOT EXECUTED** (no real Didit API keys/webhook secret configured; no real Didit API calls made).
- **Workflow publication:** **NOT DONE** (and must not be done). Existing workflow ID is preserved.

## Preserved constraints
- Existing auth/transfer/ledger/admin behavior unchanged; KYC is additive.
- `KBank/` legacy directory not modified.
- KYC state is stored separately (`kyc_sessions`) and does **not** change `users.status` or account status.
- No automatic account activation/freeze/close on KYC result.
- No real identity documents/selfies/biometrics used. No secrets committed.

## Configuration (environment variables)
Set via environment / secret store (see `.env.example`). Never commit real values.

| Variable | Default | Purpose |
|---|---|---|
| `DIDIT_API_BASE_URL` | `https://verification.didit.me` | Didit verification API base URL. |
| `DIDIT_API_KEY` | (empty) | **Secret.** Server-side Didit API key (`x-api-key`). Required for session creation/decision retrieval. |
| `DIDIT_WORKFLOW_ID` | `c86a81e4-5230-4b86-9f1a-d2a5d06dc4c0` | Existing Didit workflow ID (sandbox). Preserved. |
| DIDIT_WEBHOOK_SECRET | (empty) | **Secret.** Webhook HMAC secret from Didit console. Required for webhook verification. |
| DIDIT_WEBHOOK_SECRET_PREVIOUS | (empty) | Optional previous webhook secret during Didit secret rotation (accepts -Previous signatures). |
| `DIDIT_WEBHOOK_MAX_SKEW_SECONDS` | `300` | Max allowed webhook timestamp skew (replay/stale protection). |
| `DIDIT_CALLBACK_URL` | (empty) | Optional callback/redirect URL sent to Didit session creation (only if configured/allowed in Didit). |
| `DIDIT_ENVIRONMENT` | `sandbox` | Local config label (`sandbox`/`production`); does not publish workflows. |

## Backend API endpoints

### Authenticated customer endpoints (JWT required, `ROLE_CUSTOMER`/authenticated user with customer profile)
- `GET /api/kyc/me`
  - Returns current customer's KYC status/view. Ownership is derived from the authenticated principal (no customer ID from client).
  - Returns a safe "not started" view when no session row exists.
- `POST /api/kyc/sessions`
  - Creates or resumes a Didit verification session for the authenticated customer.
  - Uses stable internal `vendor_data = kbank:cust:{customerId}`.
  - Reuses existing in-progress/review session URL when present; creates a new Didit session only when allowed (not started/declined/abandoned/expired/incomplete states).
  - Returns hosted `verificationUrl` for the JavaFX client to open in system browser.
  - Does not expose API key/webhook secret/session token.

### Webhook endpoint (public, signature-verified; no JWT)
- `POST /api/webhooks/didit`
  - Security: permitAll in Spring Security, but request is rejected unless signature/timestamp are valid.
  - Verifies `X-Timestamp` freshness (max skew configurable, default 300s).
  - Verifies `X-Signature-V2` (HMAC-SHA256 over canonicalized JSON payload). Also supports legacy `X-Signature` (raw-body HMAC) only when V2 is absent.
  - Requires configured `DIDIT_WEBHOOK_SECRET`; missing/invalid/stale signature => `401`.
  - Parses payload, dedupes by `event_id` (`kyc_webhook_events` unique constraint). Duplicate events return `200` with no side effects.
  - Only `status.updated`-style events are processed; unknown event types are acknowledged/ignored safely.
  - On valid status update: retrieves authoritative decision from Didit (`GET /v3/session/{session_id}/decision/`), maps status, updates `kyc_sessions`, writes audit log.
  - If decision retrieval fails transiently, endpoint returns `502` so Didit can retry.
  - Response is prompt JSON `{ "status": "ok" }` on accepted/ignored-valid events.

## Data model (Flyway V6)
`V6__create_kyc_tables.sql` adds:
- `kyc_sessions` (one row per customer, unique `customer_id`; unique `didit_session_id`/`vendor_data`)
  - stores Didit session IDs/URL/status/decision/timestamps/sanitized decision payload JSON/metadata JSON.
  - does **not** store raw identity document images/biometrics.
- `kyc_webhook_events` (unique `event_id`) for idempotent webhook processing.
- `kyc_audit_logs` for KYC lifecycle/webhook audit events (no sensitive identity document data).

## JavaFX UI behavior
- `CustomerDashboardScreen` includes a KYC section (`KycSection`).
- UI calls backend only (`GET /api/kyc/me`, `POST /api/kyc/sessions`).
- Shows clear status (Not started / In progress / In review / Approved / Declined / Expired / Abandoned).
- "Start/Continue/Open Verification Link" opens backend-returned hosted Didit URL in system browser.
- "Refresh Status" reloads backend status.
- No Didit secrets are stored in UI.

## Webhook configuration (Didit console)
1. In Didit Console (Sandbox app for workflow `c86a81e4-5230-4b86-9f1a-d2a5d06dc4c0`), configure webhook endpoint to:
   - `https://<your-public-backend-host>/api/webhooks/didit`
2. Subscribe to at least `status.updated` (safe to receive others; non-status events are ignored).
3. Copy the webhook signing secret into `DIDIT_WEBHOOK_SECRET` (server env only).
4. Ensure backend has `DIDIT_API_KEY` and `DIDIT_WEBHOOK_SECRET` set.
5. For local testing, expose backend via a public HTTPS tunnel (Didit cannot reach localhost). Use sandbox only.

## Sandbox testing checklist (no real identity data)
- [ ] Set `DIDIT_API_KEY`, `DIDIT_WEBHOOK_SECRET`, keep `DIDIT_WORKFLOW_ID=c86a81e4-5230-4b86-9f1a-d2a5d06dc4c0`, `DIDIT_ENVIRONMENT=sandbox`.
- [ ] Start backend and login as a CUSTOMER in JavaFX.
- [ ] Click Start Verification; confirm browser opens Didit hosted URL.
- [ ] Complete sandbox verification using Didit sandbox/sample test data only (no real IDs/selfies).
- [ ] Confirm Didit webhook reaches `/api/webhooks/didit` and status updates to Approved/Declined/In Review as applicable.
- [ ] Click Refresh Status in UI and confirm displayed status matches backend.
- [ ] Repeat same webhook event (or resend) and confirm no duplicate side effects (event deduped).
- [ ] Confirm no account/user status changes occurred due to KYC result.

## Troubleshooting
- **503 "Verification service is not configured"**: missing `DIDIT_API_KEY` or `DIDIT_WORKFLOW_ID`.
- **401 on webhook**: missing/invalid `DIDIT_WEBHOOK_SECRET`, bad signature, stale/missing `X-Timestamp`.
- **502 from webhook**: signature accepted but decision retrieval failed; Didit should retry.
- **Status not updating in UI**: webhook not configured/reachable; use Refresh Status; check backend logs/audit tables.
- **409 start session**: verification already approved for the customer (by design).

## Manual steps still required (blocked externally)
- Provide real sandbox `DIDIT_API_KEY` (secret) in environment.
- Provide/configure `DIDIT_WEBHOOK_SECRET` in environment.
- Register public webhook URL in Didit Console for the sandbox workflow/app.
- Confirm workflow `c86a81e4-5230-4b86-9f1a-d2a5d06dc4c0` remains in Sandbox and is the intended workflow.
- Run end-to-end sandbox verification with Didit sample data (no real identity docs/biometrics).

## Security notes
- Secrets are env-only; never logged; never returned to JavaFX.
- Webhook payload is not trusted before HMAC + timestamp validation.
- Decision is retrieved from Didit API after verified webhook.
- Decision payload persisted is sanitized (identity document/image/biometric fields removed).
- Audit logs contain IDs/status/outcomes only.
