# K BANK — Implementation Roadmap

## Document Control
- Project: K BANK (ITB 152)
- Status: **Final roadmap with execution status (2026-12-14)**
- Constraint: No application source/schema/build changes were made during Step 9 documentation.

## 1. Delivery Strategy
- Preserve existing Java stack (Spring Boot + JavaFX + PostgreSQL/Flyway).
- Stabilize security/integrity before adding new scope.
- Close REQ-003/REQ-005 clarification early to avoid rework.
- Deliver in vertical slices with test evidence per phase.

## 2. Phases

### Phase 0 — Clarification & Scope Lock (blocking)
**Goal:** resolve ambiguous requirements and confirm deliverables.
- Tasks:
  - Confirm OQ-001 (SQL note), OQ-002 (KYC scope), OQ-003 (online tx scope), OQ-004 (native UI coverage), OQ-005 (deliverable modules).
  - Freeze REQ traceability statuses and acceptance criteria.
- **Status: PARTIALLY UPDATED 2026-12-15.** OQ-002 provider question is now resolved: Didit is required. OQ-001/OQ-003/OQ-004/OQ-005 remain as recorded. The system was implemented/tested using conservative assumptions (SQL present; KYC not built; transfer is the minimum REQ-004; JavaFX covers customer+admin; Thymeleaf treated as supplemental).
- Dependencies: instructor response.
- Acceptance criteria: OQ-001..OQ-005 answered or explicitly deferred with assumptions approved.
- Risks: wrong implementation scope.
- Rollback: documentation-only updates.

### Phase 1 — Baseline Stabilization & Security Hardening
**Goal:** make current implemented features safe and reproducible.
- Tasks:
  - Rotate/remove exposed secrets; enforce env-only config; sanitize `.env` handling. **Partial** — defaults are documented as dev-only risk; local `.env` still exists and must be rotated/removed before distribution.
  - Fix deposit/withdraw snapshot race (locked consistent read). **Done.**
  - Normalize ownership error behavior (avoid existence leak). **Done.**
  - Add login throttling/lockout design (minimum viable). **Not implemented.**
  - Run and capture backend/UI test reports. **Done.**
- **Status: MOSTLY COMPLETE.** Core integrity fixes and full test evidence are complete; operational secret hygiene and rate limiting remain open.
- Acceptance criteria: backend+UI tests pass; no default secrets in runtime config; deposit/withdraw concurrency test passes.
- Actual evidence: backend 88/0/0, UI 164/0/0, smoke 101/101 (`docs/QA_REPORT.md`).
- Risks: behavior change in error codes; migration/config drift.
- Rollback: revert code changes via VCS; restore DB backup if schema touched.

### Phase 2 — Database & Audit Foundation
**Goal:** strengthen SQL deliverable and auditability (REQ-003 support).
- Tasks:
  - Add V6 migration (`balance >= 0` check, `audit_events` table). **Not implemented.**
  - Add audit logging for admin/money/security events. **Not implemented.**
  - Prepare SQL deliverable artifacts per REQ-003 clarification (ERD/scripts/notes). **Not completed** (awaiting OQ-001).
- **Status: NOT STARTED (deferred).** Existing V1–V5 schema is implemented and verified.
- Dependencies: Phase 1 baseline green.
- Acceptance criteria: migrations apply cleanly; audit rows created for critical actions; SQL deliverable package ready.
- Risks: constraint migration fails on bad data.
- Rollback: DB backup restore.

### Phase 3 — Native Frontend Completion (REQ-002, REQ-004)
**Goal:** complete JavaFX role flows for required banking operations.
- Tasks:
  - Add session routing by role (customer/admin). **Done.**
  - Build customer JavaFX screens: dashboard/accounts/transfer/history/profile. **Done** (includes account details and transaction details).
  - Wire transfer end-to-end in native UI (minimum REQ-004). **Done.**
  - Improve loading/empty/error/confirmation states and visual consistency. **Done** (submission guard, confirmations, retry/empty/error states).
  - Keep admin screens functional. **Done.**
- **Status: COMPLETE for implemented scope.** Customer and admin JavaFX flows exist and are covered by 164 UI tests. Live click-through login remains manually blocked in the QA environment by desktop focus contention; launch/render/CSS are verified.
- Acceptance criteria: customer can login and perform fund transfer in JavaFX; admin can manage accounts; no fake/dead actions.
- Actual evidence: UI tests 164/0/0; code review; app launch with 0 CSS warnings; API smoke covers underlying flows.
- Risks: UI scope larger than expected; API contract mismatches.
- Rollback: feature-flag new screens/routes; keep admin portal usable.

### Phase 4 — KYC Implementation (REQ-005, Didit provider confirmed 2026-12-15)
**Goal:** deliver KYC end-to-end through Didit without weakening existing auth/ownership.
- Tasks:
  - Add V7 KYC migration.
  - Implement KYC model/repo/service/controller/DTOs.
  - Add JavaFX customer KYC submission/status screen.
  - Add admin KYC review screen/actions.
  - Add audit + authorization tests.
- **Status: PLANNED / NOT STARTED.** Provider is confirmed as Didit, but no Didit code, schema, UI, credentials, webhook, or tests were added. Execution requires explicit go-ahead and the sandbox inputs listed in `docs/DIDIT_KYC_INTEGRATION_PLAN.md`.
- Dependencies: approved Didit plan; Didit sandbox application/key/workflow/webhook secret; decision on KYC gating; fresh DB backup before any migration.
- Acceptance criteria: confirmed KYC workflow passes API/UI tests; unauthorized access blocked.
- Risks: unclear scope causes rework.
- Rollback: disable KYC routes/screens; keep core banking flows intact.

### Phase 5 — Verification, Packaging & Submission
**Goal:** produce defensible evidence for grading/demo.
- Tasks:
  - Run full test suites and capture reports. **Done.**
  - Produce demo script (admin + customer transfer + KYC if in scope). **Not produced as a separate artifact; QA smoke script exists.** KYC via Didit is now required but is not yet implemented.
  - Package run instructions (DB + backend + JavaFX). **Done** (PROJECT_OVERVIEW / backend README / this roadmap).
  - Final traceability review against REQ-001..REQ-005. **Done** (`docs/REQUIREMENTS_TRACEABILITY.md`, `docs/QA_REPORT.md`).
- **Status: COMPLETE for Step 8/9 documentation and test evidence; packaging/demo polish optional.**
- Acceptance criteria: all mandatory requirements marked implemented/clarified with evidence; demo reproducible.
- Actual evidence: `docs/QA_REPORT.md`, updated docs, 88/164/101 passing evidence.

## 3. Dependency Map
- OQ clarifications -> Phase 4 and REQ-003/REQ-005 closure.
- Phase 1 -> Phase 3/4 (stable API/security). **Satisfied for implemented scope.**
- Phase 2 -> Phase 4 (audit/KYC schema foundation). **Open.**
- Phase 3 + Phase 4 -> Phase 5. **Phase 5 completed for non-KYC scope.**

## 4. Suggested Timeline (Course-sized, adjustable)

| Phase | Estimate | Exit Artifact | Actual Status |
|---|---:|---|---|
| Phase 0 | 0.5-1 day | clarified requirements notes | Open (OQ-001..OQ-005) |
| Phase 1 | 1-2 days | green test reports + security fixes | Mostly complete |
| Phase 2 | 1 day | V6 migration + audit/log evidence | Not started |
| Phase 3 | 2-3 days | JavaFX customer+admin flows demo | Complete |
| Phase 4 | 1-3 days (scope-dependent) | KYC end-to-end demo | Blocked |
| Phase 5 | 0.5-1 day | submission package | Complete for Step 8/9 evidence |

## 5. Risks & Mitigations
| Risk | Impact | Mitigation / Current Status |
|---|---|---|
| KYC scope ambiguity | rework | Phase 4 blocked until OQ-002 answered; no fake KYC built. |
| Native frontend scope underestimated | incomplete REQ-002 | Customer + admin flows implemented and tested. |
| Concurrency/integrity defects | incorrect balances | Regression/concurrency tests pass; row locks in place. |
| Secret leakage | security failure | `.env` must be rotated/removed; defaults documented; startup warns on default JWT secret. |
| Testcontainers/Docker unavailable | no evidence | External PostgreSQL fallback used; evidence captured. |
| Desktop UI automation blocked | incomplete live E2E | API smoke + 164 UI tests + launch/CSS evidence recorded. |

## 6. Rollback Strategy
- Code: small commits per phase; revert by commit/tag (workspace is not currently a Git repo).
- DB: backup before V6/V7; Flyway forward-only in normal flow, restore backup for rollback.
- Config: keep `.env.example` placeholders; never rollback to exposed secrets.
- UI: preserve existing admin portal path while adding customer flows.

## 7. Definition of Done (Project)

| Requirement | Definition | Status (2026-12-14) |
|---|---|---|
| REQ-001 | Backend API documented, secured, tested | **Met** |
| REQ-002 | Native JavaFX frontend runs and supports required flows | **Met** (customer + admin); manual click-through sign-off pending |
| REQ-003 | SQL/database deliverable matches instructor clarification | **Partially met** (SQL/Flyway/JDBC implemented; artifact format pending OQ-001) |
| REQ-004 | Fund transfer works end-to-end with integrity | **Met** |
| REQ-005 | KYC implemented via Didit per confirmed provider | **Not met** (provider confirmed 2026-12-15; implementation not started; plan in `docs/DIDIT_KYC_INTEGRATION_PLAN.md`) |
| Traceability | Matrix shows evidence for every REQ | **Met** (`docs/REQUIREMENTS_TRACEABILITY.md`) |
## 8. Step 6C Customer Dashboard Completion (2026-12-15)
- **Status: COMPLETE for implemented/tested scope.** Step 6C had been intentionally skipped while the surrounding customer modules (6A, 6B, 6D-6G) were completed.
- Work performed: audited the existing dashboard against the approved Step 6C requirements and closed the actual gaps rather than rebuilding it.
  - Real customer name in the welcome section from `/api/customers/me`, with safe fallbacks.
  - Available balance excludes CLOSED accounts; BigDecimal aggregation, no fabricated totals; missing included balances show an unavailable state.
  - Independent section states so one failed transaction request no longer hides loaded accounts.
  - Request-sequence guard against stale dashboard responses.
  - Recent transactions use existing `TransactionDisplay` labels/signing and real empty states.
  - Quick actions route through existing `CustomerLayout` navigation.
- **Actual evidence:** UI suite **177 run / 0 failures / 0 errors / 0 skipped** (`CustomerDashboardModelTest` now 22 tests). Backend and DB untouched.
- **Limitations:** no live backend/PostgreSQL was available; live customer-data rendering and JavaFX click-through remain manual checks (desktop focus contention documented in Step 8).
- **Scope unchanged:** REQ-001..REQ-005 statuses and open questions remain as recorded above; no KYC work was added.

## 9. Dated Clarification (2026-12-15) — Didit KYC Planning

- REQ-005 provider is now confirmed as **Didit**. Phase 4 changes from "scope undefined" to "planned but not implemented".
- This roadmap is not an implementation record for KYC. No Didit API call, workflow, webhook, database migration, UI screen, account, or secret was created.
- Execution order and exact affected files are in `docs/DIDIT_KYC_INTEGRATION_PLAN.md`. Developer testing must remain in Didit sandbox with synthetic/sample data only.
