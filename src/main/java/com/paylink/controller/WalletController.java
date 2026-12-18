package com.paylink.controller;

import com.paylink.entity.Wallet;
import com.paylink.service.WalletService;
import java.math.BigDecimal;
import java.util.Map;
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

    public WalletController(WalletService walletService) {
        this.walletService = walletService;
    }

    @PostMapping
    public Wallet create(@RequestBody Map<String, Object> body) {
        return walletService.createWallet(
                Long.valueOf(body.get("userId").toString()),
                (String) body.get("accountType"));
    }

    @GetMapping("/users/{userId}")
    public Wallet getByUser(@PathVariable Long userId) {
        Wallet wallet = walletService.getWalletByUserId(userId);
        if (wallet == null) {
            throw new IllegalArgumentException("Wallet not found");
        }
        return wallet;
    }

    @GetMapping("/{walletId}/balance")
    public Map<String, BigDecimal> getBalance(
            @PathVariable Long walletId) {
        return Map.of(
                "available",
                walletService.getAvailableBalance(walletId),
                "held",
                walletService.getHeldBalance(walletId));
    }

    @PostMapping("/{walletId}/topups")
    public Map<String, String> topUp(@PathVariable Long walletId,
                                    @RequestBody Map<String, Object> body) {
        walletService.topUp(
                walletId,
                new BigDecimal(body.get("amount").toString()),
                (String) body.get("referenceId"),
                (String) body.getOrDefault(
                        "description", "Wallet top up"),
                (String) body.getOrDefault("performedBy", "CUSTOMER"));
        return Map.of("status", "TOP_UP_RECORDED");
    }
}
