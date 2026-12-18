package com.paylink.controller;

import com.paylink.dto.PaymentRequest;
import com.paylink.entity.Payment;
import com.paylink.service.AgentPaymentService;
import java.util.Map;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/agents")
public class AgentPaymentController {

    private final AgentPaymentService agentPaymentService;

    public AgentPaymentController(
            AgentPaymentService agentPaymentService) {
        this.agentPaymentService = agentPaymentService;
    }

    @PostMapping("/{agentWalletId}/payments")
    public Payment payOnBehalf(@PathVariable Long agentWalletId,
                               @RequestBody Map<String, Object> body) {
        PaymentRequest request = new PaymentRequest();
        request.setWalletId(Long.valueOf(
                body.get("customerWalletId").toString()));
        request.setIdempotencyKey(
                (String) body.get("idempotencyKey"));
        request.setBillerCode((String) body.get("billerCode"));
        request.setBillReference(
                (String) body.get("billReference"));
        request.setAmount(new java.math.BigDecimal(
                body.get("amount").toString()));
        String performedBy = (String) body.getOrDefault(
                "performedBy", "AGENT");
        return agentPaymentService.payOnBehalf(
                agentWalletId, request, performedBy);
    }

    @PostMapping("/{agentWalletId}/payments/{paymentReference}/commission")
    public Map<String, String> creditCommission(
            @PathVariable Long agentWalletId,
            @PathVariable String paymentReference,
            @RequestBody(required = false) Map<String, Object> body) {
        String performedBy = body == null
                ? "AGENT"
                : (String) body.getOrDefault("performedBy", "AGENT");
        agentPaymentService.creditCommission(
                paymentReference, agentWalletId, performedBy);
        return Map.of("status", "COMMISSION_PROCESSED");
    }
}
