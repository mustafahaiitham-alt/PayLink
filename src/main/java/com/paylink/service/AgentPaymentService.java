package com.paylink.service;

import com.paylink.dto.PaymentRequest;
import com.paylink.entity.Payment;
import java.math.BigDecimal;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AgentPaymentService {

    private final JdbcTemplate jdbcTemplate;
    private final PaymentService paymentService;
    private final WalletService walletService;

    public AgentPaymentService(JdbcTemplate jdbcTemplate,
                               PaymentService paymentService,
                               WalletService walletService) {
        this.jdbcTemplate = jdbcTemplate;
        this.paymentService = paymentService;
        this.walletService = walletService;
    }

    @Transactional
    public Payment payOnBehalf(Long agentWalletId,
                               PaymentRequest request,
                               String performedBy) {
        validateAgent(agentWalletId);
        Payment payment = paymentService.createPayment(
                request, "AGENT:" + performedBy);
        jdbcTemplate.update(
                "INSERT INTO agent_payment_links "
                        + "(payment_reference, agent_wallet_id) "
                        + "VALUES (?, ?) "
                        + "ON CONFLICT (payment_reference) DO NOTHING",
                payment.getReference(), agentWalletId);
        recordAdminAudit("AGENT_PAYMENT_CREATED",
                "PAYMENT", payment.getReference(),
                "Agent " + agentWalletId
                        + " paid on behalf of wallet "
                        + request.getWalletId(),
                performedBy);
        return payment;
    }

    @Transactional
    public void creditCommission(String paymentReference,
                                 Long agentWalletId,
                                 String performedBy) {
        Payment payment = paymentService.findByReference(paymentReference);
        if (payment.getStatus().name().equals("COMPLETED")) {
            BigDecimal commission =
                    payment.getFee().multiply(new BigDecimal("0.40"))
                            .setScale(2, java.math.RoundingMode.HALF_UP);
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM agent_commissions "
                            + "WHERE payment_reference = ? "
                            + "AND agent_wallet_id = ?",
                    Integer.class, paymentReference, agentWalletId);
            if (count != null && count > 0) {
                return;
            }
            walletService.topUp(
                    agentWalletId, commission,
                    "AGENT-COMMISSION-" + paymentReference,
                    "40% commission for payment " + paymentReference,
                    performedBy);
            jdbcTemplate.update(
                    "INSERT INTO agent_commissions "
                            + "(payment_reference, agent_wallet_id, "
                            + "customer_wallet_id, service_fee, "
                            + "commission_amount) VALUES (?, ?, ?, ?, ?)",
                    paymentReference, agentWalletId,
                    payment.getWalletId(), payment.getFee(), commission);
            recordAdminAudit("AGENT_COMMISSION_CREDITED",
                    "PAYMENT", paymentReference,
                    "Commission " + commission,
                    performedBy);
        }
    }

    private void validateAgent(Long agentWalletId) {
        if (agentWalletId == null) {
            throw new IllegalArgumentException("Agent wallet is required");
        }
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM wallets "
                        + "WHERE id = ? AND account_type = 'AGENT' "
                        + "AND status = 'ACTIVE'",
                Integer.class, agentWalletId);
        if (count == null || count == 0) {
            throw new IllegalStateException(
                    "Agent wallet is invalid or inactive");
        }
    }

    private void recordAdminAudit(String action, String entityType,
                                  String entityId, String details,
                                  String performedBy) {
        jdbcTemplate.update(
                "INSERT INTO administrative_audit_logs "
                        + "(action, entity_type, entity_id, details, performed_by) "
                        + "VALUES (?, ?, ?, ?, ?)",
                action, entityType, entityId, details, performedBy);
    }
}
