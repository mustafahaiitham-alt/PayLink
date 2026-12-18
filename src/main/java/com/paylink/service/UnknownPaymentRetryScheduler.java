package com.paylink.service;

import com.paylink.entity.Payment;
import com.paylink.repository.PaymentRepository;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(
        name = "paylink.event-bus.enabled",
        havingValue = "true")
public class UnknownPaymentRetryScheduler {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(UnknownPaymentRetryScheduler.class);
    private final PaymentRepository paymentRepository;
    private final PaymentService paymentService;
    private final BillerAdapterFactory adapterFactory;

    public UnknownPaymentRetryScheduler(
            PaymentRepository paymentRepository,
            PaymentService paymentService,
            BillerAdapterFactory adapterFactory) {
        this.paymentRepository = paymentRepository;
        this.paymentService = paymentService;
        this.adapterFactory = adapterFactory;
    }

    @Scheduled(fixedDelayString = "${paylink.retry.poll-interval-ms:10000}")
    @Transactional
    public void retryDuePayments() {
        List<String> references =
                paymentRepository.findDueUnknownReferences();
        for (String reference : references) {
            try {
                Payment payment = paymentService.findByReference(reference);
                String outcome = adapterFactory
                        .getAdapter(payment.getBillerCode())
                        .getStatus(reference);
                if (outcome == null || "UNKNOWN".equalsIgnoreCase(outcome)) {
                    paymentService.retryUnknownPayment(
                            reference, "UNKNOWN_PAYMENT_RETRY");
                } else {
                    paymentService.processPayment(
                            reference, outcome,
                            "UNKNOWN_PAYMENT_RETRY");
                }
            } catch (RuntimeException exception) {
                LOGGER.error(
                        "Could not retry unknown payment {}",
                        reference, exception);
            }
        }
    }
}
