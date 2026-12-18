package com.paylink.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.paylink.entity.Payment;
import com.paylink.entity.PaymentStatus;
import com.paylink.entity.Wallet;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class AquaCoRejectionIntegrationTest {

    @Autowired
    private WalletService walletService;

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void shouldReleaseHeldFundsAndPersistSmsAfterAquaCoRejects() {
        Wallet wallet = walletService.createWallet(
                System.nanoTime(), "BASIC");
        walletService.topUp(
                wallet.getId(), new BigDecimal("500.00"),
                "AQUA-TEST-TOPUP-" + wallet.getId(),
                "Integration test seed", "TEST");
        Payment payment = paymentService.initiatePayment(
                wallet.getId(),
                "AQUA-TEST-" + wallet.getId(),
                "AQUACO",
                "METER-" + wallet.getId(),
                new BigDecimal("80.00"),
                "TEST");

        Payment result = paymentService.processPayment(
                payment.getReference(), "REJECTED", "AQUACO");

        assertEquals(PaymentStatus.REFUNDED, result.getStatus());
        assertEquals(new BigDecimal("500.00"),
                walletService.getAvailableBalance(wallet.getId()));
        assertEquals(new BigDecimal("0.00"),
                walletService.getHeldBalance(wallet.getId()));
        Integer sentSmsCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM notifications "
                        + "WHERE payment_reference = ? "
                        + "AND channel = 'SMS' AND status = 'SENT'",
                Integer.class, payment.getReference());
        assertEquals(1, sentSmsCount);
    }
}
