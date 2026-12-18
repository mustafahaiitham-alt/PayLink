
CREATE TABLE payments (
    id BIGSERIAL PRIMARY KEY,
    reference VARCHAR(80) NOT NULL UNIQUE,
    wallet_id BIGINT NOT NULL REFERENCES wallets(id),
    idempotency_key VARCHAR(150) NOT NULL,
    biller_code VARCHAR(50) NOT NULL,
    bill_reference VARCHAR(150) NOT NULL,
    amount NUMERIC(19, 2) NOT NULL,
    fee NUMERIC(19, 2) NOT NULL DEFAULT 0,
    total_amount NUMERIC(19, 2) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'INITIATED',
    failure_reason VARCHAR(500),
    retry_count INTEGER NOT NULL DEFAULT 0,
    next_retry_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_payment_wallet_idempotency
        UNIQUE (wallet_id, idempotency_key),

    CONSTRAINT chk_payment_amount
        CHECK (amount >= 5 AND amount <= 10000),

    CONSTRAINT chk_payment_fee
        CHECK (fee >= 0),

    CONSTRAINT chk_payment_total
        CHECK (total_amount > 0),

    CONSTRAINT chk_payment_status
        CHECK (status IN (
            'INITIATED',
            'FUNDS_HELD',
            'SENT_TO_BILLER',
            'COMPLETED',
            'FAILED',
            'UNKNOWN',
            'REFUNDED',
            'REJECTED'
        ))
);

CREATE INDEX idx_payments_wallet_created
    ON payments(wallet_id, created_at DESC);

CREATE INDEX idx_payments_unknown_retry
    ON payments(status, next_retry_at);

CREATE TABLE payment_status_history (
    id BIGSERIAL PRIMARY KEY,
    payment_reference VARCHAR(80) NOT NULL
        REFERENCES payments(reference),
    from_status VARCHAR(30),
    to_status VARCHAR(30) NOT NULL,
    note VARCHAR(500),
    performed_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE payment_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    payment_reference VARCHAR(80) NOT NULL
        REFERENCES payments(reference),
    action VARCHAR(80) NOT NULL,
    details VARCHAR(1000),
    performed_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
