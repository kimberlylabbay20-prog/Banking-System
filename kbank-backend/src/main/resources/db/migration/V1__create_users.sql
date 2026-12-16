-- ============================================================
-- K BANK - Flyway migration V1: users table
-- ============================================================
-- Roles:   CUSTOMER, ADMIN
-- Status:  ACTIVE, INACTIVE, LOCKED
-- Passwords are stored ONLY as BCrypt hashes (password_hash).
-- Username and email are unique; UNIQUE constraints provide
-- the lookup indexes for both columns.
-- ============================================================

CREATE TABLE users (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    username      VARCHAR(50)  NOT NULL,
    email         VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    role          VARCHAR(20)  NOT NULL,
    status        VARCHAR(20)  NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_users_username UNIQUE (username),
    CONSTRAINT uk_users_email    UNIQUE (email),
    CONSTRAINT ck_users_role     CHECK (role IN ('CUSTOMER', 'ADMIN')),
    CONSTRAINT ck_users_status   CHECK (status IN ('ACTIVE', 'INACTIVE', 'LOCKED'))
);