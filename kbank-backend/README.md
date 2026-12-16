# K BANK Backend

REST API for a learning banking system built with Spring Boot, Spring JDBC, Spring Security, Flyway and PostgreSQL.

> **Educational disclaimer:** This project is a learning exercise. It demonstrates secure-by-design REST API development, database integrity, and concurrency control. It is **not** production banking software and must not be used with real money or real customer data.

---

## Table of Contents

- [A. Project Overview](#a-project-overview)
- [B. Learning Goals](#b-learning-goals)
- [C. Technology Stack](#c-technology-stack)
- [D. Architecture](#d-architecture)
- [E. Folder Structure](#e-folder-structure)
- [F. Prerequisites](#f-prerequisites)
- [G. Environment Variables](#g-environment-variables)
- [H. PostgreSQL Setup (native)](#h-postgresql-setup-native)
- [I. PostgreSQL Setup (Docker Compose)](#i-postgresql-setup-docker-compose)
- [J. Database Migrations (Flyway)](#j-database-migrations-flyway)
- [K. Entity-Relationship Model](#k-entity-relationship-model)
- [L. Build and Run](#l-build-and-run)
- [M. Running Tests](#m-running-tests)
- [N. Authentication Flow (JWT)](#n-authentication-flow-jwt)
- [O. Customer API Flow](#o-customer-api-flow)
- [P. Admin API Flow](#p-admin-api-flow)
- [Q. Deposit / Withdrawal Flow](#q-deposit--withdrawal-flow)
- [R. Transfer Flow](#r-transfer-flow)
- [S. Transaction History](#s-transaction-history)
- [T. API Endpoint Reference](#t-api-endpoint-reference)
- [U. Testing the API with Postman](#u-testing-the-api-with-postman)
- [Security Notes](#security-notes)

---

## A. Project Overview

K BANK is a two-role banking REST API:

- **CUSTOMER** — register/login, manage profile, open accounts, deposit, withdraw, transfer money, view transaction history.
- **ADMIN** — list all customers/accounts/transactions, and freeze/unfreeze/close accounts.

All money movements are recorded in an **immutable** transaction ledger enforced both by the application and by database triggers. Account balances are locked with row-level `SELECT ... FOR UPDATE` during money movements to guarantee accurate results under concurrency.

## B. Learning Goals

- Building a layered Spring Boot REST application without JPA/Hibernate (plain `JdbcTemplate`/`NamedParameterJdbcTemplate`).
- Secure authentication and authorization with JWT (HS256) and Spring Security.
- Flyway-managed SQL schema with constraints, foreign keys, and database-level integrity.
- Correct money handling (`BigDecimal`, `NUMERIC(19,2)`, never floating point).
- Concurrency control and deadlock avoidance (ordered row locks) for financial operations.
- Comprehensive integration testing with Testcontainers and Spring Security test utilities.

## C. Technology Stack

| Concern | Technology |
| --- | --- |
| Language | Java 21 |
| Framework | Spring Boot 4.1.1 |
| Web | Spring Web (`spring-boot-starter-web`) |
| Data access | Spring JDBC (`NamedParameterJdbcTemplate`) |
| Security | Spring Security + JWT (jjwt 0.13.0, HS256) |
| Validation | Jakarta Bean Validation (`spring-boot-starter-validation`) |
| Migration | Flyway |
| Database | PostgreSQL 17 |
| Build | Maven |
| Tests | JUnit 5, Spring Boot Test, Testcontainers (`postgres:17-alpine`) |

Artifact: `com.kbank:k-bank:0.1.0-SNAPSHOT`, packaging `jar`.

## D. Architecture

```
HTTP Client
    │  JSON
    ▼
Controller layer (com.kbank.controller)
    │  (thin: mapping + validation, delegates to services)
    ▼
Service layer (com.kbank.service)
    │  (business rules, ownership checks, money math, transactions)
    ▼
Repository layer (com.kbank.repository)  ── uses ──► NamedParameterJdbcTemplate
    │  (SQL lives here, JDBC row mapping)
    ▼
PostgreSQL  (Flyway-managed schema, triggers, constraints)
```

```mermaid
flowchart LR
    Client[HTTP Client / Postman] -->|POST /api/auth/login| Auth[AuthController]
    Client -->|Bearer JWT| C[Controllers]

    subgraph Spring Security
        F[JwtAuthenticationFilter]
        S[SecurityConfig]
    end

    Client --> F --> C
    C -->|delegate| Svc[Service layer]
    Svc -->|delegate| Repo[Repository layer]
    Repo -->|SQL| DB[(PostgreSQL)]
```

## E. Folder Structure

```
kbank-backend/
├── pom.xml
├── Dockerfile
├── docker-compose.yml
├── .env.example
├── .gitignore
├── .dockerignore
└── src
    ├── main
    │   ├── java/com/kbank
    │   │   ├── KBankApplication.java
    │   │   ├── config/AdminBootstrap.java
    │   │   ├── controller/     (Auth, Customer, Account, Transaction, Transfer, Admin, Me)
    │   │   ├── dto/            (request/response records + validation)
    │   │   ├── exception/      (domain exceptions + GlobalExceptionHandler)
    │   │   ├── model/          (User, Customer, Account, Transaction, enums)
    │   │   ├── repository/     (UserRepository, CustomerRepository, AccountRepository,
    │   │   │                    TransactionRepository + Jdbc* implementations)
    │   │   ├── security/       (SecurityConfig, JwtService, JwtAuthenticationFilter,
    │   │   │                    SecurityUserDetails)
    │   │   └── service/        (Auth, Customer, Account, Transaction, Transfer,
    │   │                        TransactionQuery, Admin services)
    │   └── resources
    │       ├── application.properties
    │       └── db/migration/   (V1..V5)
    └── test/java/com/kbank    (integration tests, Testcontainers)
```

## F. Prerequisites

- Java 21 (JDK 21+ can build with `--release 21`).
- Maven 3.9+ (no Maven wrapper is bundled).
- PostgreSQL 17 — either a native server **or** Docker Desktop for the Compose path.
- Postman or another REST client (optional, for manual testing).

## G. Environment Variables

Copy `.env.example` to `.env` (never commit `.env`):

```
DB_URL=jdbc:postgresql://localhost:5433/banking_system_db
DB_USERNAME=bank_user
DB_PASSWORD=change_me
JWT_SECRET=change_me_to_a_long_random_secret
JWT_EXPIRATION=86400000
SERVER_PORT=8080

# Optional: create one ADMIN account at startup (BCrypt-hashed, never stored in plaintext).
ADMIN_BOOTSTRAP_USERNAME=
ADMIN_BOOTSTRAP_PASSWORD=
ADMIN_BOOTSTRAP_EMAIL=admin@localhost
```

| Variable | Default | Description |
| --- | --- | --- |
| `DB_URL` | `jdbc:postgresql://localhost:5432/banking_system_db` | JDBC URL. The `.env.example` default uses host port **5433** to match the Docker Compose mapping; use **5432** for a native PostgreSQL. |
| `DB_USERNAME` | `bank_user` | Database user. |
| `DB_PASSWORD` | `change_me` | Database password (change in production!). |
| `JWT_SECRET` | `change_me_to_a_long_random_secret` | HS256 signing secret. Use a long random value in any real deployment. |
| `JWT_EXPIRATION` | `86400000` | Token lifetime in milliseconds (default 24 hours). |
| `SERVER_PORT` | `8080` | HTTP port for the application. |
| `ADMIN_BOOTSTRAP_*` | blank | If username and password are set, one ADMIN account is created at startup; existing accounts are never modified. |

## H. PostgreSQL Setup (native)

1. Start your local PostgreSQL server.
2. Create the database and user:

```sql
CREATE USER bank_user WITH PASSWORD 'change_me';
CREATE DATABASE banking_system_db OWNER bank_user;
```

3. Point the app at it:

```properties
DB_URL=jdbc:postgresql://localhost:5432/banking_system_db
DB_USERNAME=bank_user
DB_PASSWORD=change_me
```

4. Flyway runs the migrations automatically on startup.

> On this machine a native PostgreSQL 18 service already listens on host port 5432, so the Docker Compose setup uses host port **5433** instead. Do not try to run two PostgreSQL instances on the same host port.

## I. PostgreSQL Setup (Docker Compose)

`docker-compose.yml` starts a `postgres:17-alpine` container:

```bash
docker compose up -d
docker compose ps          # wait for healthy
```

Notes:

- The container Postgres listens on **5432** internally but is published on host port **5433** (`"5433:5432"`). This is deliberate: a locally installed PostgreSQL may already occupy host port 5432.
- Set `DB_URL=jdbc:postgresql://localhost:5433/banking_system_db` in `.env` to connect the Spring Boot app to this container.
- Data persists in the `postgres_data` volume.
- To stop and reset:

```bash
docker compose down
docker compose down -v    # also delete the data volume
```

## J. Database Migrations (Flyway)

Flyway applies versioned SQL scripts in order at startup (`classpath:db/migration`).

| Migration | Contents |
| --- | --- |
| `V1__create_users.sql` | `users`: PK, UNIQUE `username`/`email`, CHECK on `role` (CUSTOMER/ADMIN) and `status` (ACTIVE/INACTIVE/LOCKED), `password_hash VARCHAR(255)`. |
| `V2__create_customers.sql` | `customers`: UNIQUE `user_id` FK → `users(id)` ON DELETE RESTRICT. |
| `V3__create_accounts.sql` | `accounts`: UNIQUE `account_number`, `balance NUMERIC(19,2)` (never float), CHECK `account_type` (SAVINGS/CHECKING), CHECK `status` (ACTIVE/FROZEN/CLOSED), FK → `customers(id)` RESTRICT. |
| `V4__create_transactions.sql` | `transactions`: UNIQUE `reference_number`, FKs → `accounts(id)` RESTRICT, CHECK `transaction_type` (DEPOSIT/WITHDRAWAL/TRANSFER_IN/TRANSFER_OUT), CHECK `amount > 0`, plus the `prevent_transaction_mutation()` trigger that rejects UPDATE/DELETE on any transaction row. |
| `V5__create_indexes.sql` | Indexes for account lookups by customer, transactions by account and related account, and transactions by `created_at`. |

The transaction-history trigger makes the ledger **immutable at the database level**, independent of application code.

## K. Entity-Relationship Model

```mermaid
erDiagram
    USERS ||--o| CUSTOMERS : "has (1:1)"
    CUSTOMERS ||--o{ ACCOUNTS : "owns"
    ACCOUNTS ||--o{ TRANSACTIONS : "ledger"
    ACCOUNTS ||--o{ TRANSACTIONS : "related"

    USERS {
        bigint id PK
        varchar username UK
        varchar email UK
        varchar password_hash
        varchar role "CUSTOMER|ADMIN"
        varchar status "ACTIVE|INACTIVE|LOCKED"
        timestamptz created_at
        timestamptz updated_at
    }
    CUSTOMERS {
        bigint id PK
        bigint user_id UK, FK
        varchar first_name
        varchar middle_name
        varchar last_name
        varchar phone
        varchar address
        timestamptz created_at
        timestamptz updated_at
    }
    ACCOUNTS {
        bigint id PK
        bigint customer_id FK
        varchar account_number UK
        varchar account_type "SAVINGS|CHECKING"
        numeric balance "NUMERIC(19,2)"
        varchar status "ACTIVE|FROZEN|CLOSED"
        timestamptz created_at
        timestamptz updated_at
    }
    TRANSACTIONS {
        bigint id PK
        varchar reference_number UK
        bigint account_id FK
        bigint related_account_id FK "nullable"
        varchar transaction_type "DEPOSIT|WITHDRAWAL|TRANSFER_IN|TRANSFER_OUT"
        numeric amount "NUMERIC(19,2), > 0"
        numeric balance_before
        numeric balance_after
        text description
        timestamptz created_at
    }
```

## L. Build and Run

Build (skips tests for speed):

```bash
mvn clean package -DskipTests
```

Run from `.env` or with explicit env vars:

```bash
mvn spring-boot:run
# or
java -jar target/k-bank-0.1.0-SNAPSHOT.jar
```

The API is served at `http://localhost:8080`.

> If Maven is not on `PATH`, use a Maven distribution directly, e.g. the Maven bundled with IntelliJ IDEA: `& "<idea-path>\plugins\maven\lib\maven3\bin\mvn.cmd"`.

### Docker image

```bash
docker build -t k-bank:0.1.0 .
docker run --rm -p 8080:8080 --env-file .env k-bank:0.1.0
```

The `Dockerfile` uses a multi-stage build on `maven:3.9-eclipse-temurin-21` and runs the packaged jar on `eclipse-temurin:21-jre`.

## M. Running Tests

Full verification (integration tests spin up a real PostgreSQL via Testcontainers):

```bash
mvn clean test
```

The suite covers:

- Registration, login, JWT issuance, expired-token rejection.
- Customer profile get/update.
- Account creation, listing, ownership isolation, balance queries.
- Deposit/withdrawal including insufficient-balance and not-active rejection.
- Transfers including same-account rejection, cross-account direction, frozen/closed accounts.
- Transaction history pagination and ownership checks.
- Admin customer/account/transaction listing and freeze/unfreeze/close.
- Error handling: malformed JSON, invalid parameters, unknown routes, safe 500 bodies, no credential leakage.
- Transaction integrity: rollback when a transfer is not fully applied; DB-level immutability of history.
- Concurrency: overlapping cross-transfers do not deadlock and always converge; concurrent withdrawals allow at most one success with no negative balance.

## N. Authentication Flow (JWT)

```mermaid
sequenceDiagram
    participant C as Client
    participant A as AuthController
    participant S as AuthService
    participant DB as PostgreSQL

    C->>A: POST /api/auth/register (username, email, password, ...)
    A->>S: register(request)
    S->>DB: INSERT users (BCrypt-hashed password) + INSERT customers
    S-->>A: AuthResponse (JWT, "Bearer", expiresInMs)
    A-->>C: 201 Created

    C->>A: POST /api/auth/login (username, password)
    A->>S: login(request)
    S->>S: AuthenticationManager.authenticate (UserDetailsService + BCrypt)
    S->>S: jwtService.generateToken(user)
    S-->>A: AuthResponse (JWT, expiresInMs)
    A-->>C: 200 OK with token

    C->>C: Store token; send as "Authorization: Bearer <token>"
```

- Passwords are stored BCrypt-hashed (`BCryptPasswordEncoder`).
- Every non-auth route requires `Authorization: Bearer <token>`.
- `JwtAuthenticationFilter` validates the token (signature + expiry), loads the user, and refuses to authenticate inactive users.
- No server-side sessions: Spring Security is configured stateless.

## O. Customer API Flow

```text
POST /api/auth/register                 -> obtain JWT
GET  /api/me                            -> current user (id, username, email, role, status)
GET  /api/customers/me                  -> own profile
PUT  /api/customers/me                  -> update own profile
POST /api/accounts                      -> open an account (SAVINGS | CHECKING)
GET  /api/accounts                      -> list own accounts
GET  /api/accounts/{accountId}          -> own account detail
GET  /api/accounts/{accountId}/balance  -> own account balance
GET  /api/accounts/{accountId}/transactions?page=0&size=20
GET  /api/transactions/{transactionId}  -> own transaction detail
```

Ownership is enforced in the service layer: any path variable referencing another customer's account behaves exactly like "not found" (no existence leakage).

## P. Admin API Flow

ADMIN calls can be interactive via `PUT`. Flow for account lifecycle:

```text
GET  /api/admin/customers
GET  /api/admin/accounts
GET  /api/admin/accounts/{accountId}
GET  /api/admin/transactions?page=0&size=20
PUT  /api/admin/accounts/{accountId}/freeze
PUT  /api/admin/accounts/{accountId}/unfreeze
PUT  /api/admin/accounts/{accountId}/close
```

State rules: only ACTIVE accounts can be frozen; only FROZEN accounts can be unfrozen; a CLOSED account is terminal. Invalid transitions return 409.

## Q. Deposit / Withdrawal Flow

```mermaid
flowchart LR
    C[Client] -->|POST deposit/withdraw| TC[TransactionService]
    TC --> O{owns & active?}
    O -- no --> E1[404 or 409]
    O -- yes --> A[SELECT account FOR UPDATE]
    A --> M{balance check for withdrawal?}
    M -- insufficient --> E2[409 Insufficient balance]
    M -- ok --> U[UPDATE accounts SET balance = balance +/- amount]
    U --> I[INSERT transactions row: balance_before / balance_after]
    I --> R[TransactionResponse]
    R --> C
```

- Amounts are validated `> 0` and rounded to 2 decimals (`RoundingMode.HALF_UP`).
- Balance arithmetic uses `BigDecimal`.
- Updates are conditional SQL (`WHERE status = 'ACTIVE'`), giving a second guard against applying money to a frozen/closed account.

## R. Transfer Flow

```mermaid
sequenceDiagram
    participant C as Client
    participant T as TransferService
    participant DB as PostgreSQL

    C->>T: POST /api/transfers (source, destination, amount, description)
    T->>DB: Check source belongs to caller (else 404)
    T->>DB: SELECT source/destination FOR UPDATE (ordered by account id to avoid deadlock)
    T->>T: Validate both ACTIVE, source.balance >= amount
    T->>DB: UPDATE source balance -= amount (conditional on ACTIVE)
    T->>DB: UPDATE destination balance += amount (conditional on ACTIVE)
    T->>DB: INSERT TRANSFER_OUT + TRANSFER_IN transactions
    T-->>C: TransferResponse (both reference numbers, balances before/after)

    Note over T,DB: Any failure rolls back the whole transfer.
    Note over DB: Related account ids recorded on each transaction.
```

- If either the credit or the debit fails, the whole operation rolls back (no partial transfers).
- Ordered locking (lower id first) prevents deadlocks between overlapping cross-transfers.
- The source must belong to the calling customer; the destination may be any account.
- Cannot transfer to the same account (409).

## S. Transaction History

- Depsits and withdrawals record `account_id` with empty `related_account_id`.
- Transfers record **two** rows: `TRANSFER_OUT` (on the source, `related_account_id` = destination) and `TRANSFER_IN` (on the destination, `related_account_id` = source). Reference numbers use `TRANSFER_OUT-<UUID>` and `TRANSFER_IN-<UUID>`.
- The `transaction` ledger is **immutable**: the `prevent_transaction_mutation()` trigger rejects any UPDATE or DELETE.
- Customer history is filtered by ownership; ADMIN can page through all transactions.

## T. API Endpoint Reference

### Public

| Method | Path | Body | Success | Description |
| --- | --- | --- | --- | --- |
| POST | `/api/auth/register` | `RegisterRequest` | 201 `AuthResponse` | Create a CUSTOMER account + login token |
| POST | `/api/auth/login` | `LoginRequest` | 200 `AuthResponse` | Login, return JWT |

`RegisterRequest`: `username` (3-50), `email` (valid), `password` (8-72), `firstName`, `lastName` (required); `middleName`, `phone`, `address` (optional).
`AuthResponse`: `{ "token", "tokenType": "Bearer", "expiresInMs" }`.

### Authenticated (CUSTOMER)

| Method | Path | Body/Params | Success | Description |
| --- | --- | --- | --- | --- |
| GET | `/api/me` | — | 200 `UserResponse` | Current user identity |
| GET | `/api/customers/me` | — | 200 `CustomerResponse` | Own profile |
| PUT | `/api/customers/me` | `UpdateCustomerRequest` | 200 `CustomerResponse` | Update own profile |
| POST | `/api/accounts` | `{ "accountType": "SAVINGS" }` | 201 `AccountResponse` | Open an account |
| GET | `/api/accounts` | — | 200 `[AccountResponse]` | List own accounts |
| GET | `/api/accounts/{accountId}` | — | 200 `AccountResponse` | Own account detail |
| GET | `/api/accounts/{accountId}/balance` | — | 200 `AccountBalanceResponse` | Own balance |
| POST | `/api/accounts/{accountId}/deposit` | `DepositRequest` | 200 `TransactionResponse` | Deposit |
| POST | `/api/accounts/{accountId}/withdraw` | `WithdrawRequest` | 200 `TransactionResponse` | Withdraw |
| GET | `/api/accounts/{accountId}/transactions` | `page` (0), `size` (20) | 200 `TransactionPageResponse` | Own history |
| GET | `/api/transactions/{transactionId}` | — | 200 `TransactionResponse` | Own transaction |
| POST | `/api/transfers` | `TransferRequest` | 200 `TransferResponse` | Transfer money |

`DepositRequest` / `WithdrawRequest`: `{ "amount": 100.00, "description": "..." }` (`amount` > 0).
`TransferRequest`: `{ "sourceAccountNumber", "destinationAccountNumber", "amount", "description" }`.

`AccountResponse`: `{ "id", "accountNumber", "accountType", "balance", "status", "createdAt", "updatedAt" }`.
`TransactionResponse`: `{ "id", "referenceNumber", "accountId", "relatedAccountId", "transactionType", "amount", "balanceBefore", "balanceAfter", "description", "createdAt" }`.

### Admin (ADMIN role)

| Method | Path | Success | Description |
| --- | --- | --- | --- |
| GET | `/api/admin/customers` | 200 `[AdminCustomerResponse]` | All customers |
| GET | `/api/admin/accounts` | 200 `[AdminAccountResponse]` | All accounts |
| GET | `/api/admin/accounts/{accountId}` | 200 `AdminAccountResponse` | One account |
| GET | `/api/admin/transactions` | 200 `TransactionPageResponse` | All transactions (paginated) |
| PUT | `/api/admin/accounts/{accountId}/freeze` | 200 `AdminAccountResponse` | Freeze account |
| PUT | `/api/admin/accounts/{accountId}/unfreeze` | 200 `AdminAccountResponse` | Unfreeze account |
| PUT | `/api/admin/accounts/{accountId}/close` | 200 `AdminAccountResponse` | Close account |

### Error responses

| Status | Meaning |
| --- | --- |
| 400 | Validation failed / malformed request body / invalid parameter |
| 401 | Missing/invalid/expired token, bad credentials |
| 403 | Access denied (role or owned-account mismatch) |
| 404 | Unknown route or not-found resource (ownership hidden) |
| 409 | Business conflict (duplicate, insufficient balance, not active, same account, bad state) |
| 500 | Unexpected error (generic safe body, details logged server-side) |

## U. Testing the API with Postman

1. **Set up an environment** — create a Postman environment with variables:
   - `baseUrl = http://localhost:8080`
   - `token` (blank; will be auto-filled below).

2. **Register a customer** — `POST {{baseUrl}}/api/auth/register`
   ```json
   {
     "username": "alice",
     "email": "alice@example.com",
     "password": "Password123!",
     "firstName": "Alice",
     "lastName": "Smith",
     "phone": "0917-123-4567",
     "address": "Manila"
   }
   ```
   Copy `token` from the response into the `token` environment variable (or use a Postman test script):
   ```js
   const json = pm.response.json();
   pm.environment.set("token", json.token);
   ```

3. **Login (optional, returns a fresh token)** — `POST {{baseUrl}}/api/auth/login` with `{ "username": "alice", "password": "Password123!" }`, same auto-set script.

4. **Use the token** — for every authenticated request add this Authorization header:
   ```
   Authorization: Bearer {{token}}
   ```

5. **Open an account** — `POST {{baseUrl}}/api/accounts` with `{ "accountType": "SAVINGS" }`. Capture `id` and `accountNumber`:
   ```js
   const json = pm.response.json();
   pm.environment.set("accountId", json.id);
   pm.environment.set("accountNumber", json.accountNumber);
   ```

6. **Deposit** — `POST {{baseUrl}}/api/accounts/{{accountId}}/deposit` with `{ "amount": 1000.00, "description": "initial" }`.

7. **Withdraw** — `POST {{baseUrl}}/api/accounts/{{accountId}}/withdraw` with `{ "amount": 250.00 }`.

8. **Balance** — `GET {{baseUrl}}/api/accounts/{{accountId}}/balance` → expect `balance: 750.00`.

9. **Register a second customer** (for `bob`) and open a second account → capture `{{accountNumber2}}`.

10. **Transfer** — `POST {{baseUrl}}/api/transfers`:
    ```json
    {
      "sourceAccountNumber": "{{accountNumber}}",
      "destinationAccountNumber": "{{accountNumber2}}",
      "amount": 100.00,
      "description": "rent share"
    }
    ```

11. **History** — `GET {{baseUrl}}/api/accounts/{{accountId}}/transactions?page=0&size=20` → verify the DEPOSIT, WITHDRAWAL and TRANSFER_OUT ledger rows with correct `balanceBefore`/`balanceAfter`.

12. **Admin** — create an ADMIN via env (see section G), log in with the admin credentials, and call `GET {{baseUrl}}/api/admin/accounts` and `PUT {{baseUrl}}/api/admin/accounts/{{accountId}}/freeze`.

13. **Negative checks** — try with a wrong password (401), no token (401), a frozen account deposit (409), and withdrawing more than balance (409).

## Security Notes

- Passwords are hashed with BCrypt; never stored or returned in plaintext.
- JWT HS256 secret comes from configuration (`JWT_SECRET`) — use a long random value outside development.
- The app runs stateless (no sessions), CSRF disabled for a bearer-token API.
- Authorization: ADMIN paths require the `ADMIN` role; customer data is always filtered by the authenticated principal.
- Generic 500 responses never leak internals; detailed errors go to server logs only.
- Transaction history is database-immutable (trigger) and protected by `ON DELETE RESTRICT` foreign keys from the ledger to accounts.
- Register with an admin-only bootstrap: if `ADMIN_BOOTSTRAP_USERNAME`/`ADMIN_BOOTSTRAP_PASSWORD` are set, an ADMIN account is created once at startup.