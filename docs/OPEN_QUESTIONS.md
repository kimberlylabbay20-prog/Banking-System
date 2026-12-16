# K BANK — Open Questions

## Document Control
- Project: K BANK (ITB 152)
- Status: **Updated 2026-12-14 (end of Step 9)**
- Purpose: Record blocking/clarifying questions. REQ-003 and REQ-005 remain NEEDS CLARIFICATION per instructor notes.

## Blocking Clarifications

| ID | Requirement | Question | Why It Matters | Current Verified Evidence | Impact if Unanswered | Current Status |
|---|---|---|---|---|---|---|
| OQ-001 | REQ-003 SQL/database | What does the handwritten SQL/database note require? (plain SQL/JDBC only; PostgreSQL usage; ERD/normalization deliverables; SQL script submission; no ORM; specific DBMS?) | Determines acceptable deliverable format | PostgreSQL + Flyway SQL migrations V1–V5 + JDBC `NamedParameterJdbcTemplate` are implemented and tested; no ERD/normalization artifact was produced | May deliver wrong artifact (miss required SQL script/ERD or over-engineer) | **Open** |
| OQ-002 | REQ-005 KYC | What minimum KYC scope is required? (profile fields only; ID type/number; document upload; verification status; admin approve/reject workflow; customer resubmission) | Defines schema, APIs, screens and tests | No KYC model/API/UI/migration exists; none was invented. **Provider confirmed as Didit on 2026-12-15; see clarification below.** | Cannot implement KYC correctly; risk of missing required workflow | **Answered at provider level — Didit required; detailed workflow/gate decisions pending** |
| OQ-003 | REQ-004 Online transactions | Is fund transfer alone sufficient as the “online transaction” example, or are additional online transaction types required (bill pay, merchant pay, scheduled transfer, etc.)? | Defines minimum feature scope | Fund transfer, deposit and withdraw are implemented end-to-end and tested | Scope creep or under-delivery | **Open** (transfer minimum is met) |
| OQ-004 | REQ-002 Native Frontend | Must the JavaFX native frontend cover both customer and admin flows, or is admin-only JavaFX acceptable? Is the existing Thymeleaf web UI acceptable/required as supplemental? | Determines frontend completion scope | `kbank-ui` now covers **both customer and admin** flows; backend also serves Thymeleaf web shells using the same API | Major UI scope decision / acceptance risk | **Open** (implementation chose customer+admin JavaFX) |
| OQ-005 | Submission scope | Which modules are final deliverables: `kbank-backend` + `kbank-ui` only, or also legacy `KBank/`? | Avoids grading/demo confusion | `KBank/` remains a skeleton placeholder; `kbank-backend` and `kbank-ui` are the active, tested modules | Wrong module demonstrated/submitted | **Open** |

## Non-Blocking but Important

| ID | Question | Current Position (verified) | Risk |
|---|---|---|---|
| OQ-006 | Should transaction history be exposed to customers in native JavaFX, or is transfer capability enough? | **Implemented.** Customer history and detail screens exist in JavaFX and are tested. | Low (extra scope already delivered) |
| OQ-007 | Is account creation customer self-service, admin-only, or both? | **Customer self-service implemented** (POST `/api/accounts`) plus admin visibility/management. | Permission mismatch if instructor expected admin-only |
| OQ-008 | Are external integrations (real SMS/email/ID verification) expected for KYC? | **Superseded 2026-12-15:** external identity verification via **Didit** is required. No integration is built yet. | Wrong scope if still assumed unnecessary |
| OQ-009 | Required demo/deployment format? (local run, Docker, packaged JAR, DB script, screenshots/video) | Local Maven run + Docker/Postgres documented; packaged JAR build verified. No video/screenshots package beyond QA captures. | Demo friction |
| OQ-010 | Should balances support currency formatting/localization beyond PHP/decimal display? | Kept simple decimal formatting with `NUMERIC(19,2)` / `BigDecimal`. | Cosmetic mismatch |
| OQ-011 | Is there a required admin bootstrap/default credential for grading? | **Env-based bootstrap implemented** (`ADMIN_BOOTSTRAP_USERNAME`/`PASSWORD`/`EMAIL`); no hardcoded credentials. | Grader cannot access admin if env vars not set |
| OQ-012 | May an admin close an account that still has a non-zero balance? | Current API allows non-closed -> CLOSED. Flagged as financial-integrity risk in QA report. | Funds stranded / grading concern |
| OQ-013 | Is server-side logout/token revocation required? | Not implemented; logout is client-side only and JWTs are stateless until expiry. | Security expectation mismatch |

## Decisions Needed Before Further Coding
1. Confirm REQ-003 deliverable format (OQ-001).
2. Confirm REQ-005 minimum KYC workflow/fields (OQ-002).
3. Confirm REQ-004 scope beyond transfer/deposit/withdraw (OQ-003).
4. Confirm whether JavaFX customer+admin coverage is sufficient and whether Thymeleaf is required (OQ-004).
5. Confirm deliverable module set and demo format (OQ-005/OQ-009).
6. Decide close-with-balance policy (OQ-012) and token-revocation expectation (OQ-013).

## 2026-12-15 Clarification — Didit KYC

- The instructor explicitly identified **Didit** as the required KYC provider. REQ-005 is no longer "provider undefined"; it is "provider confirmed, implementation not started".
- OQ-002 is therefore answered at provider level. Remaining local decisions: which Didit workflow features are enabled, whether KYC approval is a hard gate for account creation/transactions, and whether any admin manual-review action is required in addition to Didit webhooks.
- OQ-008 is superseded: an external identity-verification integration is required, but only with Didit and only in sandbox for development.
- No source code, schema, migration, account, or secret was created or modified by this clarification. See `docs/DIDIT_KYC_INTEGRATION_PLAN.md`.

## Change Log
- 2026-12-12: Initial open-questions register created from audit findings.
- 2026-12-14: Updated with Step 8/9 verified implementation status; added OQ-012/OQ-013 from QA findings; marked OQ-006/OQ-007 as implemented positions.
- 2026-12-15: Confirmed Didit as REQ-005 provider; added planning-only clarification; no implementation performed.
