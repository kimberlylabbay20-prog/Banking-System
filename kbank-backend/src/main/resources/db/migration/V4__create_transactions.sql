-- ============================================================
-- K BANK - Flyway migration V4: transactions table
-- ============================================================
-- Transaction history is IMMUTABLE. A BEFORE UPDATE OR DELETE
-- trigger rejects any attempt to change or remove history.
-- related_account_id references the counterpart account for
-- transfers (nullable for DEPOSIT / WITHDRAWAL).
-- Money uses NUMERIC(19,2) - NEVER FLOAT / DOUBLE PRECISION.
-- ON DELETE RESTRICT preserves every money movement.
-- ============================================================

CREATE TABLE transactions (
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    reference_number   VARCHAR(64)   NOT NULL,
    account_id         BIGINT        NOT NULL,
    related_account_id BIGINT,
    transaction_type   VARCHAR(20)   NOT NULL,
    amount             NUMERIC(19,2) NOT NULL,
    balance_before     NUMERIC(19,2) NOT NULL,
    balance_after      NUMERIC(19,2) NOT NULL,
    description        TEXT,
    created_at         TIMESTAMPTZ   NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_transactions_reference UNIQUE (reference_number),
    CONSTRAINT fk_transactions_account
        FOREIGN KEY (account_id) REFERENCES accounts (id) ON DELETE RESTRICT,
    CONSTRAINT fk_transactions_related_account
        FOREIGN KEY (related_account_id) REFERENCES accounts (id) ON DELETE RESTRICT,
    CONSTRAINT ck_transactions_type          CHECK (transaction_type IN ('DEPOSIT', 'WITHDRAWAL', 'TRANSFER_IN', 'TRANSFER_OUT')),
    CONSTRAINT ck_transactions_amount_positive CHECK (amount > 0)
);

-- Enforce immutability of transaction history at the database level.
CREATE OR REPLACE FUNCTION prevent_transaction_mutation()
    RETURNS trigger
    LANGUAGE plpgsql
AS $$
BEGIN
    RAISE EXCEPTION 'transaction history is immutable; updates and deletes are not allowed';
END;
$$;

CREATE TRIGGER trg_transactions_immutable
    BEFORE UPDATE OR DELETE ON transactions
    FOR EACH ROW
    EXECUTE FUNCTION prevent_transaction_mutation();