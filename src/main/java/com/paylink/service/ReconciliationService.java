package com.paylink.service;

import com.paylink.entity.Payment;
import com.paylink.entity.PaymentStatus;
import java.util.List;
import java.util.Locale;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReconciliationService {

    private final JdbcTemplate jdbcTemplate;
    private final PaymentService paymentService;
    private final EventOutboxService outboxService;

    public ReconciliationService(JdbcTemplate jdbcTemplate,
                                 PaymentService paymentService,
                                 EventOutboxService outboxService) {
        this.jdbcTemplate = jdbcTemplate;
        this.paymentService = paymentService;
        this.outboxService = outboxService;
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

    @Transactional
    public int reconcileSettlementCsv(String csv, String performedBy) {
        if (csv == null || csv.isBlank()) {
            throw new IllegalArgumentException(
                    "Settlement CSV is required");
        }
        String[] lines = csv.split("\\R");
        if (lines.length < 2
                || !"paymentReference,billerStatus".equalsIgnoreCase(
                        lines[0].trim())) {
            throw new IllegalArgumentException(
                    "Settlement CSV header must be "
                            + "paymentReference,billerStatus");
        }

        int processed = 0;
        for (int index = 1; index < lines.length; index++) {
            String line = lines[index].trim();
            if (line.isEmpty()) {
                continue;
            }
            String[] columns = line.split(",", -1);
            if (columns.length != 2
                    || columns[0].isBlank()
                    || columns[1].isBlank()) {
                throw new IllegalArgumentException(
                        "Invalid settlement CSV row " + (index + 1));
            }
            reconcile(columns[0].trim(), columns[1].trim(), performedBy);
            processed++;
        }
        return processed;
    }

    public List<java.util.Map<String, Object>> getReport() {
        return jdbcTemplate.queryForList(
                "SELECT payment_reference, biller_status, paylink_status, "
                        + "matched, details, reconciled_at "
                        + "FROM reconciliation_records "
                        + "ORDER BY reconciled_at DESC, id DESC");
    }

    private void publishToBroker(String paymentReference,
                                 String payload) {
        Long messageId = jdbcTemplate.queryForObject(
                "INSERT INTO reconciliation_messages "
                        + "(payment_reference, payload, broker_status) "
                        + "VALUES (?, ?, 'QUEUED') RETURNING id",
                Long.class,
                paymentReference, payload);
        if (messageId == null) {
            throw new IllegalStateException(
                    "Reconciliation event was not persisted");
        }
        outboxService.enqueue("RECONCILIATION", messageId);
    }
}
