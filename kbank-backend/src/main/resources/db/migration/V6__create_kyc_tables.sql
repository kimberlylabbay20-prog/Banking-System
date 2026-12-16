CREATE TABLE kyc_sessions (
    id BIGSERIAL PRIMARY KEY,
    customer_id BIGINT NOT NULL REFERENCES customers(id),
    user_id BIGINT NOT NULL REFERENCES users(id),
    workflow_id VARCHAR(64) NOT NULL,
    vendor_data VARCHAR(255) NOT NULL,
    didit_session_id VARCHAR(128),
    didit_session_token VARCHAR(128),
    session_number BIGINT,
    verification_url TEXT,
    status VARCHAR(32) NOT NULL,
    decision VARCHAR(32),
    decision_reason VARCHAR(255),
    didit_created_at TIMESTAMPTZ,
    didit_expires_at TIMESTAMPTZ,
    last_event_id VARCHAR(128),
    last_event_type VARCHAR(64),
    last_event_at TIMESTAMPTZ,
    last_webhook_received_at TIMESTAMPTZ,
    decision_payload JSONB,
    metadata JSONB,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_kyc_sessions_customer_id UNIQUE (customer_id),
    CONSTRAINT uk_kyc_sessions_didit_session_id UNIQUE (didit_session_id),
    CONSTRAINT uk_kyc_sessions_vendor_data UNIQUE (vendor_data),
    CONSTRAINT ck_kyc_sessions_status CHECK (status IN (
        'NOT_STARTED', 'IN_PROGRESS', 'IN_REVIEW', 'APPROVED', 'DECLINED',
        'ABANDONED', 'EXPIRED', 'KYC_EXPIRED'
    ))
);

CREATE INDEX idx_kyc_sessions_user_id ON kyc_sessions(user_id);
CREATE INDEX idx_kyc_sessions_status ON kyc_sessions(status);
CREATE INDEX idx_kyc_sessions_vendor_data ON kyc_sessions(vendor_data);
CREATE INDEX idx_kyc_sessions_updated_at ON kyc_sessions(updated_at DESC);

CREATE TABLE kyc_webhook_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(128) NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    didit_session_id VARCHAR(128),
    signature_valid BOOLEAN NOT NULL DEFAULT FALSE,
    payload_hash VARCHAR(128) NOT NULL,
    processing_result VARCHAR(32) NOT NULL,
    received_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at TIMESTAMPTZ,
    error_message VARCHAR(500),
    CONSTRAINT uk_kyc_webhook_events_event_id UNIQUE (event_id)
);

CREATE INDEX idx_kyc_webhook_events_session_id ON kyc_webhook_events(didit_session_id);
CREATE INDEX idx_kyc_webhook_events_received_at ON kyc_webhook_events(received_at DESC);

CREATE TABLE kyc_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    customer_id BIGINT REFERENCES customers(id),
    user_id BIGINT REFERENCES users(id),
    kyc_session_id BIGINT REFERENCES kyc_sessions(id),
    action VARCHAR(64) NOT NULL,
    actor_type VARCHAR(32) NOT NULL,
    actor_id VARCHAR(128),
    outcome VARCHAR(32) NOT NULL,
    message VARCHAR(500),
    details JSONB,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_kyc_audit_logs_customer_id ON kyc_audit_logs(customer_id);
CREATE INDEX idx_kyc_audit_logs_session_id ON kyc_audit_logs(kyc_session_id);
CREATE INDEX idx_kyc_audit_logs_created_at ON kyc_audit_logs(created_at DESC);
