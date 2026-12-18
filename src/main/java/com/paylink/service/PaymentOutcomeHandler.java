package com.paylink.service;

import com.paylink.entity.Payment;

public interface PaymentOutcomeHandler {

    Payment handle(String reference, String outcome, String performedBy);

    default Payment apply(String reference, String outcome,
                          String performedBy) {
        return handle(reference, outcome, performedBy);
    }
}
