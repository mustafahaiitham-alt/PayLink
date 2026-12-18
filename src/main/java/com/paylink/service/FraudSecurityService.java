package com.paylink.service;

import java.time.LocalDateTime;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FraudSecurityService {

    private final JdbcTemplate jdbcTemplate;
    private final AccountBlockRecorder blockRecorder;

    public FraudSecurityService(JdbcTemplate jdbcTemplate,
                                AccountBlockRecorder blockRecorder) {
        this.jdbcTemplate = jdbcTemplate;
        this.blockRecorder = blockRecorder;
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
            blockRecorder.block(
                    walletId,
                    "More than 5 payment requests in 60 seconds",
                    "FRAUD_CHECK");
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
        blockRecorder.unblock(walletId, performedBy);
    }

    public void block(Long walletId, String reason, String performedBy) {
        if (walletId == null || reason == null || reason.isBlank()
                || performedBy == null || performedBy.isBlank()) {
            throw new IllegalArgumentException(
                    "Wallet, reason, and performed by are required");
        }
        Integer walletCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM wallets WHERE id = ?",
                Integer.class, walletId);
        if (walletCount == null || walletCount == 0) {
            throw new IllegalArgumentException("Wallet not found");
        }
        blockRecorder.block(walletId, reason, performedBy);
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
