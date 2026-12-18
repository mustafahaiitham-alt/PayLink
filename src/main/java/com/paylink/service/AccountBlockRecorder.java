package com.paylink.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountBlockRecorder {

    private final JdbcTemplate jdbcTemplate;

    public AccountBlockRecorder(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void block(Long walletId, String reason, String performedBy) {
        jdbcTemplate.update(
                "INSERT INTO blocked_accounts "
                        + "(wallet_id, blocked_until, reason) "
                        + "VALUES (?, CURRENT_TIMESTAMP + INTERVAL '10 minutes', ?) "
                        + "ON CONFLICT (wallet_id) DO UPDATE "
                        + "SET blocked_until = EXCLUDED.blocked_until, "
                        + "reason = EXCLUDED.reason",
                walletId, reason);
        audit("BLOCK_ACCOUNT", walletId, reason, performedBy);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void unblock(Long walletId, String performedBy) {
        jdbcTemplate.update(
                "DELETE FROM blocked_accounts WHERE wallet_id = ?",
                walletId);
        audit("UNBLOCK_ACCOUNT", walletId, "Account unblocked", performedBy);
    }

    private void audit(String action, Long walletId, String details,
                       String performedBy) {
        jdbcTemplate.update(
                "INSERT INTO administrative_audit_logs "
                        + "(action, entity_type, entity_id, details, "
                        + "performed_by) VALUES (?, ?, ?, ?, ?)",
                action, "WALLET", String.valueOf(walletId),
                details, performedBy);
    }
}
