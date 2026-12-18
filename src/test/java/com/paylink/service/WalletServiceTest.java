
package com.paylink.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import com.paylink.entity.Wallet;

@SpringBootTest
@Transactional
class WalletServiceTest {

    @Autowired
    private WalletService walletService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void shouldCalculateAvailableAndHeldBalance() {

        Wallet wallet = walletService.createWallet(
                System.nanoTime(), "BASIC"
        );

        Long walletId = wallet.getId();

        jdbcTemplate.update(
                "INSERT INTO ledger_entries (wallet_id, entry_type, amount) VALUES (?, ?, ?)",
                walletId, "TOP_UP", new BigDecimal("1000.00")
        );

        jdbcTemplate.update(
                "INSERT INTO ledger_entries (wallet_id, entry_type, amount) VALUES (?, ?, ?)",
                walletId, "HOLD", new BigDecimal("300.00")
        );

        jdbcTemplate.update(
                "INSERT INTO ledger_entries (wallet_id, entry_type, amount) VALUES (?, ?, ?)",
                walletId, "RELEASE", new BigDecimal("100.00")
        );

        assertEquals(
                new BigDecimal("800.00"),
                walletService.getAvailableBalance(walletId)
        );

        assertEquals(
                new BigDecimal("200.00"),
                walletService.getHeldBalance(walletId)
        );
    }

    @Test
    void shouldTopUpWallet() {

        Wallet wallet = walletService.createWallet(
                System.nanoTime(), "BASIC"
        );

        walletService.topUp(
                wallet.getId(),
                new BigDecimal("500.00"),
                "TOPUP-001",
                "Test top up",
                "SYSTEM"
        );

        assertEquals(
                new BigDecimal("500.00"),
                walletService.getAvailableBalance(wallet.getId())
        );

        assertEquals(
                BigDecimal.ZERO,
                walletService.getHeldBalance(wallet.getId())
        );
    }

    @Test
    void shouldHoldFundsSuccessfully() {

        Wallet wallet = walletService.createWallet(
                System.nanoTime(), "BASIC"
        );

        walletService.topUp(
                wallet.getId(),
                new BigDecimal("500.00"),
                "TOPUP-002",
                "Initial balance",
                "SYSTEM"
        );

        walletService.holdFunds(
                wallet.getId(),
                new BigDecimal("200.00"),
                "PAY-001",
                "Bill payment",
                "SYSTEM"
        );

        assertEquals(
                new BigDecimal("300.00"),
                walletService.getAvailableBalance(wallet.getId())
        );

        assertEquals(
                new BigDecimal("200.00"),
                walletService.getHeldBalance(wallet.getId())
        );
    }

    @Test
    void shouldRejectHoldWhenInsufficientBalance() {

        Wallet wallet = walletService.createWallet(
                System.nanoTime(), "BASIC"
        );

        walletService.topUp(
                wallet.getId(),
                new BigDecimal("100.00"),
                "TOPUP-003",
                "Initial balance",
                "SYSTEM"
        );

        assertThrows(
                IllegalStateException.class,
                () -> walletService.holdFunds(
                        wallet.getId(),
                        new BigDecimal("200.00"),
                        "PAY-002",
                        "Bill payment",
                        "SYSTEM"
                )
        );

        assertEquals(
                new BigDecimal("100.00"),
                walletService.getAvailableBalance(wallet.getId())
        );

        assertEquals(
               BigDecimal.ZERO,
                walletService.getHeldBalance(wallet.getId())
        );
    }

    @Test
    void shouldReleaseFundsSuccessfully() {

        Wallet wallet = walletService.createWallet(
                System.nanoTime(), "BASIC"
        );

        walletService.topUp(
                wallet.getId(),
                new BigDecimal("500.00"),
                "TOPUP-004",
                "Initial balance",
                "SYSTEM"
        );

        walletService.holdFunds(
                wallet.getId(),
                new BigDecimal("200.00"),
                "PAY-003",
                "Bill payment",
                "SYSTEM"
        );

        walletService.releaseFunds(
                wallet.getId(),
                new BigDecimal("200.00"),
                "PAY-003",
                "Release payment funds",
                "SYSTEM"
        );

        assertEquals(
                new BigDecimal("500.00"),
                walletService.getAvailableBalance(wallet.getId())
        );

        assertEquals(
                new BigDecimal("0.00"),
                walletService.getHeldBalance(wallet.getId())
        );
    }

    @Test
    void shouldRejectReleaseWhenInsufficientHeldFunds() {

        Wallet wallet = walletService.createWallet(
                System.nanoTime(), "BASIC"
        );

        walletService.topUp(
                wallet.getId(),
                new BigDecimal("500.00"),
                "TOPUP-005",
                "Initial balance",
                "SYSTEM"
        );

        walletService.holdFunds(
                wallet.getId(),
                new BigDecimal("100.00"),
                "PAY-004",
                "Bill payment",
                "SYSTEM"
        );

        assertThrows(
                IllegalStateException.class,
                () -> walletService.releaseFunds(
                        wallet.getId(),
                        new BigDecimal("200.00"),
                        "PAY-004",
                        "Release payment funds",
                        "SYSTEM"
                )
        );

        assertEquals(
                new BigDecimal("400.00"),
                walletService.getAvailableBalance(wallet.getId())
        );

        assertEquals(
                new BigDecimal("100.00"),
                walletService.getHeldBalance(wallet.getId())
        );
    }

    @Test
    void shouldCommitFundsSuccessfully() {

        Wallet wallet = walletService.createWallet(
                System.nanoTime(), "BASIC"
        );

        walletService.topUp(
                wallet.getId(),
                new BigDecimal("500.00"),
                "TOPUP-006",
                "Initial balance",
                "SYSTEM"
        );

        walletService.holdFunds(
                wallet.getId(),
                new BigDecimal("200.00"),
                "PAY-005",
                "Bill payment",
                "SYSTEM"
        );

        walletService.commitFunds(
                wallet.getId(),
                new BigDecimal("200.00"),
                "PAY-005",
                "Successful payment",
                "SYSTEM"
        );

        assertEquals(
                new BigDecimal("300.00"),
                walletService.getAvailableBalance(wallet.getId())
        );

        assertEquals(
                new BigDecimal("0.00"),
                walletService.getHeldBalance(wallet.getId())
        );
    }

    @Test
    void shouldRejectCommitWhenInsufficientHeldFunds() {

        Wallet wallet = walletService.createWallet(
                System.nanoTime(), "BASIC"
        );

        walletService.topUp(
                wallet.getId(),
                new BigDecimal("500.00"),
                "TOPUP-007",
                "Initial balance",
                "SYSTEM"
        );

        walletService.holdFunds(
                wallet.getId(),
                new BigDecimal("100.00"),
                "PAY-006",
                "Bill payment",
                "SYSTEM"
        );

        assertThrows(
                IllegalStateException.class,
                () -> walletService.commitFunds(
                        wallet.getId(),
                        new BigDecimal("200.00"),
                        "PAY-006",
                        "Successful payment",
                        "SYSTEM"
                )
        );

        assertEquals(
                new BigDecimal("400.00"),
                walletService.getAvailableBalance(wallet.getId())
        );

        assertEquals(
                new BigDecimal("100.00"),
                walletService.getHeldBalance(wallet.getId())
        );
    }

    @Test
    void shouldRejectBasicWalletWhenDailyLimitExceeded() {

        Wallet wallet = walletService.createWallet(
                System.nanoTime(), "BASIC"
        );

        walletService.topUp(
                wallet.getId(),
                new BigDecimal("6000.00"),
                "TOPUP-008",
                "Initial balance",
                "SYSTEM"
        );

        walletService.holdFunds(
                wallet.getId(),
                new BigDecimal("5000.00"),
                "PAY-007",
                "First payment",
                "SYSTEM"
        );

        assertThrows(
                IllegalStateException.class,
                () -> walletService.holdFunds(
                        wallet.getId(),
                        new BigDecimal("1.00"),
                        "PAY-008",
                        "Payment exceeding daily limit",
                        "SYSTEM"
                )
        );
    }

    @Test
    void shouldAllowVerifiedWalletDailyLimit() {

        Wallet wallet = walletService.createWallet(
                System.nanoTime(), "VERIFIED"
        );

        walletService.topUp(
                wallet.getId(),
                new BigDecimal("35000.00"),
                "TOPUP-009",
                "Initial balance",
                "SYSTEM"
        );

        walletService.holdFunds(
                wallet.getId(),
                new BigDecimal("30000.00"),
                "PAY-009",
                "Payment within verified daily limit",
                "SYSTEM"
        );

        assertEquals(
                new BigDecimal("5000.00"),
                walletService.getAvailableBalance(wallet.getId())
        );

        assertEquals(
                new BigDecimal("30000.00"),
                walletService.getHeldBalance(wallet.getId())
        );
    }

    @Test
    void shouldRestoreDailyLimitAfterRelease() {

        Wallet wallet = walletService.createWallet(
                System.nanoTime(), "BASIC"
        );

        walletService.topUp(
                wallet.getId(),
                new BigDecimal("10000.00"),
                "TOPUP-010",
                "Initial balance",
                "SYSTEM"
        );

        walletService.holdFunds(
                wallet.getId(),
                new BigDecimal("5000.00"),
                "PAY-010",
                "First payment",
                "SYSTEM"
        );

        walletService.releaseFunds(
                wallet.getId(),
                new BigDecimal("5000.00"),
                "PAY-010",
                "Release payment",
                "SYSTEM"
        );

        walletService.holdFunds(
                wallet.getId(),
                new BigDecimal("5000.00"),
                "PAY-011",
                "Second payment",
                "SYSTEM"
        );

        assertEquals(
                new BigDecimal("5000.00"),
                walletService.getHeldBalance(wallet.getId())
        );
    }

    @Test
    void shouldCreateAuditLogsForAllWalletOperations() {

        Wallet wallet = walletService.createWallet(
                System.nanoTime(), "BASIC"
        );

        Long walletId = wallet.getId();

        walletService.topUp(
                walletId,
                new BigDecimal("500.00"),
                "TOPUP-AUDIT-001",
                "Initial balance",
                "SYSTEM"
        );

        walletService.holdFunds(
                walletId,
                new BigDecimal("200.00"),
                "PAY-AUDIT-001",
                "First payment",
                "SYSTEM"
        );

        walletService.releaseFunds(
                walletId,
                new BigDecimal("200.00"),
                "PAY-AUDIT-001",
                "Release payment",
                "SYSTEM"
        );

        walletService.holdFunds(
                walletId,
                new BigDecimal("100.00"),
                "PAY-AUDIT-002",
                "Second payment",
                "SYSTEM"
        );

        walletService.commitFunds(
                walletId,
                new BigDecimal("100.00"),
                "PAY-AUDIT-002",
                "Successful payment",
                "SYSTEM"
        );

        Integer totalAuditLogs = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM wallet_audit_logs WHERE wallet_id = ?",
                Integer.class,
                walletId
        );

        assertEquals(5, totalAuditLogs);

        Integer topUpLogs = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM wallet_audit_logs WHERE wallet_id = ? AND action = ? AND performed_by = ?",
                Integer.class,
                walletId, "TOP_UP", "SYSTEM"
        );

        Integer holdLogs = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM wallet_audit_logs WHERE wallet_id = ? AND action = ? AND performed_by = ?",
                Integer.class,
                walletId, "HOLD", "SYSTEM"
        );

        Integer releaseLogs = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM wallet_audit_logs WHERE wallet_id = ? AND action = ? AND performed_by = ?",
                Integer.class,
                walletId, "RELEASE", "SYSTEM"
        );

        Integer commitLogs = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM wallet_audit_logs WHERE wallet_id = ? AND action = ? AND performed_by = ?",
                Integer.class,
                walletId, "COMMIT", "SYSTEM"
        );

        assertEquals(1, topUpLogs);
        assertEquals(2, holdLogs);
        assertEquals(1, releaseLogs);
        assertEquals(1, commitLogs);
    }

    @Test
    void shouldNotTopUpTwiceWithSameReference() {

        Wallet wallet = walletService.createWallet(
                System.nanoTime(), "BASIC"
        );

        Long walletId = wallet.getId();

        walletService.topUp(
                walletId,
                new BigDecimal("1000.00"),
                "DUPLICATE-TOPUP-001",
                "First top up",
                "SYSTEM"
        );

        walletService.topUp(
                walletId,
                new BigDecimal("1000.00"),
                "DUPLICATE-TOPUP-001",
                "Repeated top up",
                "SYSTEM"
        );

        assertEquals(
                new BigDecimal("1000.00"),
                walletService.getAvailableBalance(walletId)
        );

        Integer ledgerCount = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM ledger_entries
                WHERE wallet_id = ?
                  AND entry_type = 'TOP_UP'
                  AND reference_id = ?
                """,
                Integer.class,
                walletId,
                "DUPLICATE-TOPUP-001"
        );

        assertEquals(1, ledgerCount);
    }

    @Test
    void shouldRejectSameTopUpReferenceWithDifferentAmount() {

        Wallet wallet = walletService.createWallet(
                System.nanoTime(), "BASIC"
        );

        Long walletId = wallet.getId();

        walletService.topUp(
                walletId,
                new BigDecimal("1000.00"),
                "DUPLICATE-TOPUP-002",
                "First top up",
                "SYSTEM"
        );

        assertThrows(
                IllegalStateException.class,
                () -> walletService.topUp(
                        walletId,
                        new BigDecimal("1500.00"),
                        "DUPLICATE-TOPUP-002",
                        "Different amount",
                        "SYSTEM"
                )
        );

        assertEquals(
                new BigDecimal("1000.00"),
                walletService.getAvailableBalance(walletId)
        );
    }
}
