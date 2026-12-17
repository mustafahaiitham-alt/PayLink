
CREATE TABLE wallet_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    wallet_id BIGINT NOT NULL,
    action VARCHAR(20) NOT NULL,
    amount NUMERIC(19, 2) NOT NULL,
    reference_id VARCHAR(100),
    performed_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_audit_wallet
        FOREIGN KEY (wallet_id) REFERENCES wallets(id)
);
