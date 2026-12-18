package com.paylink.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.paylink.dto.DemoCustomerAccount;
import com.paylink.dto.PaymentRequest;
import com.paylink.entity.Payment;
import com.paylink.entity.PaymentStatus;
import com.paylink.service.DemoCustomerAccountService;
import com.paylink.service.DemoCustomerSessionService;
import com.paylink.service.PaymentService;
import com.paylink.service.WalletService;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest
@Transactional
class DemoCustomerAccountIntegrationTest {

    @Autowired
    private DemoCustomerAccountService accountService;

    @Autowired
    private DemoCustomerSessionService sessionService;

    @Autowired
    private WalletService walletService;

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private PaymentController paymentController;

    private String suffix;

    @BeforeEach
    void setUp() {
        suffix = UUID.randomUUID().toString();
    }

    @Test
    void customerSessionOnlyAllowsAccessToItsOwnWallet() {
        DemoCustomerAccount first = accountService.register(
                "Customer One " + suffix);
        DemoCustomerAccount second = accountService.register(
                "Customer Two " + suffix);
        assertNotEquals(first.walletId(), second.walletId());
        assertEquals(first.walletId(),
                accountService.getOrCreateWallet(first.id()).getId());
        assertEquals(second.walletId(),
                accountService.getOrCreateWallet(second.id()).getId());

        walletService.topUp(first.walletId(), new BigDecimal("25.00"),
                "TEST-" + suffix + "-1", "Test funding", "TEST");
        walletService.topUp(second.walletId(), new BigDecimal("75.00"),
                "TEST-" + suffix + "-2", "Test funding", "TEST");

        MockHttpSession session = new MockHttpSession();
        sessionService.select(first.id(), session);
        assertEquals(first.id(), sessionService.current(session).id());
        sessionService.requireWalletOwner(first.walletId(), session);

        ResponseStatusException walletException = assertThrows(
                ResponseStatusException.class,
                () -> sessionService.requireWalletOwner(
                        second.walletId(), session));
        assertEquals(HttpStatus.FORBIDDEN, walletException.getStatusCode());

        ResponseStatusException missingSession = assertThrows(
                ResponseStatusException.class,
                () -> sessionService.current(new MockHttpSession()));
        assertEquals(HttpStatus.UNAUTHORIZED,
                missingSession.getStatusCode());
        assertEquals(new BigDecimal("25.00"),
                walletService.getAvailableBalance(first.walletId()));
        assertEquals(new BigDecimal("75.00"),
                walletService.getAvailableBalance(second.walletId()));
    }

    @Test
    void customerSessionCannotAccessAnotherCustomersPayment() {
        DemoCustomerAccount first = accountService.register(
                "Payment Customer " + suffix);
        DemoCustomerAccount second = accountService.register(
                "Other Customer " + suffix);
        walletService.topUp(second.walletId(), new BigDecimal("200.00"),
                "PAYMENT-TEST-" + suffix, "Test funding", "TEST");
        var payment = paymentService.initiatePayment(
                second.walletId(),
                "IDEMPOTENCY-" + suffix,
                "ELECTROCO",
                "METER-" + suffix,
                new BigDecimal("100.00"),
                "TEST");
        MockHttpSession session = new MockHttpSession();
        sessionService.select(first.id(), session);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> sessionService.requirePaymentOwner(
                        payment.getReference(), session));
        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        assertNotEquals(first.walletId(), payment.getWalletId());
    }

    @Test
    void selectedCustomerCanCreateBillPaymentAndHoldItsFunds() {
        DemoCustomerAccount customer = accountService.register(
                "Bill Payment Customer " + suffix);
        walletService.topUp(customer.walletId(), new BigDecimal("500.00"),
                "PAYMENT-FUND-" + suffix, "Payment test funding", "TEST");
        MockHttpSession session = new MockHttpSession();
        sessionService.select(customer.id(), session);

        PaymentRequest request = new PaymentRequest();
        request.setWalletId(customer.walletId());
        request.setIdempotencyKey("PAYMENT-TEST-" + suffix);
        request.setBillerCode("AQUACO");
        request.setBillReference("BILL-" + suffix);
        request.setAmount(new BigDecimal("100.00"));

        Payment payment = paymentController.create(request, session);

        assertEquals(PaymentStatus.FUNDS_HELD, payment.getStatus());
        assertEquals(new BigDecimal("397.50"),
                walletService.getAvailableBalance(customer.walletId()));
        assertEquals(new BigDecimal("102.50"),
                walletService.getHeldBalance(customer.walletId()));
    }
}
