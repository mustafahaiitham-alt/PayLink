package com.paylink.controller;

import com.paylink.dto.DemoCustomerAccount;
import com.paylink.service.DemoCustomerAccountService;
import com.paylink.service.DemoCustomerSessionService;
import jakarta.servlet.http.HttpSession;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/customers")
public class DemoCustomerAccountController {

    private final DemoCustomerAccountService accountService;
    private final DemoCustomerSessionService sessionService;

    public DemoCustomerAccountController(
            DemoCustomerAccountService accountService,
            DemoCustomerSessionService sessionService) {
        this.accountService = accountService;
        this.sessionService = sessionService;
    }

    @GetMapping("/demo")
    public List<DemoCustomerAccount> listDemoAccounts() {
        return accountService.listAccounts();
    }

    @PostMapping("/register")
    public DemoCustomerAccount register(
            @RequestBody Map<String, String> body,
            HttpSession session) {
        DemoCustomerAccount account = accountService.register(
                body.get("displayName"));
        return sessionService.select(account.id(), session);
    }

    @GetMapping("/demo-session")
    public DemoCustomerAccount currentSession(HttpSession session) {
        return sessionService.current(session);
    }

    @PostMapping("/demo-session")
    public DemoCustomerAccount selectDemoAccount(
            @RequestBody Map<String, Object> body,
            HttpSession session) {
        Object customerId = body.get("customerId");
        if (customerId == null) {
            throw new IllegalArgumentException(
                    "Customer ID is required");
        }
        return sessionService.select(
                Long.valueOf(customerId.toString()), session);
    }

    @DeleteMapping("/demo-session")
    public Map<String, String> logout(HttpSession session) {
        sessionService.logout(session);
        return Map.of("status", "SIGNED_OUT");
    }
}
