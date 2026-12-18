package com.paylink.controller;

import com.paylink.dto.PaymentRequest;
import com.paylink.entity.Payment;
import com.paylink.entity.PaymentAuditLog;
import com.paylink.entity.PaymentStatusHistory;
import com.paylink.service.PaymentService;
import com.paylink.service.PaymentOutcomeHandler;
import com.paylink.service.BillerAdapterFactory;
import com.paylink.service.DemoCustomerSessionService;
import jakarta.servlet.http.HttpSession;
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
    private final BillerAdapterFactory adapterFactory;
    private final DemoCustomerSessionService sessionService;

    public PaymentController(PaymentService paymentService,
                             PaymentOutcomeHandler outcomeHandler,
                             BillerAdapterFactory adapterFactory,
                             DemoCustomerSessionService sessionService) {
        this.paymentService = paymentService;
        this.outcomeHandler = outcomeHandler;
        this.adapterFactory = adapterFactory;
        this.sessionService = sessionService;
    }

    @PostMapping
    public Payment create(@RequestBody PaymentRequest request,
                          HttpSession session) {
        String performedBy = "CUSTOMER:"
                + sessionService.current(session).id();
        sessionService.requireWalletOwner(request.getWalletId(), session);
        return paymentService.createPayment(request, performedBy);
    }

    @PostMapping("/{reference}/process")
    public Payment process(@PathVariable String reference,
                           @RequestBody Map<String, String> body,
                           HttpSession session) {
        sessionService.requirePaymentOwner(reference, session);
        return outcomeHandler.handle(
                reference, body.get("outcome"),
                "CUSTOMER:" + sessionService.current(session).id());
    }

    @PostMapping("/{reference}/submit")
    public Payment submit(@PathVariable String reference,
                          HttpSession session) {
        sessionService.requirePaymentOwner(reference, session);
        Payment payment = paymentService.findByReference(reference);
        if (payment.getStatus() != com.paylink.entity.PaymentStatus.FUNDS_HELD
                && payment.getStatus()
                        != com.paylink.entity.PaymentStatus.SENT_TO_BILLER) {
            throw new IllegalStateException(
                    "Payment is not ready to be submitted to a biller");
        }
        Map<String, Object> billerResponse = adapterFactory
                .getAdapter(payment.getBillerCode())
                .pay(payment.getBillReference(), payment.getAmount(),
                        Map.of("paymentReference", payment.getReference()));
        return paymentService.processPayment(
                reference,
                String.valueOf(billerResponse.get("outcome")),
                "BILLER:" + payment.getBillerCode());
    }

    @PostMapping("/{reference}/retry")
    public Payment retry(@PathVariable String reference,
                         HttpSession session) {
        sessionService.requirePaymentOwner(reference, session);
        return paymentService.retryUnknownPayment(reference, "SYSTEM");
    }

    @PostMapping("/{reference}/refund")
    public Payment refund(@PathVariable String reference,
                          HttpSession session) {
        sessionService.requirePaymentOwner(reference, session);
        return paymentService.refundFailedPayment(reference, "SUPPORT");
    }

    @GetMapping("/{reference}")
    public Payment find(@PathVariable String reference,
                        HttpSession session) {
        sessionService.requirePaymentOwner(reference, session);
        return paymentService.findByReference(reference);
    }

    @GetMapping("/{reference}/history")
    public List<PaymentStatusHistory> history(
            @PathVariable String reference,
            HttpSession session) {
        sessionService.requirePaymentOwner(reference, session);
        return paymentService.getPaymentHistory(reference);
    }

    @GetMapping("/{reference}/audit")
    public List<PaymentAuditLog> audit(@PathVariable String reference,
                                       HttpSession session) {
        sessionService.requirePaymentOwner(reference, session);
        return paymentService.getPaymentAuditLogs(reference);
    }

    @GetMapping("/search/{reference}")
    public ResponseEntity<Payment> search(
            @PathVariable String reference,
            HttpSession session) {
        sessionService.requirePaymentOwner(reference, session);
        return ResponseEntity.ok(
                paymentService.searchByReference(reference));
    }
}
