
package com.paylink.entity;

public enum PaymentStatus {

    INITIATED,
    FUNDS_HELD,
    SENT_TO_BILLER,
    COMPLETED,
    FAILED,
    UNKNOWN,
    REFUNDED,
    REJECTED;

    public boolean canTransitionTo(PaymentStatus next) {
        if (next == null) {
            return false;
        }
        return switch (this) {
            case INITIATED -> next == FUNDS_HELD || next == REJECTED;
            case FUNDS_HELD -> next == SENT_TO_BILLER
                    || next == FAILED || next == UNKNOWN;
            case SENT_TO_BILLER -> next == COMPLETED
                    || next == FAILED || next == UNKNOWN;
            case UNKNOWN -> next == SENT_TO_BILLER
                    || next == COMPLETED || next == FAILED;
            case FAILED -> next == REFUNDED;
            case COMPLETED, REFUNDED, REJECTED -> false;
        };
    }

    public static boolean isValidTransition(PaymentStatus current,
                                             PaymentStatus next) {
        return current != null && current.canTransitionTo(next);
    }
}
