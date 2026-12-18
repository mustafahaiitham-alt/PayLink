package com.paylink.service;

import com.paylink.entity.Wallet;
import com.paylink.entity.LedgerEntry;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WalletService {

    private final JdbcTemplate jdbcTemplate;

    public WalletService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Wallet createWallet(Long userId, String accountType) {

        String sql = """
                INSERT INTO wallets (user_id, account_type)
                VALUES (?, ?)
                RETURNING id, user_id, account_type, status, created_at
                """;

        return jdbcTemplate.queryForObject(sql, (rs, rowNum) ->
                new Wallet(
                        rs.getLong("id"),
                        rs.getLong("user_id"),
                        rs.getString("account_type"),
                        rs.getString("status"),
                        rs.getTimestamp("created_at").toLocalDateTime()
                ),
                userId, accountType
        );
    }

    public Wallet getWalletByUserId(Long userId) {

        String sql = """
                SELECT id, user_id, account_type, status, created_at
                FROM wallets
                WHERE user_id = ?
                """;

        List<Wallet> wallets = jdbcTemplate.query(sql, (rs, rowNum) ->
                new Wallet(
                        rs.getLong("id"),
                        rs.getLong("user_id"),
                        rs.getString("account_type"),
                        rs.getString("status"),
                        rs.getTimestamp("created_at").toLocalDateTime()
                ),
                userId
        );

        return wallets.isEmpty() ? null : wallets.get(0);
    }

    @Transactional
    public void updateVerificationLevel(Long walletId, String accountType,
                                        String performedBy) {
        if (walletId == null || accountType == null
                || performedBy == null || performedBy.isBlank()) {
            throw new IllegalArgumentException(
                    "Wallet, account type, and performed by are required");
        }
        String normalizedType = accountType.trim().toUpperCase();
        if (!"BASIC".equals(normalizedType)
                && !"VERIFIED".equals(normalizedType)) {
            throw new IllegalArgumentException(
                    "Account type must be BASIC or VERIFIED");
        }
        int updated = jdbcTemplate.update(
                "UPDATE wallets SET account_type = ? "
                        + "WHERE id = ? AND status = 'ACTIVE'",
                normalizedType, walletId);
        if (updated == 0) {
            throw new IllegalArgumentException(
                    "Active wallet not found: " + walletId);
        }
        jdbcTemplate.update(
                "INSERT INTO administrative_audit_logs "
                        + "(action, entity_type, entity_id, details, "
                        + "performed_by) VALUES (?, ?, ?, ?, ?)",
                "UPDATE_VERIFICATION", "WALLET",
                String.valueOf(walletId),
                "Account type set to " + normalizedType,
                performedBy);
    }

    public BigDecimal getAvailableBalance(Long walletId) {

        String sql = """
                SELECT COALESCE(SUM(
                    CASE
                        WHEN entry_type = 'TOP_UP' THEN amount
                        WHEN entry_type = 'RELEASE' THEN amount
                        WHEN entry_type = 'HOLD' THEN -amount
                        ELSE 0
                    END
                ), 0)
                FROM ledger_entries
                WHERE wallet_id = ?
                """;

        return jdbcTemplate.queryForObject(
                sql, BigDecimal.class, walletId
        );
    }

    public BigDecimal getHeldBalance(Long walletId) {

        String sql = """
                SELECT COALESCE(SUM(
                    CASE
                        WHEN entry_type = 'HOLD' THEN amount
                        WHEN entry_type = 'RELEASE' THEN -amount
                        WHEN entry_type = 'COMMIT' THEN -amount
                        ELSE 0
                    END
                ), 0)
                FROM ledger_entries
                WHERE wallet_id = ?
                """;

        return jdbcTemplate.queryForObject(
                sql, BigDecimal.class, walletId
        );
    }

    public List<LedgerEntry> getTransactionHistory(Long walletId) {
        return jdbcTemplate.query(
                "SELECT id, wallet_id, entry_type, amount, reference_id, "
                        + "description, created_at FROM ledger_entries "
                        + "WHERE wallet_id = ? ORDER BY created_at DESC, id DESC",
                (rs, rowNum) -> new LedgerEntry(
                        rs.getLong("id"),
                        rs.getLong("wallet_id"),
                        rs.getString("entry_type"),
                        rs.getBigDecimal("amount"),
                        rs.getString("reference_id"),
                        rs.getString("description"),
                        rs.getTimestamp("created_at").toLocalDateTime()),
                walletId);
    }

    private BigDecimal getDailyPaymentLimit(String accountType) {

        try {
            return jdbcTemplate.queryForObject(
                    "SELECT daily_payment_limit FROM wallet_limits "
                            + "WHERE account_type = ?",
                    BigDecimal.class,
                    accountType.toUpperCase());
        } catch (org.springframework.dao.EmptyResultDataAccessException ex) {
            if ("BASIC".equalsIgnoreCase(accountType)) {
                return new BigDecimal("5000.00");
            }
            if ("VERIFIED".equalsIgnoreCase(accountType)) {
                return new BigDecimal("30000.00");
            }
            throw new IllegalArgumentException("Invalid account type");
        }
    }

    public void updateDailyPaymentLimit(String accountType,
                                        BigDecimal limit,
                                        String performedBy) {
        if (limit == null || limit.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Daily payment limit must be positive");
        }
        int updated = jdbcTemplate.update(
                "UPDATE wallet_limits SET daily_payment_limit = ?, "
                        + "updated_at = CURRENT_TIMESTAMP "
                        + "WHERE account_type = ?",
                limit, accountType.toUpperCase());
        if (updated == 0) {
            throw new IllegalArgumentException(
                    "Unknown account type: " + accountType);
        }
        jdbcTemplate.update(
                "INSERT INTO administrative_audit_logs "
                        + "(action, entity_type, entity_id, details, performed_by) "
                        + "VALUES (?, ?, ?, ?, ?)",
                "UPDATE_LIMIT", "WALLET_LIMIT",
                accountType.toUpperCase(),
                "Daily limit updated to " + limit, performedBy);
    }

    private BigDecimal getDailyPaymentUsage(Long walletId) {

        String sql = """
                SELECT
                    (
                        SELECT COALESCE(SUM(amount), 0)
                        FROM ledger_entries
                        WHERE wallet_id = ?
                          AND entry_type = 'COMMIT'
                          AND created_at::date = CURRENT_DATE
                    )
                    +
                    (
                        SELECT COALESCE(SUM(active.amount), 0)
                        FROM (
                            SELECT
                                reference_id,
                                SUM(
                                    CASE
                                        WHEN entry_type = 'HOLD' THEN amount
                                        WHEN entry_type IN ('RELEASE', 'COMMIT') THEN -amount
                                        ELSE 0
                                    END
                                ) AS amount,
                                SUM(
                                    CASE
                                        WHEN entry_type = 'HOLD'
                                             AND created_at::date = CURRENT_DATE
                                        THEN amount
                                        ELSE 0
                                    END
                                ) AS held_today
                            FROM ledger_entries
                            WHERE wallet_id = ?
                            GROUP BY reference_id
                        ) active
                        WHERE active.held_today > 0
                    )
                """;

        return jdbcTemplate.queryForObject(
                sql,
                BigDecimal.class,
                walletId,
                walletId
        );
    }

    
private void logAudit(Long walletId, String action,
                      BigDecimal amount, String referenceId,
                      String performedBy) {

    if (performedBy == null || performedBy.isBlank()) {
        throw new IllegalArgumentException("Performed by is required");
    }

    String sql = """
            INSERT INTO wallet_audit_logs
            (wallet_id, action, amount, reference_id, performed_by)
            VALUES (?, ?, ?, ?, ?)
            """;

    jdbcTemplate.update(
            sql,
            walletId,
            action,
            amount,
            referenceId,
            performedBy
    );
}


   
@Transactional
public void topUp(Long walletId, BigDecimal amount,
                  String referenceId, String description,
                  String performedBy) {

    if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
        throw new IllegalArgumentException("Amount must be positive");
    }

    if (referenceId == null || referenceId.isBlank()) {
        throw new IllegalArgumentException("Reference ID is required");
    }

    if (performedBy == null || performedBy.isBlank()) {
        throw new IllegalArgumentException("Performed by is required");
    }

    String checkSql = """
            SELECT id
            FROM wallets
            WHERE id = ? AND status = 'ACTIVE'
            FOR UPDATE
            """;

    jdbcTemplate.queryForObject(
            checkSql,
            Long.class,
            walletId
    );

    String existingSql = """
            SELECT amount
            FROM topup_idempotency
            WHERE wallet_id = ? AND reference_id = ?
            """;

    List<BigDecimal> existingAmounts = jdbcTemplate.query(
            existingSql,
            (rs, rowNum) -> rs.getBigDecimal("amount"),
            walletId,
            referenceId
    );

    if (!existingAmounts.isEmpty()) {

        BigDecimal existingAmount = existingAmounts.get(0);

        if (existingAmount.compareTo(amount) != 0) {
            throw new IllegalStateException(
                    "Reference ID already used with a different amount"
            );
        }

        return;
    }

    String idempotencySql = """
            INSERT INTO topup_idempotency
            (wallet_id, reference_id, amount)
            VALUES (?, ?, ?)
            """;

    jdbcTemplate.update(
            idempotencySql,
            walletId,
            referenceId,
            amount
    );

    String insertSql = """
            INSERT INTO ledger_entries
            (wallet_id, entry_type, amount, reference_id, description)
            VALUES (?, 'TOP_UP', ?, ?, ?)
            """;

    jdbcTemplate.update(
            insertSql,
            walletId,
            amount,
            referenceId,
            description
    );

    logAudit(
            walletId,
            "TOP_UP",
            amount,
            referenceId,
            performedBy
    );
}


   
@Transactional
public void holdFunds(Long walletId, BigDecimal amount,
                      String referenceId, String description,
                      String performedBy) {

    if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
        throw new IllegalArgumentException("Amount must be positive");
    }

    if (referenceId == null || referenceId.isBlank()) {
        throw new IllegalArgumentException("Reference ID is required");
    }

    String checkSql = """
            SELECT account_type
            FROM wallets
            WHERE id = ? AND status = 'ACTIVE'
            FOR UPDATE
            """;

    String accountType = jdbcTemplate.queryForObject(
            checkSql,
            String.class,
            walletId
    );

    BigDecimal availableBalance = getAvailableBalance(walletId);

    if (availableBalance.compareTo(amount) < 0) {
        throw new IllegalStateException("Insufficient balance");
    }

    BigDecimal dailyLimit = getDailyPaymentLimit(accountType);
    BigDecimal dailyUsage = getDailyPaymentUsage(walletId);

    if (dailyUsage.add(amount).compareTo(dailyLimit) > 0) {
        throw new IllegalStateException("Daily payment limit exceeded");
    }

    String insertSql = """
            INSERT INTO ledger_entries
            (wallet_id, entry_type, amount, reference_id, description)
            VALUES (?, 'HOLD', ?, ?, ?)
            """;

    jdbcTemplate.update(
            insertSql,
            walletId,
            amount,
            referenceId,
            description
    );

    logAudit(
            walletId,
            "HOLD",
            amount,
            referenceId,
            performedBy
    );
}


   
@Transactional
public void releaseFunds(Long walletId, BigDecimal amount,
                         String referenceId, String description,
                         String performedBy) {

    if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
        throw new IllegalArgumentException("Amount must be positive");
    }

    if (referenceId == null || referenceId.isBlank()) {
        throw new IllegalArgumentException("Reference ID is required");
    }

    String checkSql = """
            SELECT id
            FROM wallets
            WHERE id = ? AND status = 'ACTIVE'
            FOR UPDATE
            """;

    jdbcTemplate.queryForObject(
            checkSql,
            Long.class,
            walletId
    );

    String heldSql = """
            SELECT COALESCE(SUM(
                CASE
                    WHEN entry_type = 'HOLD' THEN amount
                    WHEN entry_type = 'RELEASE' THEN -amount
                    WHEN entry_type = 'COMMIT' THEN -amount
                    ELSE 0
                END
            ), 0)
            FROM ledger_entries
            WHERE wallet_id = ? AND reference_id = ?
            """;

    BigDecimal heldAmount = jdbcTemplate.queryForObject(
            heldSql,
            BigDecimal.class,
            walletId,
            referenceId
    );

    if (heldAmount.compareTo(amount) < 0) {
        throw new IllegalStateException("Insufficient held funds");
    }

    String insertSql = """
            INSERT INTO ledger_entries
            (wallet_id, entry_type, amount, reference_id, description)
            VALUES (?, 'RELEASE', ?, ?, ?)
            """;

    jdbcTemplate.update(
            insertSql,
            walletId,
            amount,
            referenceId,
            description
    );

    logAudit(
            walletId,
            "RELEASE",
            amount,
            referenceId,
            performedBy
    );
}


    
@Transactional
public void commitFunds(Long walletId, BigDecimal amount,
                        String referenceId, String description,
                        String performedBy) {

    if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
        throw new IllegalArgumentException("Amount must be positive");
    }

    if (referenceId == null || referenceId.isBlank()) {
        throw new IllegalArgumentException("Reference ID is required");
    }

    String checkSql = """
            SELECT id
            FROM wallets
            WHERE id = ? AND status = 'ACTIVE'
            FOR UPDATE
            """;

    jdbcTemplate.queryForObject(
            checkSql,
            Long.class,
            walletId
    );

    String heldSql = """
            SELECT COALESCE(SUM(
                CASE
                    WHEN entry_type = 'HOLD' THEN amount
                    WHEN entry_type = 'RELEASE' THEN -amount
                    WHEN entry_type = 'COMMIT' THEN -amount
                    ELSE 0
                END
            ), 0)
            FROM ledger_entries
            WHERE wallet_id = ? AND reference_id = ?
            """;

    BigDecimal heldAmount = jdbcTemplate.queryForObject(
            heldSql,
            BigDecimal.class,
            walletId,
            referenceId
    );

    if (heldAmount.compareTo(amount) < 0) {
        throw new IllegalStateException("Insufficient held funds");
    }

    String insertSql = """
            INSERT INTO ledger_entries
            (wallet_id, entry_type, amount, reference_id, description)
            VALUES (?, 'COMMIT', ?, ?, ?)
            """;

    jdbcTemplate.update(
            insertSql,
            walletId,
            amount,
            referenceId,
            description
    );

    logAudit(
            walletId,
            "COMMIT",
            amount,
            referenceId,
            performedBy
    );
}

}
