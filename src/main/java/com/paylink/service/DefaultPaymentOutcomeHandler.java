package com.paylink.service;

import com.paylink.entity.Payment;
import org.springframework.stereotype.Service;

@Service
public class DefaultPaymentOutcomeHandler implements PaymentOutcomeHandler {

    private final PaymentService paymentService;

    public DefaultPaymentOutcomeHandler(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @Override
    public Payment handle(String reference, String outcome,
                          String performedBy) {
        return paymentService.processPayment(
                reference, outcome, performedBy);
    }

    @Override
    public Payment apply(String reference, String outcome,
                         String performedBy) {
        return handle(reference, outcome, performedBy);
    }
}
