package com.paylink.controller;

import com.paylink.dto.PaymentRequest;
import com.paylink.entity.Payment;
import com.paylink.entity.PaymentAuditLog;
import com.paylink.entity.PaymentStatusHistory;
import com.paylink.service.PaymentService;
import com.paylink.service.PaymentOutcomeHandler;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;
    private final PaymentOutcomeHandler outcomeHandler;

    public PaymentController(PaymentService paymentService,
                             PaymentOutcomeHandler outcomeHandler) {
        this.paymentService = paymentService;
        this.outcomeHandler = outcomeHandler;
    }

    @PostMapping
    public Payment create(@RequestBody PaymentRequest request) {
        return paymentService.createPayment(request, "CUSTOMER");
    }

    @PostMapping("/{reference}/process")
    public Payment process(@PathVariable String reference,
                           @RequestBody Map<String, String> body) {
        return outcomeHandler.handle(
                reference, body.get("outcome"), "SYSTEM");
    }

    @PostMapping("/{reference}/retry")
    public Payment retry(@PathVariable String reference) {
        return paymentService.retryUnknownPayment(reference, "SYSTEM");
    }

    @PostMapping("/{reference}/refund")
    public Payment refund(@PathVariable String reference) {
        return paymentService.refundFailedPayment(reference, "SUPPORT");
    }

    @GetMapping("/{reference}")
    public Payment find(@PathVariable String reference) {
        return paymentService.findByReference(reference);
    }

    @GetMapping("/{reference}/history")
    public List<PaymentStatusHistory> history(
            @PathVariable String reference) {
        return paymentService.getPaymentHistory(reference);
    }

    @GetMapping("/{reference}/audit")
    public List<PaymentAuditLog> audit(@PathVariable String reference) {
        return paymentService.getPaymentAuditLogs(reference);
    }

    @GetMapping("/search/{reference}")
    public ResponseEntity<Payment> search(
            @PathVariable String reference) {
        return ResponseEntity.ok(
                paymentService.searchByReference(reference));
    }
}
