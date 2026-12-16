# K BANK — Database Design

## Document Control
- Project: K BANK (ITB 152)
- Status: **Final as-built schema (V1–V5) plus documented candidate migrations; verified 2026-12-14**, with dated Didit KYC planning clarification 2026-12-15.
- DBMS (implemented): PostgreSQL (Flyway-managed). REQ-003 handwritten note still requires confirmation; a separate instructor clarification mentioned Microsoft SQL Server/T-SQL, but no database migration was performed.
- Dated clarification (2026-12-15): Didit is the confirmed KYC provider. Planned KYC tables are in §8. **No schema, migration, or data was changed.**

## 1. Implemented Schema (Audited and Migrated)

### V1 `users`
| Column | Type | Constraints | Notes |
|---|---|---|---|
| id | BIGINT identity | PK | |
| username | VARCHAR(50) | NOT NULL, UNIQUE | login identifier |
| email | VARCHAR(255) | NOT NULL, UNIQUE | |
| password_hash | VARCHAR(255) | NOT NULL | BCrypt hash only |
| role | VARCHAR(20) | NOT NULL, CHECK (`CUSTOMER`,`ADMIN`) | |
| status | VARCHAR(20) | NOT NULL, CHECK (`ACTIVE`,`INACTIVE`,`LOCKED`) | |
| created_at/updated_at | TIMESTAMPTZ | NOT NULL default now | |

### V2 `customers`
| Column | Type | Constraints | Notes |
|---|---|---|---|
| id | BIGINT identity | PK | |
| user_id | BIGINT | NOT NULL, UNIQUE, FK -> users(id) RESTRICT | 1:1 profile |
| first_name/middle_name/last_name | VARCHAR | name rules | middle nullable |
| phone | VARCHAR(30) | nullable | |
| address | VARCHAR(255) | nullable | |
| created_at/updated_at | TIMESTAMPTZ | NOT NULL | |

### V3 `accounts`
| Column | Type | Constraints | Notes |
|---|---|---|---|
| id | BIGINT identity | PK | internal ID |
| customer_id | BIGINT | NOT NULL, FK -> customers(id) RESTRICT | ownership |
| account_number | VARCHAR(20) | NOT NULL, UNIQUE | public number (`KB...`) |
| account_type | VARCHAR(20) | CHECK (`SAVINGS`,`CHECKING`) | |
| balance | NUMERIC(19,2) | NOT NULL default 0.00 | money-safe |
| status | VARCHAR(20) | CHECK (`ACTIVE`,`FROZEN`,`CLOSED`) | |
| created_at/updated_at | TIMESTAMPTZ | NOT NULL | |

### V4 `transactions`
| Column | Type | Constraints | Notes |
|---|---|---|---|
| id | BIGINT identity | PK | |
| reference_number | VARCHAR(64) | NOT NULL, UNIQUE | |
| account_id | BIGINT | NOT NULL, FK -> accounts(id) RESTRICT | ledger owner account |
| related_account_id | BIGINT | nullable FK -> accounts(id) RESTRICT | transfer counterparty |
| transaction_type | VARCHAR(20) | CHECK (`DEPOSIT`,`WITHDRAWAL`,`TRANSFER_IN`,`TRANSFER_OUT`) | |
| amount | NUMERIC(19,2) | NOT NULL, CHECK > 0 | |
| balance_before | NUMERIC(19,2) | NOT NULL | snapshot |
| balance_after | NUMERIC(19,2) | NOT NULL | snapshot |
| description | TEXT | nullable | |
| created_at | TIMESTAMPTZ | NOT NULL | immutable event time |

Trigger: `prevent_transaction_mutation()` + `trg_transactions_immutable` rejects UPDATE/DELETE on `transactions`.

### V5 indexes
- `idx_accounts_customer_id`
- `idx_transactions_account_id`
- `idx_transactions_related_account_id`
- `idx_transactions_created_at`

## 2. Entity Relationships
- `users 1..1 customers` (`customers.user_id` unique FK)
- `customers 1..* accounts`
- `accounts 1..* transactions` (as `account_id`)
- `accounts 0..* transactions` (as `related_account_id`, transfer linkage)

## 3. Integrity Assessment (Verified)
| Control | Status | Evidence |
|---|---|---|
| Passwords not plaintext | Good | `users.password_hash` only; BCrypt in services |
| Money precision | Good | `NUMERIC(19,2)` everywhere money is stored |
| Referential integrity | Good | FK RESTRICT on user/customer/account/transaction links |
| Transaction immutability | Good | DB trigger blocks update/delete; verified by `TransactionIntegrityIntegrationTest` |
| Balance non-negative | Partial | Enforced in service code and row locks; concurrency/integrity tests pass; **no DB CHECK `balance >= 0`** |
| Audit trail for admin actions | Missing | No audit table |
| KYC data model | Missing | No table/fields. Didit provider confirmed 2026-12-15; planned tables are in §8 and are **not applied** |

## 4. Candidate Incremental Changes (Not Applied)
> Apply only as new Flyway migrations after current V5. Never modify applied migrations. **No V6+ migration has been applied in this project.**

### V6 (recommended hardening): balance and audit constraints
- Add `CHECK (balance >= 0)` on `accounts` (after verifying no negative rows).
- Consider `CHECK (char_length(account_number) >= 4)` and/or format check if desired.
- Add `audit_events` table:
  - `id` BIGINT identity PK
  - `actor_user_id` BIGINT NULL FK users(id)
  - `action` VARCHAR(100) NOT NULL
  - `entity_type` VARCHAR(50) NOT NULL
  - `entity_id` BIGINT NULL
  - `details_json` JSONB NULL (no secrets/PII beyond necessity)
  - `created_at` TIMESTAMPTZ NOT NULL default now
  - indexes on `(created_at)`, `(actor_user_id)`, `(entity_type, entity_id)`

### V7 (REQ-005, historical candidate; superseded by §8): KYC schema (candidate — not applied)
Minimum candidate, adjust to instructor scope:
- `kyc_profiles` or `kyc_submissions`
  - `id` BIGINT identity PK
  - `customer_id` BIGINT NOT NULL FK customers(id) RESTRICT
  - `status` VARCHAR(20) NOT NULL CHECK (`PENDING`,`APPROVED`,`REJECTED`,`RESUBMIT_REQUIRED` as confirmed)
  - `id_type` VARCHAR(50) NULL/TBD
  - `id_number` VARCHAR(100) NULL/TBD
  - `document_reference` VARCHAR(255) NULL/TBD (no raw secrets)
  - `submitted_at` TIMESTAMPTZ NULL
  - `reviewed_at` TIMESTAMPTZ NULL
  - `reviewed_by_user_id` BIGINT NULL FK users(id)
  - `review_notes` TEXT NULL
  - `created_at/updated_at` TIMESTAMPTZ NOT NULL
- Constraints/indexes: unique active submission rule TBD; index by `customer_id`, `status`.

### V8 (optional, if token revocation approved)
- `revoked_tokens`/`auth_token_blacklist` with jti/hash, expires_at, revoked_at. Only if server-side logout/revocation is required.

## 5. Data Handling Rules
- Store only BCrypt password hashes; never plaintext passwords/PINs.
- Store no full card numbers/CVV (none exist). Avoid storing sensitive KYC document contents unless scope explicitly requires and secure storage is defined.
- Use least data: KYC fields must be limited to instructor-confirmed scope.
- PII (name/email/phone/address/KYC IDs) requires access control and no log leakage.
- Soft-delete generally avoided for financial records; use status fields.

## 6. Migration & Rollback Strategy
- Forward-only migrations in dev/course workflow; backup DB before applying in demo/prod-like env.
- For risky constraints (`balance >= 0`), pre-check data and deploy in maintenance window.
- Rollback strategy: restore PostgreSQL backup/snapshot; do not hand-edit applied Flyway history.
- Keep migration names descriptive and sequential.

## 7. REQ-003 Clarification Note
The project uses SQL/PostgreSQL and SQL migration scripts (V1-V5) executed by Flyway, and JDBC SQL repositories. The exact instructor handwritten note is unclear (OQ-001); acceptable deliverables may include ERD, SQL script pack, normalization notes, or proof of JDBC/SQL usage. The implementation is technically SQL-based, but the formal deliverable is not yet confirmed.

## 8. Dated Didit KYC Database Plan (2026-12-15) — NOT APPLIED

- Didit is the confirmed KYC provider. Integration is **planned only**. No new table, column, constraint, index, migration, row or database object was created.
- Authoritative plan: `docs/DIDIT_KYC_INTEGRATION_PLAN.md` §§5–7 and §9.
- Existing V1–V5 remain authoritative: `users.status` (`ACTIVE/INACTIVE/LOCKED`) means login eligibility, **not** KYC verification; `accounts.status` (`ACTIVE/FROZEN/CLOSED`) controls money state. Do not overload either for KYC without explicit approval.
- New forward-only migration after V5 (exact version chosen at implementation time):
  - `kyc_verifications`: internal owner (`user_id`/`customer_id` FK), `session_id` UNIQUE, stable `vendor_data`, `workflow_id`, local status, last Didit status, safe decision summary, expiry, timestamps, `last_event_id` and version/concurrency column.
  - `kyc_webhook_events`: `event_id` UNIQUE for dedupe, `session_id`, status, webhook type, received timestamp; no raw body.
  - Indexes on owner ID, `session_id`, and webhook `event_id`; FKs use the existing restrictive-delete policy.
- No document images, MRZ data, raw identity documents, full Didit decision blobs or signed media URLs are stored.
- Optional admin KYC view/read endpoints use these tables only; no manual approve/reject table is proposed unless explicitly required.
- Any KYC gate on account creation, deposit/withdraw or transfer is a separate backend policy change, not a schema shortcut.
- Migration prerequisites: fresh timestamped backup, explicit approval, disposable-DB migration test, and a dialect decision. Current deployed DB is PostgreSQL; the separate SQL Server/T-SQL clarification is a blocker for migration SQL syntax but does not authorize any database change in this task.
