-- ============================================================
-- K BANK - Flyway migration V2: customers table
-- ============================================================
-- A user has exactly ONE customer profile (user_id UNIQUE).
-- ON DELETE RESTRICT prevents deleting a user that still has a
-- customer profile, protecting account/transaction history.
-- ============================================================

CREATE TABLE customers (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id     BIGINT       NOT NULL,
    first_name  VARCHAR(100) NOT NULL,
    middle_name VARCHAR(100),
    last_name   VARCHAR(100) NOT NULL,
    phone       VARCHAR(30),
    address     VARCHAR(255),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_customers_user_id UNIQUE (user_id),
    CONSTRAINT fk_customers_user
        FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT
);