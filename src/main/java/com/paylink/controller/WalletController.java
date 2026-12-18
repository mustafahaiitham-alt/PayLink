package com.paylink.controller;

import com.paylink.entity.Wallet;
import com.paylink.entity.LedgerEntry;
import com.paylink.dto.DemoCustomerAccount;
import com.paylink.service.DemoCustomerSessionService;
import com.paylink.service.DemoCustomerAccountService;
import com.paylink.service.WalletService;
import jakarta.servlet.http.HttpSession;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/wallets")
public class WalletController {

    private final WalletService walletService;
    private final DemoCustomerSessionService sessionService;
    private final DemoCustomerAccountService accountService;

    public WalletController(WalletService walletService,
                            DemoCustomerSessionService sessionService,
                            DemoCustomerAccountService accountService) {
        this.walletService = walletService;
        this.sessionService = sessionService;
        this.accountService = accountService;
    }

    @PostMapping
    public Wallet create(@RequestBody Map<String, Object> body,
                         HttpSession session) {
        DemoCustomerAccount customer = sessionService.current(session);
        Object requestedUserId = body.get("userId");
        if (requestedUserId != null
                && !customer.id().equals(
                        Long.valueOf(requestedUserId.toString()))) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "A customer can only create their own wallet");
        }
        return accountService.getOrCreateWallet(customer.id());
    }

    @GetMapping("/users/{userId}")
    public Wallet getByUser(@PathVariable Long userId,
                            HttpSession session) {
        DemoCustomerAccount customer = sessionService.current(session);
        if (!customer.id().equals(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "A customer can only view their own wallet");
        }
        return accountService.getOrCreateWallet(customer.id());
    }

    @GetMapping("/{walletId}/balance")
    public Map<String, BigDecimal> getBalance(
            @PathVariable Long walletId,
            HttpSession session) {
        sessionService.requireWalletOwner(walletId, session);
        return Map.of(
                "available",
                walletService.getAvailableBalance(walletId),
                "held",
                walletService.getHeldBalance(walletId));
    }

    @GetMapping("/{walletId}/transactions")
    public List<LedgerEntry> transactions(@PathVariable Long walletId,
                                          HttpSession session) {
        sessionService.requireWalletOwner(walletId, session);
        return walletService.getTransactionHistory(walletId);
    }

    @PostMapping("/{walletId}/topups")
    public Map<String, String> topUp(@PathVariable Long walletId,
                                    @RequestBody Map<String, Object> body,
                                    HttpSession session) {
        DemoCustomerAccount customer = sessionService.current(session);
        sessionService.requireWalletOwner(walletId, session);
        walletService.topUp(
                walletId,
                new BigDecimal(body.get("amount").toString()),
                (String) body.get("referenceId"),
                (String) body.getOrDefault(
                        "description", "Wallet top up"),
                "CUSTOMER:" + customer.id());
        return Map.of("status", "TOP_UP_RECORDED");
    }
}
