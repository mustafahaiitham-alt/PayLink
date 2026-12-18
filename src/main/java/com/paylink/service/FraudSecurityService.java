package com.paylink.service;

import java.time.LocalDateTime;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FraudSecurityService {

    private final JdbcTemplate jdbcTemplate;

    public FraudSecurityService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public void checkAndRecordPayment(Long walletId, String reference) {
        if (walletId == null) {
            throw new IllegalArgumentException("Wallet ID is required");
        }

        Integer blockedCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM blocked_accounts "
                        + "WHERE wallet_id = ? AND blocked_until > CURRENT_TIMESTAMP",
                Integer.class, walletId);
        if (blockedCount != null && blockedCount > 0) {
            throw new IllegalStateException(
                    "Wallet is temporarily blocked");
        }

        jdbcTemplate.update(
                "INSERT INTO fraud_payment_activity "
                        + "(wallet_id, payment_reference) VALUES (?, ?)",
                walletId, reference);

        Integer recentCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM fraud_payment_activity "
                        + "WHERE wallet_id = ? "
                        + "AND attempted_at >= CURRENT_TIMESTAMP - INTERVAL '60 seconds'",
                Integer.class, walletId);

        if (recentCount != null && recentCount > 5) {
            jdbcTemplate.update(
                    "INSERT INTO blocked_accounts "
                            + "(wallet_id, blocked_until, reason) "
                            + "VALUES (?, CURRENT_TIMESTAMP + INTERVAL '10 minutes', ?) "
                            + "ON CONFLICT (wallet_id) DO UPDATE "
                            + "SET blocked_until = CURRENT_TIMESTAMP + INTERVAL '10 minutes', "
                            + "reason = EXCLUDED.reason",
                    walletId,
                    "More than 5 payment requests in 60 seconds");
            throw new IllegalStateException(
                    "Wallet blocked for excessive payment activity");
        }
    }

    public boolean isBlocked(Long walletId) {
        try {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM blocked_accounts "
                            + "WHERE wallet_id = ? "
                            + "AND blocked_until > CURRENT_TIMESTAMP",
                    Integer.class, walletId);
            return count != null && count > 0;
        } catch (EmptyResultDataAccessException ex) {
            return false;
        }
    }

    public void unblock(Long walletId, String performedBy) {
        jdbcTemplate.update(
                "DELETE FROM blocked_accounts WHERE wallet_id = ?",
                walletId);
        jdbcTemplate.update(
                "INSERT INTO administrative_audit_logs "
                        + "(action, entity_type, entity_id, details, performed_by) "
                        + "VALUES (?, ?, ?, ?, ?)",
                "UNBLOCK_ACCOUNT", "WALLET", String.valueOf(walletId),
                "Account unblocked", performedBy);
    }

    public LocalDateTime getBlockedUntil(Long walletId) {
        try {
            return jdbcTemplate.queryForObject(
                    "SELECT blocked_until FROM blocked_accounts "
                            + "WHERE wallet_id = ?",
                    (rs, rowNum) -> rs.getTimestamp("blocked_until")
                            .toLocalDateTime(),
                    walletId);
        } catch (EmptyResultDataAccessException ex) {
            return null;
        }
    }
}
