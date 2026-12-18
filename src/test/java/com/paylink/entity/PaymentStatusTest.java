package com.paylink.entity;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PaymentStatusTest {

    @Test
    void shouldAllowOnlyLifecycleTransitions() {
        assertTrue(PaymentStatus.INITIATED.canTransitionTo(
                PaymentStatus.FUNDS_HELD));
        assertTrue(PaymentStatus.SENT_TO_BILLER.canTransitionTo(
                PaymentStatus.UNKNOWN));
        assertTrue(PaymentStatus.UNKNOWN.canTransitionTo(
                PaymentStatus.COMPLETED));
        assertTrue(PaymentStatus.FAILED.canTransitionTo(
                PaymentStatus.REFUNDED));
        assertFalse(PaymentStatus.COMPLETED.canTransitionTo(
                PaymentStatus.FAILED));
        assertFalse(PaymentStatus.REFUNDED.canTransitionTo(
                PaymentStatus.COMPLETED));
        assertFalse(PaymentStatus.INITIATED.canTransitionTo(null));
    }
}
