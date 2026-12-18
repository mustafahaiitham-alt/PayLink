package com.paylink.service;

import com.paylink.dto.DemoCustomerAccount;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DemoCustomerSessionService {

    private static final String CUSTOMER_SESSION_KEY =
            DemoCustomerSessionService.class.getName() + ".customerId";

    private final DemoCustomerAccountService accountService;
    private final JdbcTemplate jdbcTemplate;

    public DemoCustomerSessionService(
            DemoCustomerAccountService accountService,
            JdbcTemplate jdbcTemplate) {
        this.accountService = accountService;
        this.jdbcTemplate = jdbcTemplate;
    }

    public DemoCustomerAccount current(
            jakarta.servlet.http.HttpSession session) {
        Object customerId = session.getAttribute(CUSTOMER_SESSION_KEY);
        if (!(customerId instanceof Long id)) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Choose a demo customer account first");
        }
        try {
            return accountService.getAccount(id);
        } catch (IllegalArgumentException exception) {
            session.removeAttribute(CUSTOMER_SESSION_KEY);
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Demo customer account is no longer available",
                    exception);
        }
    }

    public DemoCustomerAccount select(
            Long customerId,
            jakarta.servlet.http.HttpSession session) {
        DemoCustomerAccount account = accountService.getAccount(customerId);
        session.setAttribute(CUSTOMER_SESSION_KEY, account.id());
        return account;
    }

    public void logout(jakarta.servlet.http.HttpSession session) {
        session.invalidate();
    }

    public void requireWalletOwner(
            Long walletId,
            jakarta.servlet.http.HttpSession session) {
        DemoCustomerAccount account = current(session);
        List<Long> owners = jdbcTemplate.query(
                """
                SELECT c.id
                FROM wallets w
                JOIN customer_accounts c
                    ON c.wallet_user_id = w.user_id
                WHERE w.id = ?
                """,
                (rs, rowNum) -> rs.getLong("id"),
                walletId);
        if (owners.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Wallet not found");
        }
        if (!account.id().equals(owners.get(0))) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "This wallet belongs to another customer");
        }
    }

    public void requirePaymentOwner(
            String reference,
            jakarta.servlet.http.HttpSession session) {
        DemoCustomerAccount account = current(session);
        List<Long> owners = jdbcTemplate.query(
                """
                SELECT c.id
                FROM payments p
                JOIN wallets w ON w.id = p.wallet_id
                JOIN customer_accounts c
                    ON c.wallet_user_id = w.user_id
                WHERE p.reference = ?
                """,
                (rs, rowNum) -> rs.getLong("id"),
                reference);
        if (owners.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Payment not found");
        }
        if (!account.id().equals(owners.get(0))) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "This payment belongs to another customer");
        }
    }
}
