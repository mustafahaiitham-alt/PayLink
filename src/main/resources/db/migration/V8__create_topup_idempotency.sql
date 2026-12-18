CREATE TABLE topup_idempotency (
    id BIGSERIAL PRIMARY KEY,
    wallet_id BIGINT NOT NULL REFERENCES wallets(id),
    reference_id VARCHAR(100) NOT NULL,
    amount NUMERIC(19, 2) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_topup_wallet_reference
        UNIQUE (wallet_id, reference_id),

    CONSTRAINT chk_topup_idempotency_amount
        CHECK (amount > 0)
);

-- Preserve existing top-up references.
-- If a reference was used more than once historically,
-- keep its earliest recorded amount as the canonical amount.
INSERT INTO topup_idempotency (wallet_id, reference_id, amount)
SELECT DISTINCT ON (wallet_id, reference_id)
       wallet_id,
       reference_id,
       amount
FROM ledger_entries
WHERE entry_type = 'TOP_UP'
  AND reference_id IS NOT NULL
  AND reference_id <> ''
ORDER BY wallet_id, reference_id, id;
