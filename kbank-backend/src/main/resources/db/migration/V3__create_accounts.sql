-- ============================================================
-- K BANK - Flyway migration V3: accounts table
-- ============================================================
-- account_number is the PUBLIC account number assigned by
-- application logic, NOT the database id.
-- Account types: SAVINGS, CHECKING
-- Account status: ACTIVE, FROZEN, CLOSED
-- Money uses NUMERIC(19,2) - NEVER FLOAT / DOUBLE PRECISION.
-- ON DELETE RESTRICT protects account and transaction history.
-- ============================================================

CREATE TABLE accounts (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    customer_id    BIGINT        NOT NULL,
    account_number VARCHAR(20)   NOT NULL,
    account_type   VARCHAR(20)   NOT NULL,
    balance        NUMERIC(19,2) NOT NULL DEFAULT 0.00,
    status         VARCHAR(20)   NOT NULL,
    created_at     TIMESTAMPTZ   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     TIMESTAMPTZ   NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_accounts_account_number UNIQUE (account_number),
    CONSTRAINT fk_accounts_customer
        FOREIGN KEY (customer_id) REFERENCES customers (id) ON DELETE RESTRICT,
    CONSTRAINT ck_accounts_type   CHECK (account_type IN ('SAVINGS', 'CHECKING')),
    CONSTRAINT ck_accounts_status CHECK (status IN ('ACTIVE', 'FROZEN', 'CLOSED'))
);