package com.paylink.controller;

import com.paylink.service.ReconciliationService;
import java.util.Map;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reconciliation")
public class ReconciliationController {

    private final ReconciliationService reconciliationService;

    public ReconciliationController(
            ReconciliationService reconciliationService) {
        this.reconciliationService = reconciliationService;
    }

    @PostMapping
    public Map<String, String> reconcile(
            @RequestBody Map<String, Object> body) {
        String reference = (String) body.get("paymentReference");
        String billerStatus = (String) body.get("billerStatus");
        String performedBy = (String) body.getOrDefault(
                "performedBy", "RECONCILIATION");
        reconciliationService.reconcile(
                reference, billerStatus, performedBy);
        return Map.of("status", "RECONCILIATION_RECORDED");
    }

    @PostMapping(path = "/settlement",
            consumes = {MediaType.TEXT_PLAIN_VALUE, "text/csv"})
    public Map<String, Object> reconcileSettlement(
            @RequestBody String csv) {
        int processed = reconciliationService.reconcileSettlementCsv(
                csv, "RECONCILIATION");
        return Map.of(
                "status", "SETTLEMENT_PROCESSED",
                "paymentsProcessed", processed);
    }

    @GetMapping("/report")
    public List<Map<String, Object>> report() {
        return reconciliationService.getReport();
    }
}
