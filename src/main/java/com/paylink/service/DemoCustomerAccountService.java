package com.paylink.service;

import com.paylink.dto.DemoCustomerAccount;
import com.paylink.entity.Wallet;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DemoCustomerAccountService {

    private final JdbcTemplate jdbcTemplate;
    private final WalletService walletService;

    public DemoCustomerAccountService(JdbcTemplate jdbcTemplate,
                                      WalletService walletService) {
        this.jdbcTemplate = jdbcTemplate;
        this.walletService = walletService;
    }

    public List<DemoCustomerAccount> listAccounts() {
        return jdbcTemplate.query(
                """
                SELECT c.id, c.display_name, w.id AS wallet_id,
                       w.account_type
                FROM customer_accounts c
                JOIN wallets w ON w.user_id = c.wallet_user_id
                ORDER BY c.id DESC
                """,
                (rs, rowNum) -> new DemoCustomerAccount(
                        rs.getLong("id"),
                        rs.getString("display_name"),
                        rs.getLong("wallet_id"),
                        rs.getString("account_type")));
    }

    @Transactional
    public DemoCustomerAccount register(String displayName) {
        if (displayName == null || displayName.isBlank()) {
            throw new IllegalArgumentException(
                    "Customer name is required");
        }
        String normalizedName = displayName.trim();
        if (normalizedName.length() > 100) {
            throw new IllegalArgumentException(
                    "Customer name must be at most 100 characters");
        }

        Long walletUserId = jdbcTemplate.queryForObject(
                "SELECT nextval('customer_wallet_user_id_seq')",
                Long.class);
        Long customerId = jdbcTemplate.queryForObject(
                "INSERT INTO customer_accounts "
                        + "(wallet_user_id, display_name) "
                        + "VALUES (?, ?) RETURNING id",
                Long.class,
                walletUserId,
                normalizedName);
        Wallet wallet = walletService.createWallet(walletUserId, "BASIC");
        return new DemoCustomerAccount(
                customerId,
                normalizedName,
                wallet.getId(),
                wallet.getAccountType());
    }

    public DemoCustomerAccount getAccount(Long customerId) {
        if (customerId == null) {
            throw new IllegalArgumentException(
                    "Customer ID is required");
        }
        List<DemoCustomerAccount> accounts = jdbcTemplate.query(
                """
                SELECT c.id, c.display_name, w.id AS wallet_id,
                       w.account_type
                FROM customer_accounts c
                JOIN wallets w ON w.user_id = c.wallet_user_id
                WHERE c.id = ?
                """,
                (rs, rowNum) -> new DemoCustomerAccount(
                        rs.getLong("id"),
                        rs.getString("display_name"),
                        rs.getLong("wallet_id"),
                        rs.getString("account_type")),
                customerId);
        if (accounts.isEmpty()) {
            throw new IllegalArgumentException(
                    "Demo customer account not found");
        }
        return accounts.get(0);
    }

    @Transactional
    public Wallet getOrCreateWallet(Long customerId) {
        Long walletUserId = jdbcTemplate.queryForObject(
                "SELECT wallet_user_id FROM customer_accounts WHERE id = ?",
                Long.class,
                customerId);
        Wallet wallet = walletService.getWalletByUserId(walletUserId);
        return wallet == null
                ? walletService.createWallet(walletUserId, "BASIC")
                : wallet;
    }
}
