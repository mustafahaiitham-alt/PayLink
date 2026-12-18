CREATE TABLE fee_configurations (
    biller_code VARCHAR(50) PRIMARY KEY,
    fee_type VARCHAR(20) NOT NULL,
    fixed_amount NUMERIC(19, 2),
    percentage NUMERIC(9, 5),
    minimum_amount NUMERIC(19, 2),
    threshold_amount NUMERIC(19, 2),
    below_threshold_fee NUMERIC(19, 2),
    above_threshold_fee NUMERIC(19, 2),
    promotion_start TIMESTAMP,
    promotion_end TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO fee_configurations
(biller_code, fee_type, fixed_amount)
VALUES
('ELECTROCO', 'FIXED', 2.50),
('AQUACO', 'FIXED', 2.50),
('TOPUPNET', 'PERCENTAGE', NULL),
('INTERNET', 'TIERED', NULL);

UPDATE fee_configurations
SET percentage = 0.015, minimum_amount = 1.00
WHERE biller_code = 'TOPUPNET';

UPDATE fee_configurations
SET threshold_amount = 200.00,
    below_threshold_fee = 2.00,
    above_threshold_fee = 4.00
WHERE biller_code = 'INTERNET';

CREATE TABLE wallet_limits (
    account_type VARCHAR(20) PRIMARY KEY,
    daily_payment_limit NUMERIC(19, 2) NOT NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO wallet_limits (account_type, daily_payment_limit)
VALUES ('BASIC', 5000.00), ('VERIFIED', 30000.00);

CREATE TABLE fraud_payment_activity (
    id BIGSERIAL PRIMARY KEY,
    wallet_id BIGINT NOT NULL REFERENCES wallets(id),
    payment_reference VARCHAR(80),
    attempted_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_fraud_activity_wallet_time
    ON fraud_payment_activity(wallet_id, attempted_at DESC);

CREATE TABLE blocked_accounts (
    wallet_id BIGINT PRIMARY KEY REFERENCES wallets(id),
    blocked_until TIMESTAMP NOT NULL,
    reason VARCHAR(500) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE agent_commissions (
    id BIGSERIAL PRIMARY KEY,
    payment_reference VARCHAR(80) NOT NULL REFERENCES payments(reference),
    agent_wallet_id BIGINT NOT NULL REFERENCES wallets(id),
    customer_wallet_id BIGINT NOT NULL REFERENCES wallets(id),
    service_fee NUMERIC(19, 2) NOT NULL,
    commission_amount NUMERIC(19, 2) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE agent_payment_links (
    payment_reference VARCHAR(80) PRIMARY KEY
        REFERENCES payments(reference),
    agent_wallet_id BIGINT NOT NULL REFERENCES wallets(id),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE reconciliation_records (
    id BIGSERIAL PRIMARY KEY,
    payment_reference VARCHAR(80) NOT NULL REFERENCES payments(reference),
    biller_status VARCHAR(30) NOT NULL,
    paylink_status VARCHAR(30) NOT NULL,
    matched BOOLEAN NOT NULL,
    details VARCHAR(1000),
    reconciled_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE reconciliation_messages (
    id BIGSERIAL PRIMARY KEY,
    payment_reference VARCHAR(80) NOT NULL,
    payload VARCHAR(2000) NOT NULL,
    broker_status VARCHAR(20) NOT NULL DEFAULT 'PUBLISHED',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE administrative_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    action VARCHAR(100) NOT NULL,
    entity_type VARCHAR(100),
    entity_id VARCHAR(100),
    details VARCHAR(1000),
    performed_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
