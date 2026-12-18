package com.paylink.service;

import com.paylink.dto.PaymentRequest;
import com.paylink.entity.Payment;
import com.paylink.entity.PaymentAuditLog;
import com.paylink.entity.PaymentStatus;
import com.paylink.entity.PaymentStatusHistory;
import com.paylink.repository.PaymentRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.Locale;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentService {

    private final PaymentRepository repository;
    private final WalletService walletService;
    private final FeeCalculator feeCalculator;
    private final FraudSecurityService fraudSecurityService;
    private final JdbcTemplate jdbcTemplate;
    private final NotificationService notificationService;

    public PaymentService(PaymentRepository repository,
                          WalletService walletService,
                          FeeCalculator feeCalculator,
                          FraudSecurityService fraudSecurityService,
                          JdbcTemplate jdbcTemplate,
                          NotificationService notificationService) {
        this.repository = repository;
        this.walletService = walletService;
        this.feeCalculator = feeCalculator;
        this.fraudSecurityService = fraudSecurityService;
        this.jdbcTemplate = jdbcTemplate;
        this.notificationService = notificationService;
    }

    @Transactional
    public Payment createPayment(PaymentRequest request, String performedBy) {
        return initiatePayment(
                request.getWalletId(),
                request.getIdempotencyKey(),
                request.getBillerCode(),
                request.getBillReference(),
                request.getAmount(),
                performedBy);
    }

    @Transactional
    public Payment initiatePayment(Long walletId, String idempotencyKey,
                                   String billerCode, String billReference,
                                   BigDecimal amount, String performedBy) {
        validateRequired(walletId, idempotencyKey, billerCode,
                billReference, amount, performedBy);
        if (amount.compareTo(new BigDecimal("5")) < 0
                || amount.compareTo(new BigDecimal("10000")) > 0) {
            throw new IllegalArgumentException(
                    "Payment amount must be between 5 and 10000");
        }

        java.util.Optional<Payment> existing =
                repository.findByIdempotencyKey(walletId, idempotencyKey);
        if (existing.isPresent()) {
            return existing.get();
        }

        String reference = "PAY-" + UUID.randomUUID()
                .toString().replace("-", "").substring(0, 20)
                .toUpperCase(Locale.ROOT);
        fraudSecurityService.checkAndRecordPayment(walletId, reference);
        BigDecimal fee = feeCalculator.calculateFee(billerCode, amount);
        BigDecimal total = amount.add(fee).setScale(2, RoundingMode.HALF_UP);

        Payment payment = new Payment();
        payment.setReference(reference);
        payment.setWalletId(walletId);
        payment.setIdempotencyKey(idempotencyKey);
        payment.setBillerCode(
                billerCode.trim().toUpperCase(Locale.ROOT));
        payment.setBillReference(billReference);
        payment.setAmount(amount.setScale(2, RoundingMode.HALF_UP));
        payment.setFee(fee);
        payment.setTotalAmount(total);
        payment.setStatus(PaymentStatus.INITIATED);
        payment.setRetryCount(0);

        try {
            payment = repository.insert(payment);
        } catch (DuplicateKeyException ex) {
            return repository.findByIdempotencyKey(
                    walletId, idempotencyKey).orElseThrow();
        }

        recordStatus(payment, null, PaymentStatus.INITIATED,
                "Payment initiated", performedBy);
        recordAudit(payment, "PAYMENT_INITIATED",
                "Initiated payment with total " + total, performedBy);

        transitionStatus(payment, PaymentStatus.FUNDS_HELD,
                "Funds held for payment", performedBy);
        walletService.holdFunds(
                walletId, total, reference,
                "Hold for bill payment", performedBy);
        return payment;
    }

    public Payment initiatePayment(Long walletId, String idempotencyKey,
                                   String billerCode, String billReference,
                                   BigDecimal amount) {
        return initiatePayment(walletId, idempotencyKey, billerCode,
                billReference, amount, "SYSTEM");
    }

    public BigDecimal calculateFee(String billerCode, BigDecimal amount) {
        if (billerCode == null) {
            throw new IllegalArgumentException("Biller code is required");
        }
        String code = billerCode.trim().toUpperCase(Locale.ROOT);
        return switch (code) {
            case "ELECTROCO", "AQUACO" ->
                    new BigDecimal("2.50");
            case "TOPUPNET" -> {
                BigDecimal fee = amount.multiply(new BigDecimal("0.015"));
                yield fee.compareTo(new BigDecimal("1.00")) < 0
                        ? new BigDecimal("1.00")
                        : fee.setScale(2, RoundingMode.HALF_UP);
            }
            case "INTERNET", "ISP" ->
                    amount.compareTo(new BigDecimal("200")) <= 0
                            ? new BigDecimal("2.00")
                            : new BigDecimal("4.00");
            default -> throw new IllegalArgumentException(
                    "Unsupported biller: " + code);
        };
    }

    @Transactional
    public Payment processPayment(String reference, String outcome,
                                  String performedBy) {
        Payment payment = getRequiredPayment(reference);
        if (payment.getStatus() == PaymentStatus.COMPLETED
                || payment.getStatus() == PaymentStatus.REFUNDED) {
            recordAudit(payment, "DUPLICATE_CALLBACK",
                    "Duplicate callback ignored", performedBy);
            return payment;
        }

        if (payment.getStatus() == PaymentStatus.INITIATED
                || payment.getStatus() == PaymentStatus.FUNDS_HELD) {
            transitionStatus(payment, PaymentStatus.SENT_TO_BILLER,
                    "Payment sent to biller", performedBy);
        }

        String normalized = outcome == null ? "UNKNOWN"
                : outcome.trim().toUpperCase(Locale.ROOT);
        if (normalized.equals("ACCEPTED")) {
            return repository.findByReference(reference).orElse(payment);
        }
        if (normalized.equals("SUCCESS") || normalized.equals("COMPLETED")) {
            transitionStatus(payment, PaymentStatus.COMPLETED,
                    "Biller confirmed payment", performedBy);
            walletService.commitFunds(
                    payment.getWalletId(), payment.getTotalAmount(),
                    payment.getReference(), "Commit successful payment",
                    performedBy);
            recordAudit(payment, "PAYMENT_COMPLETED",
                    "Payment completed", performedBy);
            creditAgentCommissionIfLinked(payment, performedBy);
            notificationService.processPaymentEvent(
                    payment.getReference(), "COMPLETED", "SYSTEM");
        } else if (normalized.equals("FAILED")
                || normalized.equals("REJECTED")) {
            transitionStatus(payment, PaymentStatus.FAILED,
                    "Biller rejected payment", performedBy);
            refundFailedPayment(reference, performedBy);
        } else {
            markUnknown(reference, "Biller response timed out", performedBy);
        }
        return repository.findByReference(reference).orElse(payment);
    }

    public Payment processPayment(String reference, String outcome) {
        return processPayment(reference, outcome, "SYSTEM");
    }

    @Transactional
    public Payment markUnknown(String reference, String reason,
                               String performedBy) {
        Payment payment = getRequiredPayment(reference);
        if (payment.getStatus() == PaymentStatus.UNKNOWN
                || payment.getStatus() == PaymentStatus.COMPLETED
                || payment.getStatus() == PaymentStatus.REFUNDED) {
            recordAudit(payment, "DUPLICATE_CALLBACK",
                    "Unknown callback ignored", performedBy);
            return payment;
        }
        transitionStatus(payment, PaymentStatus.UNKNOWN,
                reason, performedBy);
        payment.setFailureReason(reason);
        payment.setNextRetryAt(LocalDateTime.now().plusMinutes(1));
        repository.update(payment);
        recordAudit(payment, "PAYMENT_UNKNOWN",
                "Payment marked unknown; retry scheduled",
                performedBy);
        return payment;
    }

    @Transactional
    public Payment retryUnknownPayment(String reference,
                                       String performedBy) {
        Payment payment = getRequiredPayment(reference);
        if (payment.getStatus() != PaymentStatus.UNKNOWN) {
            return payment;
        }
        if (payment.getNextRetryAt() != null
                && payment.getNextRetryAt().isAfter(LocalDateTime.now())) {
            return payment;
        }

        int retries = payment.getRetryCount() + 1;
        payment.setRetryCount(retries);
        if (retries < 3) {
            transitionStatus(payment, PaymentStatus.SENT_TO_BILLER,
                    "Unknown payment retry " + retries, performedBy);
            transitionStatus(payment, PaymentStatus.UNKNOWN,
                    "Biller result still unknown", performedBy);
            int[] schedule = {5, 15};
            payment.setNextRetryAt(LocalDateTime.now()
                    .plusMinutes(schedule[retries - 1]));
        } else {
            transitionStatus(payment, PaymentStatus.SENT_TO_BILLER,
                    "Unknown payment reconciliation retry " + retries,
                    performedBy);
            transitionStatus(payment, PaymentStatus.UNKNOWN,
                    "Waiting for reconciliation", performedBy);
            payment.setNextRetryAt(null);
        }
        repository.update(payment);
        recordAudit(payment, "UNKNOWN_PAYMENT_RETRY",
                "Unknown payment retry count " + retries, performedBy);
        return payment;
    }

    @Transactional
    public Payment refundFailedPayment(String reference,
                                       String performedBy) {
        Payment payment = getRequiredPayment(reference);
        if (payment.getStatus() != PaymentStatus.FAILED) {
            throw new IllegalStateException(
                    "Only failed payments can be refunded");
        }
        transitionStatus(payment, PaymentStatus.REFUNDED,
                "Held funds released after failed payment",
                performedBy);
        walletService.releaseFunds(
                payment.getWalletId(), payment.getTotalAmount(),
                payment.getReference(),
                "Refund failed bill payment", performedBy);
        recordAudit(payment, "PAYMENT_REFUNDED",
                "Failed payment refunded", performedBy);
        notificationService.processPaymentEvent(
                payment.getReference(), "FAILED", "SYSTEM");
        return payment;
    }

    public Payment findByReference(String reference) {
        return getRequiredPayment(reference);
    }

    public Payment searchByReference(String reference) {
        return findByReference(reference);
    }

    public java.util.Optional<Payment> findByIdempotencyKey(
            Long walletId, String idempotencyKey) {
        return repository.findByIdempotencyKey(walletId, idempotencyKey);
    }

    public List<PaymentStatusHistory> getPaymentHistory(String reference) {
        getRequiredPayment(reference);
        return repository.getHistory(reference);
    }

    public List<PaymentStatusHistory> getHistory(String reference) {
        return getPaymentHistory(reference);
    }

    public List<PaymentAuditLog> getPaymentAuditLogs(String reference) {
        getRequiredPayment(reference);
        return repository.getAuditLogs(reference);
    }

    public Payment transitionStatus(Payment payment,
                                    PaymentStatus nextStatus,
                                    String note, String performedBy) {
        PaymentStatus current = payment.getStatus();
        if (!current.canTransitionTo(nextStatus)) {
            throw new IllegalStateException(
                    "Invalid payment transition: " + current
                            + " -> " + nextStatus);
        }
        recordStatus(payment, current, nextStatus, note, performedBy);
        recordAudit(payment, "STATUS_CHANGED",
                current + " -> " + nextStatus + ": " + note,
                performedBy);
        payment.setStatus(nextStatus);
        repository.update(payment);
        return payment;
    }

    private void creditAgentCommissionIfLinked(Payment payment,
                                               String performedBy) {
        List<Long> agentWalletIds = jdbcTemplate.query(
                "SELECT agent_wallet_id FROM agent_payment_links "
                        + "WHERE payment_reference = ?",
                (rs, rowNum) -> rs.getLong("agent_wallet_id"),
                payment.getReference());
        if (agentWalletIds.isEmpty()) {
            return;
        }
        Long agentWalletId = agentWalletIds.get(0);
        Integer commissionCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM agent_commissions "
                        + "WHERE payment_reference = ? "
                        + "AND agent_wallet_id = ?",
                Integer.class,
                payment.getReference(), agentWalletId);
        if (commissionCount != null && commissionCount > 0) {
            return;
        }

        BigDecimal commission = payment.getFee()
                .multiply(new BigDecimal("0.40"))
                .setScale(2, RoundingMode.HALF_UP);
        walletService.topUp(
                agentWalletId, commission,
                "AGENT-COMMISSION-" + payment.getReference(),
                "40% commission for payment " + payment.getReference(),
                performedBy);
        jdbcTemplate.update(
                "INSERT INTO agent_commissions "
                        + "(payment_reference, agent_wallet_id, "
                        + "customer_wallet_id, service_fee, "
                        + "commission_amount) VALUES (?, ?, ?, ?, ?)",
                payment.getReference(), agentWalletId,
                payment.getWalletId(), payment.getFee(), commission);
        recordAudit(payment, "AGENT_COMMISSION_CREDITED",
                "Agent commission " + commission,
                performedBy);
    }

    private Payment getRequiredPayment(String reference) {
        if (reference == null || reference.isBlank()) {
            throw new IllegalArgumentException("Payment reference is required");
        }
        return repository.findByReference(reference)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Payment not found: " + reference));
    }

    private void recordStatus(Payment payment, PaymentStatus from,
                              PaymentStatus to, String note,
                              String performedBy) {
        PaymentStatusHistory history = new PaymentStatusHistory();
        history.setPaymentReference(payment.getReference());
        history.setFromStatus(from);
        history.setToStatus(to);
        history.setNote(note);
        history.setPerformedBy(performedBy);
        repository.recordStatus(history);
    }

    private void recordAudit(Payment payment, String action,
                             String details, String performedBy) {
        PaymentAuditLog log = new PaymentAuditLog();
        log.setPaymentReference(payment.getReference());
        log.setAction(action);
        log.setDetails(details);
        log.setPerformedBy(performedBy);
        repository.recordAudit(log);
    }

    private void validateRequired(Long walletId, String idempotencyKey,
                                  String billerCode, String billReference,
                                  BigDecimal amount, String performedBy) {
        if (walletId == null) {
            throw new IllegalArgumentException("Wallet ID is required");
        }
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new IllegalArgumentException("Idempotency key is required");
        }
        if (billerCode == null || billerCode.isBlank()) {
            throw new IllegalArgumentException("Biller code is required");
        }
        if (billReference == null || billReference.isBlank()) {
            throw new IllegalArgumentException("Bill reference is required");
        }
        if (amount == null) {
            throw new IllegalArgumentException("Amount is required");
        }
        if (performedBy == null || performedBy.isBlank()) {
            throw new IllegalArgumentException("Performed by is required");
        }
    }
}
