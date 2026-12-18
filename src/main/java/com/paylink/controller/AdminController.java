package com.paylink.controller;

import com.paylink.service.FeeCalculator;
import com.paylink.service.FraudSecurityService;
import com.paylink.service.AdminReportService;
import com.paylink.service.WalletService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final FeeCalculator feeCalculator;
    private final WalletService walletService;
    private final FraudSecurityService fraudSecurityService;
    private final AdminReportService adminReportService;

    public AdminController(FeeCalculator feeCalculator,
                           WalletService walletService,
                           FraudSecurityService fraudSecurityService,
                           AdminReportService adminReportService) {
        this.feeCalculator = feeCalculator;
        this.walletService = walletService;
        this.fraudSecurityService = fraudSecurityService;
        this.adminReportService = adminReportService;
    }

    @PostMapping("/fees")
    public Map<String, String> updateFee(
            @RequestBody Map<String, Object> body) {
        String billerCode = (String) body.get("billerCode");
        BigDecimal fixed = body.get("fixedAmount") == null
                ? null
                : new BigDecimal(body.get("fixedAmount").toString());
        BigDecimal percentage = body.get("percentage") == null
                ? null
                : new BigDecimal(body.get("percentage").toString());
        BigDecimal minimum = body.get("minimumAmount") == null
                ? null
                : new BigDecimal(body.get("minimumAmount").toString());
        String performedBy = (String) body.getOrDefault(
                "performedBy", "ADMIN");
        feeCalculator.updateFee(
                billerCode, fixed, percentage, minimum, performedBy);
        return Map.of("status", "FEE_UPDATED");
    }

    @PostMapping("/fees/promotion")
    public Map<String, String> updatePromotion(
            @RequestBody Map<String, Object> body) {
        String billerCode = (String) body.get("billerCode");
        LocalDateTime start = LocalDateTime.parse(
                body.get("start").toString());
        LocalDateTime end = LocalDateTime.parse(
                body.get("end").toString());
        String performedBy = (String) body.getOrDefault(
                "performedBy", "ADMIN");
        feeCalculator.setPromotion(
                billerCode, start, end, performedBy);
        return Map.of("status", "PROMOTION_UPDATED");
    }

    @PostMapping("/limits")
    public Map<String, String> updateLimit(
            @RequestBody Map<String, Object> body) {
        String accountType = (String) body.get("accountType");
        BigDecimal limit = new BigDecimal(
                body.get("dailyPaymentLimit").toString());
        String performedBy = (String) body.getOrDefault(
                "performedBy", "ADMIN");
        walletService.updateDailyPaymentLimit(
                accountType, limit, performedBy);
        return Map.of("status", "LIMIT_UPDATED");
    }

    @PostMapping("/accounts/unblock")
    public Map<String, String> unblock(
            @RequestBody Map<String, Object> body) {
        Long walletId = Long.valueOf(body.get("walletId").toString());
        String performedBy = (String) body.getOrDefault(
                "performedBy", "SUPPORT");
        fraudSecurityService.unblock(walletId, performedBy);
        return Map.of("status", "ACCOUNT_UNBLOCKED");
    }

    @PostMapping("/accounts/verification")
    public Map<String, String> updateVerification(
            @RequestBody Map<String, Object> body) {
        Long walletId = Long.valueOf(body.get("walletId").toString());
        String accountType = body.get("accountType").toString();
        String performedBy = body.getOrDefault(
                "performedBy", "ADMIN").toString();
        walletService.updateVerificationLevel(
                walletId, accountType, performedBy);
        return Map.of("status", "VERIFICATION_UPDATED");
    }

    @PostMapping("/accounts/block")
    public Map<String, String> block(
            @RequestBody Map<String, Object> body) {
        Long walletId = Long.valueOf(body.get("walletId").toString());
        String reason = body.getOrDefault(
                "reason", "Blocked by support").toString();
        String performedBy = body.getOrDefault(
                "performedBy", "SUPPORT").toString();
        fraudSecurityService.block(walletId, reason, performedBy);
        return Map.of("status", "ACCOUNT_BLOCKED");
    }

    @GetMapping("/daily-totals")
    public Map<String, Object> dailyTotals() {
        return adminReportService.getDailyTotals();
    }
}
