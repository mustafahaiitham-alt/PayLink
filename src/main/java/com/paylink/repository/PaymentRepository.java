package com.paylink.repository;

import com.paylink.entity.Payment;
import com.paylink.entity.PaymentAuditLog;
import com.paylink.entity.PaymentStatus;
import com.paylink.entity.PaymentStatusHistory;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class PaymentRepository {

    private final JdbcTemplate jdbcTemplate;

    public PaymentRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<Payment> findByReference(String reference) {
        try {
            return Optional.ofNullable(jdbcTemplate.queryForObject(
                    "SELECT * FROM payments WHERE reference = ?",
                    (rs, rowNum) -> mapPayment(rs),
                    reference));
        } catch (EmptyResultDataAccessException ex) {
            return Optional.empty();
        }
    }

    public Optional<Payment> findByIdempotencyKey(Long walletId,
                                                   String idempotencyKey) {
        try {
            return Optional.ofNullable(jdbcTemplate.queryForObject(
                    "SELECT * FROM payments "
                            + "WHERE wallet_id = ? AND idempotency_key = ?",
                    (rs, rowNum) -> mapPayment(rs),
                    walletId, idempotencyKey));
        } catch (EmptyResultDataAccessException ex) {
            return Optional.empty();
        }
    }

    public List<String> findDueUnknownReferences() {
        return jdbcTemplate.query(
                "SELECT reference FROM payments "
                        + "WHERE status = 'UNKNOWN' "
                        + "AND next_retry_at <= CURRENT_TIMESTAMP "
                        + "ORDER BY next_retry_at, reference "
                        + "LIMIT 50 FOR UPDATE SKIP LOCKED",
                (rs, rowNum) -> rs.getString("reference"));
    }

    public Payment insert(Payment payment) {
        String sql = """
                INSERT INTO payments
                (reference, wallet_id, idempotency_key, biller_code,
                 bill_reference, amount, fee, total_amount, status,
                 failure_reason, retry_count, next_retry_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING id, reference, wallet_id, idempotency_key,
                          biller_code, bill_reference, amount, fee,
                          total_amount, status, failure_reason, retry_count,
                          next_retry_at, created_at, updated_at
                """;
        return jdbcTemplate.queryForObject(
                sql,
                (rs, rowNum) -> mapPayment(rs),
                payment.getReference(),
                payment.getWalletId(),
                payment.getIdempotencyKey(),
                payment.getBillerCode(),
                payment.getBillReference(),
                payment.getAmount(),
                payment.getFee(),
                payment.getTotalAmount(),
                payment.getStatus().name(),
                payment.getFailureReason(),
                payment.getRetryCount(),
                payment.getNextRetryAt() == null
                        ? null : Timestamp.valueOf(payment.getNextRetryAt()));
    }

    public void update(Payment payment) {
        jdbcTemplate.update(
                "UPDATE payments SET status = ?, failure_reason = ?, "
                        + "retry_count = ?, next_retry_at = ?, "
                        + "updated_at = CURRENT_TIMESTAMP "
                        + "WHERE reference = ?",
                payment.getStatus().name(),
                payment.getFailureReason(),
                payment.getRetryCount(),
                payment.getNextRetryAt() == null
                        ? null : Timestamp.valueOf(payment.getNextRetryAt()),
                payment.getReference());
    }

    public void recordStatus(PaymentStatusHistory history) {
        jdbcTemplate.update(
                "INSERT INTO payment_status_history "
                        + "(payment_reference, from_status, to_status, note, "
                        + "performed_by) VALUES (?, ?, ?, ?, ?)",
                history.getPaymentReference(),
                history.getFromStatus() == null
                        ? null : history.getFromStatus().name(),
                history.getToStatus().name(),
                history.getNote(),
                history.getPerformedBy());
    }

    public void recordAudit(PaymentAuditLog log) {
        jdbcTemplate.update(
                "INSERT INTO payment_audit_logs "
                        + "(payment_reference, action, details, performed_by) "
                        + "VALUES (?, ?, ?, ?)",
                log.getPaymentReference(),
                log.getAction(),
                log.getDetails(),
                log.getPerformedBy());
    }

    public List<PaymentStatusHistory> getHistory(String reference) {
        return jdbcTemplate.query(
                "SELECT * FROM payment_status_history "
                        + "WHERE payment_reference = ? "
                        + "ORDER BY created_at ASC, id ASC",
                (rs, rowNum) -> {
                    PaymentStatusHistory history = new PaymentStatusHistory();
                    history.setId(rs.getLong("id"));
                    history.setPaymentReference(
                            rs.getString("payment_reference"));
                    String fromStatus = rs.getString("from_status");
                    history.setFromStatus(fromStatus == null
                            ? null : PaymentStatus.valueOf(fromStatus));
                    history.setToStatus(PaymentStatus.valueOf(
                            rs.getString("to_status")));
                    history.setNote(rs.getString("note"));
                    history.setPerformedBy(rs.getString("performed_by"));
                    history.setCreatedAt(rs.getTimestamp("created_at")
                            .toLocalDateTime());
                    return history;
                },
                reference);
    }

    public List<PaymentAuditLog> getAuditLogs(String reference) {
        return jdbcTemplate.query(
                "SELECT * FROM payment_audit_logs "
                        + "WHERE payment_reference = ? "
                        + "ORDER BY created_at ASC, id ASC",
                (rs, rowNum) -> {
                    PaymentAuditLog log = new PaymentAuditLog();
                    log.setId(rs.getLong("id"));
                    log.setPaymentReference(
                            rs.getString("payment_reference"));
                    log.setAction(rs.getString("action"));
                    log.setDetails(rs.getString("details"));
                    log.setPerformedBy(rs.getString("performed_by"));
                    log.setCreatedAt(rs.getTimestamp("created_at")
                            .toLocalDateTime());
                    return log;
                },
                reference);
    }

    private Payment mapPayment(java.sql.ResultSet rs)
            throws java.sql.SQLException {
        Payment payment = new Payment();
        payment.setId(rs.getLong("id"));
        payment.setReference(rs.getString("reference"));
        payment.setWalletId(rs.getLong("wallet_id"));
        payment.setIdempotencyKey(rs.getString("idempotency_key"));
        payment.setBillerCode(rs.getString("biller_code"));
        payment.setBillReference(rs.getString("bill_reference"));
        payment.setAmount(rs.getBigDecimal("amount"));
        payment.setFee(rs.getBigDecimal("fee"));
        payment.setTotalAmount(rs.getBigDecimal("total_amount"));
        payment.setStatus(PaymentStatus.valueOf(rs.getString("status")));
        payment.setFailureReason(rs.getString("failure_reason"));
        payment.setRetryCount(rs.getInt("retry_count"));
        Timestamp nextRetry = rs.getTimestamp("next_retry_at");
        payment.setNextRetryAt(nextRetry == null
                ? null : nextRetry.toLocalDateTime());
        payment.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
        payment.setUpdatedAt(rs.getTimestamp("updated_at").toLocalDateTime());
        return payment;
    }
}
