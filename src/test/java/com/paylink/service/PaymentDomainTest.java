package com.paylink.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.paylink.entity.Payment;
import com.paylink.entity.PaymentStatus;
import com.paylink.repository.PaymentRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

@ExtendWith(MockitoExtension.class)
class PaymentDomainTest {

    @Mock
    private PaymentRepository repository;
    @Mock
    private WalletService walletService;
    @Mock
    private FeeCalculator feeCalculator;
    @Mock
    private FraudSecurityService fraudSecurityService;
    @Mock
    private JdbcTemplate jdbcTemplate;
    @Mock
    private NotificationService notificationService;

    private PaymentService paymentService;

    @BeforeEach
    void setUp() {
        paymentService = new PaymentService(
                repository, walletService, feeCalculator,
                fraudSecurityService, jdbcTemplate, notificationService);
    }

    @Test
    void shouldReturnOriginalPaymentForRepeatedIdempotencyKey() {
        Payment payment = payment(PaymentStatus.FUNDS_HELD);
        when(repository.findByIdempotencyKey(10L, "same-key"))
                .thenReturn(Optional.of(payment));

        Payment result = paymentService.initiatePayment(
                10L, "same-key", "AQUACO", "BILL-1",
                new BigDecimal("80.00"), "CUSTOMER");

        assertEquals(payment, result);
        verify(fraudSecurityService, never())
                .checkAndRecordPayment(any(), anyString());
        verify(walletService, never()).holdFunds(
                any(), any(), anyString(), anyString(), anyString());
    }

    @Test
    void shouldCommitFundsAndNotifyOnSuccessfulPayment() {
        Payment payment = payment(PaymentStatus.SENT_TO_BILLER);
        when(repository.findByReference("PAY-1"))
                .thenReturn(Optional.of(payment));

        Payment result = paymentService.processPayment(
                "PAY-1", "COMPLETED", "CALLBACK");

        assertEquals(PaymentStatus.COMPLETED, result.getStatus());
        verify(walletService).commitFunds(
                eq(10L), eq(new BigDecimal("105.00")),
                eq("PAY-1"), anyString(), eq("CALLBACK"));
        verify(notificationService).processPaymentEvent(
                "PAY-1", "COMPLETED", "SYSTEM");
    }

    @Test
    void shouldReleaseFundsAndNotifyAfterBillerRejection() {
        Payment payment = payment(PaymentStatus.SENT_TO_BILLER);
        when(repository.findByReference("PAY-1"))
                .thenReturn(Optional.of(payment));

        Payment result = paymentService.processPayment(
                "PAY-1", "REJECTED", "CALLBACK");

        assertEquals(PaymentStatus.REFUNDED, result.getStatus());
        verify(walletService).releaseFunds(
                eq(10L), eq(new BigDecimal("105.00")),
                eq("PAY-1"), anyString(), eq("CALLBACK"));
        verify(walletService, never()).commitFunds(
                any(), any(), anyString(), anyString(), anyString());
        verify(notificationService).processPaymentEvent(
                "PAY-1", "FAILED", "SYSTEM");
    }

    @Test
    void shouldKeepFundsHeldForUnknownOutcome() {
        Payment payment = payment(PaymentStatus.SENT_TO_BILLER);
        when(repository.findByReference("PAY-1"))
                .thenReturn(Optional.of(payment));

        Payment result = paymentService.processPayment(
                "PAY-1", "UNKNOWN", "SYSTEM");

        assertEquals(PaymentStatus.UNKNOWN, result.getStatus());
        verify(walletService, never()).releaseFunds(
                any(), any(), anyString(), anyString(), anyString());
        verify(walletService, never()).commitFunds(
                any(), any(), anyString(), anyString(), anyString());
    }

    @Test
    void shouldKeepAcceptedTopUpNetPaymentPendingForCallback() {
        Payment payment = payment(PaymentStatus.FUNDS_HELD);
        when(repository.findByReference("PAY-1"))
                .thenReturn(Optional.of(payment));

        Payment result = paymentService.processPayment(
                "PAY-1", "ACCEPTED", "TOPUPNET");

        assertEquals(PaymentStatus.SENT_TO_BILLER, result.getStatus());
        verify(walletService, never()).commitFunds(
                any(), any(), anyString(), anyString(), anyString());
        verify(walletService, never()).releaseFunds(
                any(), any(), anyString(), anyString(), anyString());
    }

    @Test
    void shouldIgnoreDuplicateCompletedCallback() {
        Payment payment = payment(PaymentStatus.COMPLETED);
        when(repository.findByReference("PAY-1"))
                .thenReturn(Optional.of(payment));

        paymentService.processPayment(
                "PAY-1", "COMPLETED", "CALLBACK");

        verify(walletService, never()).commitFunds(
                any(), any(), anyString(), anyString(), anyString());
        verify(walletService, never()).releaseFunds(
                any(), any(), anyString(), anyString(), anyString());
    }

    @Test
    void shouldRejectInvalidPaymentTransition() {
        Payment payment = payment(PaymentStatus.COMPLETED);

        assertThrows(IllegalStateException.class,
                () -> paymentService.transitionStatus(
                        payment, PaymentStatus.FAILED,
                        "invalid", "SYSTEM"));
    }

    @Test
    void shouldCreatePaymentHoldFundsAndRecordInitialStatuses() {
        when(repository.findByIdempotencyKey(10L, "new-key"))
                .thenReturn(Optional.empty());
        when(feeCalculator.calculateFee(
                "AQUACO", new BigDecimal("80.00")))
                .thenReturn(new BigDecimal("2.50"));
        when(repository.insert(any(Payment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Payment payment = paymentService.initiatePayment(
                10L, "new-key", "AQUACO", "METER-1",
                new BigDecimal("80.00"), "CUSTOMER");

        assertEquals(PaymentStatus.FUNDS_HELD, payment.getStatus());
        assertEquals(new BigDecimal("82.50"), payment.getTotalAmount());
        verify(fraudSecurityService).checkAndRecordPayment(
                eq(10L), anyString());
        verify(walletService).holdFunds(
                eq(10L), eq(new BigDecimal("82.50")),
                eq(payment.getReference()), anyString(), eq("CUSTOMER"));
    }

    @Test
    void shouldRejectPaymentOutsideAmountLimits() {
        assertThrows(IllegalArgumentException.class,
                () -> paymentService.initiatePayment(
                        10L, "key", "AQUACO", "BILL",
                        new BigDecimal("4.99"), "CUSTOMER"));
    }

    @Test
    void shouldRejectMissingPaymentFields() {
        assertThrows(IllegalArgumentException.class,
                () -> paymentService.initiatePayment(
                        10L, " ", "AQUACO", "BILL",
                        new BigDecimal("10.00"), "CUSTOMER"));
    }

    @Test
    void shouldRescheduleUnknownPaymentRetry() {
        Payment payment = payment(PaymentStatus.UNKNOWN);
        payment.setNextRetryAt(LocalDateTime.now().minusMinutes(1));
        when(repository.findByReference("PAY-1"))
                .thenReturn(Optional.of(payment));

        Payment result = paymentService.retryUnknownPayment(
                "PAY-1", "SYSTEM");

        assertEquals(PaymentStatus.UNKNOWN, result.getStatus());
        assertEquals(1, result.getRetryCount());
        verify(walletService, never()).releaseFunds(
                any(), any(), anyString(), anyString(), anyString());
    }

    @Test
    void shouldWaitForReconciliationAfterThirdUnknownRetry() {
        Payment payment = payment(PaymentStatus.UNKNOWN);
        payment.setRetryCount(2);
        payment.setNextRetryAt(LocalDateTime.now().minusMinutes(1));
        when(repository.findByReference("PAY-1"))
                .thenReturn(Optional.of(payment));

        Payment result = paymentService.retryUnknownPayment(
                "PAY-1", "SYSTEM");

        assertEquals(PaymentStatus.UNKNOWN, result.getStatus());
        assertEquals(3, result.getRetryCount());
        org.junit.jupiter.api.Assertions.assertNull(
                result.getNextRetryAt());
        verify(walletService, never()).releaseFunds(
                any(), any(), anyString(), anyString(), anyString());
    }

    @Test
    void shouldLeaveRetryUnchangedUntilScheduledTime() {
        Payment payment = payment(PaymentStatus.UNKNOWN);
        payment.setNextRetryAt(LocalDateTime.now().plusMinutes(5));
        when(repository.findByReference("PAY-1"))
                .thenReturn(Optional.of(payment));

        Payment result = paymentService.retryUnknownPayment(
                "PAY-1", "SYSTEM");

        assertEquals(0, result.getRetryCount());
        verify(repository, never()).recordAudit(any());
    }

    @Test
    void shouldReturnConfiguredFeeForKnownBiller() {
        assertEquals(new BigDecimal("2.50"),
                paymentService.calculateFee(
                        "ELECTROCO", new BigDecimal("10.00")));
        assertEquals(new BigDecimal("2.00"),
                paymentService.calculateFee(
                        "INTERNET", new BigDecimal("10.00")));
        assertThrows(IllegalArgumentException.class,
                () -> paymentService.calculateFee(
                        "OTHER", new BigDecimal("10.00")));
    }

    @Test
    void shouldRejectMissingReference() {
        assertThrows(IllegalArgumentException.class,
                () -> paymentService.findByReference(" "));
    }

    private Payment payment(PaymentStatus status) {
        Payment payment = new Payment();
        payment.setReference("PAY-1");
        payment.setWalletId(10L);
        payment.setAmount(new BigDecimal("100.00"));
        payment.setFee(new BigDecimal("5.00"));
        payment.setTotalAmount(new BigDecimal("105.00"));
        payment.setStatus(status);
        payment.setRetryCount(0);
        return payment;
    }
}
