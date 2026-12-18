package com.paylink.service;

import com.paylink.entity.Payment;
import com.paylink.entity.PaymentStatus;
import java.util.Locale;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReconciliationService {

    private final JdbcTemplate jdbcTemplate;
    private final PaymentService paymentService;

    public ReconciliationService(JdbcTemplate jdbcTemplate,
                                 PaymentService paymentService) {
        this.jdbcTemplate = jdbcTemplate;
        this.paymentService = paymentService;
    }

    @Transactional
    public void reconcile(String paymentReference, String billerStatus,
                          String performedBy) {
        Payment payment =
                paymentService.findByReference(paymentReference);
        String normalized = billerStatus == null
                ? "UNKNOWN"
                : billerStatus.trim().toUpperCase(Locale.ROOT);
        boolean matched = normalized.equals(payment.getStatus().name())
                || (normalized.equals("COMPLETED")
                        && payment.getStatus() == PaymentStatus.COMPLETED)
                || (normalized.equals("FAILED")
                        && payment.getStatus() == PaymentStatus.FAILED);

        jdbcTemplate.update(
                "INSERT INTO reconciliation_records "
                        + "(payment_reference, biller_status, paylink_status, "
                        + "matched, details) VALUES (?, ?, ?, ?, ?)",
                paymentReference, normalized,
                payment.getStatus().name(), matched,
                matched ? "Statuses matched"
                        : "Biller and PayLink statuses differ");

        String payload = "{"
                + "\"paymentReference\":\"" + paymentReference + "\","
                + "\"billerStatus\":\"" + normalized + "\","
                + "\"matched\":\"" + matched + "\""
                + "}";
        publishToBroker(paymentReference, payload);
        jdbcTemplate.update(
                "INSERT INTO administrative_audit_logs "
                        + "(action, entity_type, entity_id, details, performed_by) "
                        + "VALUES (?, ?, ?, ?, ?)",
                "RECONCILIATION_RUN", "PAYMENT", paymentReference,
                "Matched=" + matched,
                performedBy);
    }

    private void publishToBroker(String paymentReference,
                                 String payload) {
        jdbcTemplate.update(
                "INSERT INTO reconciliation_messages "
                        + "(payment_reference, payload, broker_status) "
                        + "VALUES (?, ?, 'PUBLISHED')",
                paymentReference, payload);
    }
}
