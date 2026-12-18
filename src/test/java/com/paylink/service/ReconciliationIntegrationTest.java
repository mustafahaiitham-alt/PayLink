package com.paylink.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.paylink.entity.Payment;
import com.paylink.entity.Wallet;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class ReconciliationIntegrationTest {

    @Autowired
    private WalletService walletService;

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private ReconciliationService reconciliationService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void shouldFlagSettlementMismatchAndQueueReconciliationEvent() {
        Wallet wallet = walletService.createWallet(
                System.nanoTime(), "BASIC");
        walletService.topUp(
                wallet.getId(), new BigDecimal("500.00"),
                "RECON-SEED-" + wallet.getId(),
                "Reconciliation test seed", "TEST");
        Payment payment = paymentService.initiatePayment(
                wallet.getId(),
                "RECON-PAY-" + wallet.getId(),
                "ELECTROCO",
                "METER-" + wallet.getId(),
                new BigDecimal("100.00"),
                "TEST");

        int processed = reconciliationService.reconcileSettlementCsv(
                "paymentReference,billerStatus\n"
                        + payment.getReference() + ",COMPLETED",
                "TEST");

        List<Map<String, Object>> report =
                reconciliationService.getReport();
        Boolean matched = jdbcTemplate.queryForObject(
                "SELECT matched FROM reconciliation_records "
                        + "WHERE payment_reference = ?",
                Boolean.class, payment.getReference());
        Integer queued = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM event_outbox "
                        + "WHERE event_type = 'RECONCILIATION' "
                        + "AND published_at IS NULL",
                Integer.class);

        assertEquals(1, processed);
        assertFalse(matched);
        assertEquals(1, report.size());
        assertEquals(1, queued);
    }
}
