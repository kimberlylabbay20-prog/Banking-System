-- ============================================================
-- K BANK - Flyway migration V5: supporting indexes
-- ============================================================
-- Lookup indexes for foreign-key and query columns.
-- The following are already covered by UNIQUE constraints and
-- therefore intentionally NOT duplicated here:
--   users.username, users.email
--   customers.user_id
--   accounts.account_number
--   transactions.reference_number
-- ============================================================

CREATE INDEX idx_accounts_customer_id
    ON accounts (customer_id);

CREATE INDEX idx_transactions_account_id
    ON transactions (account_id);

CREATE INDEX idx_transactions_related_account_id
    ON transactions (related_account_id);

CREATE INDEX idx_transactions_created_at
    ON transactions (created_at);