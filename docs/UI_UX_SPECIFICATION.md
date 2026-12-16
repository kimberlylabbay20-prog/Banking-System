# K BANK — UI/UX Specification

## Document Control
- Project: K BANK (ITB 152)
- Status: **Final as-built UI/UX specification, verified 2026-12-14** (JavaFX native frontend + supplemental Thymeleaf web UI)
- Current UI evidence: `kbank-ui` JavaFX customer+admin client, programmatic screens, `kbank.css`, Java `HttpClient`; backend Thymeleaf shells + static JS.

## 1. Design Direction (Official)
**Premium, restrained, professional banking desktop UI.**

| Token | Direction |
|---|---|
| Primary | Navy blue (`#0B1F3B` / `#12345B` range) |
| Surface | White / near-white (`#FFFFFF`, `#F7F9FC`) |
| Text | Navy/charcoal (`#142033`, `#4B5B70`) |
| Accent | Muted steel blue/teal only for focus/status; never neon |
| Success/Warning/Danger | Muted green/amber/red, accessible contrast |
| Typography | Clean sans-serif (Segoe UI/Inter equivalent available on Windows/JavaFX) |
| Layout | Desktop sidebar + content area, consistent spacing |
| Components | Clear forms, readable tables, subtle borders, restrained radius |

### Explicitly Avoid
- Generic AI-looking dashboard templates
- Excessive gradients
- Excessive rounded cards
- Unnecessary icons
- Decorative clutter
- Fake charts
- Fake functionality

## 2. UX Principles (Applied)
- Clarity over decoration: controls map to real backend capabilities.
- Safe banking actions: confirmations for destructive/state-changing actions (freeze/close/transfer/deposit/withdraw/profile save/account open).
- Visible system status: loading, empty, success, error, disabled states.
- Role-appropriate navigation: customer and admin see only relevant screens.
- Accessible form flow and visible validation/error messages.

## 3. Information Architecture / Screen Inventory

### A. Shared Screens (Implemented)
| Screen | Purpose | Primary Actions | States |
|---|---|---|---|
| Login | Authenticate user | Sign in | idle, validating, loading, invalid creds, role-denied, network/session error |
| Session Expired / Unauthorized | Recover session | Return to login | info (session-expired message) |

### B. Customer Screens (Implemented in JavaFX)
| Screen | Purpose | Primary Actions | Data/API |
|---|---|---|---|
| Customer Dashboard | Account snapshot | View balances, navigate | `/api/accounts`, `/api/customers/me` |
| My Accounts | List own accounts | Open account, view details | `/api/accounts`, POST `/api/accounts` |
| Account Details | Balance + actions | Deposit/withdraw/transfer shortcuts, view history | `/api/accounts/{id}`, `/api/accounts/{id}/balance`, transactions |
| Transfer Funds (REQ-004) | Send money | Submit transfer (with confirmation) | POST `/api/transfers` |
| Transaction History | Review movements | Paginate/view details | `/api/accounts/{id}/transactions` |
| Transaction Details | Inspect transaction | Read-only | `/api/transactions/{id}` |
| Profile | View/update contact info | Save profile (with confirmation) | `/api/customers/me` GET/PUT |

### C. Administrator Screens (Implemented in JavaFX)
| Screen | Purpose | Primary Actions | Data/API |
|---|---|---|---|
| Admin Dashboard | Operational overview | Navigate | admin lists |
| Customers | View customer list | View details | `/api/admin/customers` |
| Customer Details | Inspect customer/profile | View linked context | admin endpoints |
| Accounts | View/manage accounts | Freeze/unfreeze/close/view | `/api/admin/accounts*` |
| Account Details | Account status/balance | Freeze/unfreeze/close (with confirmation) | admin account endpoints |
| Transactions | Global ledger view | Paginate/view details | `/api/admin/transactions` |
| Transaction Details | Inspect transaction | Read-only | selected transaction |

### D. KYC Screens (Not Implemented — Didit Provider Confirmed 2026-12-15)
| Screen | Status | Notes |
|---|---|---|
| Customer Didit Verification / Status | **Not implemented** | Provider confirmed as Didit; backend-owned session/webhook/decision flow planned in `docs/DIDIT_KYC_INTEGRATION_PLAN.md` |
| Admin KYC Status View (optional) | **Not implemented** | Read-only status only unless manual review is explicitly approved; no admin override by default |

## 4. Layout and Navigation
- Left sidebar: logo/app name, role label, nav items, logout.
- Top content header: page title, short subtitle/context, primary action where applicable.
- Content body: cards/tables/forms with consistent padding and readable width.
- No hidden gestures; actions are visible as buttons/menu items.
- JavaFX role routing: login -> `/api/me` -> customer or admin shell; non-allowed roles are denied with a safe message.

## 5. Component Standards

### Forms
- Labels above inputs; required indicators.
- Inline validation messages before submit where possible.
- Submit buttons disabled while request is in flight (`SubmissionGuard`).
- Password field masked with explicit show/hide control.
- Money inputs: numeric, decimal, positive, max 2 dp.

### Tables
- Clear columns with row action buttons labeled (`View`, `Freeze`, `Unfreeze`, `Close`, etc.).
- Empty table message shown in context.
- Pagination controls for transaction history.

### Status Indicators
- Account: ACTIVE, FROZEN, CLOSED (text + color; not color alone).
- User: ACTIVE/INACTIVE/LOCKED.
- KYC: not implemented; planned Didit statuses (pending, in review, verified, declined, expired, resubmitted) will be backend-sourced only.

### Dialogs
- Confirmation required for freeze/close/transfer/deposit/withdraw/profile save/account open.
- Destructive dialogs state consequences plainly.
- Success/error dialogs are concise and factual.

### Loading / Empty / Error States
- Loading indicators during async work.
- Empty states: plain message and next action.
- Error: safe backend message fallback (`UiErrors`), retry action where appropriate.

## 6. Accessibility & Usability
- Contrast follows the navy/white restrained palette (WCAG-AA target).
- Focus visible on inputs/buttons.
- Readable font sizes and desktop layout.
- No icon-only critical actions.
- Keyboard submit supported for login/forms.

## 7. Security UX Rules
- Never display password/hash/token.
- JWT kept in memory only in the JavaFX client; cleared on logout/session expiry/role denial.
- Role-denied users see a safe message and return to login.
- Transfer confirmation summary shown before submit (source, destination, amount).
- Web UI (supplemental) stores JWT in `localStorage` and escapes rendered values; this is a documented dev/demo tradeoff.

## 8. Native Frontend Completion Criteria (REQ-002)
| Criterion | Status |
|---|---|
| JavaFX app supports required roles and end-to-end flows against backend API | **Met** (customer + admin flows implemented) |
| Transfer flow available in native UI (minimum REQ-004) | **Met** |
| KYC screen flow via Didit | **Not met** (provider confirmed 2026-12-15; not implemented) |
| No dead buttons/fake charts/placeholders presented as real features | **Met** (code review) |
| Visual consistency with navy/white professional system across screens | **Met in code; visual pixel sign-off pending** |

## 9. Verification Notes
- UI automated tests: **164 run / 0 failures / 0 errors / 0 skipped**.
- JavaFX app launches (`K BANK - Sign In`) and, after the CSS BOM fix, loads styles with **0 CSS warnings**.
- Live click-through login was blocked by desktop focus contention in the QA environment; the login/API path is covered by smoke and unit tests. See `docs/QA_REPORT.md` §9.
- Supplemental web UI pages/assets return 200 and use the same REST API; transfer confirmation is present.

## 10. Dated Didit KYC UI Clarification (2026-12-15) — NOT IMPLEMENTED

- The instructor confirmed **Didit** as the required KYC provider. This section is a plan; no KYC screen, CSS state, API method, session or test was added.
- Hosted flow: the JavaFX customer screen calls the backend, receives only a hosted verification `url`, opens it in the system browser, and then displays backend-sourced status. The desktop app never receives `DIDIT_API_KEY`, `session_token`, raw decision data or documents.
- Planned customer actions: `Start verification`, `Continue verification`, `Refresh status`, `Retry`, and plain-language states for `Not Started`, `In Progress`, `Awaiting User`, `In Review`, `Resubmitted`, `Approved/VERIFIED`, `Declined`, `Expired`, `Abandoned`, and `Kyc Expired`.
- Planned touchpoints: `LoginScreen` (non-authoritative notice only), `RegistrationScreen` (disclosure only), `CustomerDashboardScreen` (status card), `CustomerProfileScreen` (read-only summary), `CustomerLayout`/`Sidebar` (optional navigation), and optional read-only admin status columns in `CustomersScreen`/`CustomerDetailsScreen`.
- New dedicated screen expected: `kbank-ui/src/main/java/com/kbank/ui/screen/CustomerKycScreen.java` (or equivalent); shared API additions in `ApiClient.java`, safe messages in `UiErrors.java`, and JavaFX-compatible state styling in `kbank.css`. No `backdrop-filter` or CSS unsupported by JavaFX.
- Backend endpoints the UI will use: `GET /api/kyc/status`, `POST /api/kyc/session`, `POST /api/kyc/refresh`. Optional read-only admin endpoints require ADMIN. The UI never flips status locally.
- Gate UX: start observational (`DIDIT_KYC_GATE_ENABLED=false`). If an enforced gate is later approved, restrictions must be enforced by backend services; UI messages may explain them but must not be the authority.
- Sandbox-only: use Didit sandbox workflow, sample documents and deterministic scenarios; no real identity documents or live keys.
- Configuration names only: `DIDIT_API_KEY`, `DIDIT_WORKFLOW_ID`, `DIDIT_WEBHOOK_SECRET`, `DIDIT_ENVIRONMENT`, `DIDIT_APPLICATION_ID`, `DIDIT_KYC_ENABLED`, `DIDIT_KYC_GATE_ENABLED`, `DIDIT_BASE_URL`, `DIDIT_SESSION_EXPIRATION_SECONDS`, `DIDIT_CALLBACK_URL`, `DIDIT_WEBHOOK_URL`, `DIDIT_SANDBOX_SCENARIO`.
- Planned UI tests are recorded in `docs/TEST_PLAN.md` §13 (DK-11/DK-12/DK-14/DK-15). No UI test was run for Didit in this task.