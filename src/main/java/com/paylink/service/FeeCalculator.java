package com.paylink.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Locale;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class FeeCalculator {

    private final JdbcTemplate jdbcTemplate;

    public FeeCalculator(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public BigDecimal calculateFee(String billerCode, BigDecimal amount) {
        if (billerCode == null || billerCode.isBlank()) {
            throw new IllegalArgumentException("Biller code is required");
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Amount is invalid");
        }

        String code = billerCode.trim().toUpperCase(Locale.ROOT);
        try {
            return jdbcTemplate.queryForObject(
                    "SELECT * FROM fee_configurations WHERE biller_code = ?",
                    (rs, rowNum) -> {
                        Timestamp start = rs.getTimestamp("promotion_start");
                        Timestamp end = rs.getTimestamp("promotion_end");
                        LocalDateTime now = LocalDateTime.now();
                        if (start != null && end != null
                                && !now.isBefore(start.toLocalDateTime())
                                && !now.isAfter(end.toLocalDateTime())) {
                            return BigDecimal.ZERO;
                        }

                        String feeType = rs.getString("fee_type");
                        if ("FIXED".equals(feeType)) {
                            return rs.getBigDecimal("fixed_amount")
                                    .setScale(2, RoundingMode.HALF_UP);
                        }
                        if ("PERCENTAGE".equals(feeType)) {
                            BigDecimal fee = amount.multiply(
                                    rs.getBigDecimal("percentage"));
                            BigDecimal minimum =
                                    rs.getBigDecimal("minimum_amount");
                            return fee.compareTo(minimum) < 0
                                    ? minimum.setScale(
                                            2, RoundingMode.HALF_UP)
                                    : fee.setScale(
                                            2, RoundingMode.HALF_UP);
                        }
                        if ("TIERED".equals(feeType)) {
                            BigDecimal threshold =
                                    rs.getBigDecimal("threshold_amount");
                            if (amount.compareTo(threshold) <= 0) {
                                return rs.getBigDecimal(
                                        "below_threshold_fee");
                            }
                            return rs.getBigDecimal("above_threshold_fee");
                        }
                        throw new IllegalArgumentException(
                                "Unsupported fee configuration");
                    },
                    code);
        } catch (EmptyResultDataAccessException ex) {
            return calculateBuiltInFallback(code, amount);
        }
    }

    private BigDecimal calculateBuiltInFallback(String code,
                                                BigDecimal amount) {
        return switch (code) {
            case "ELECTROCO", "AQUACO" ->
                    new BigDecimal("2.50");
            case "TOPUPNET" -> {
                BigDecimal fee = amount.multiply(
                        new BigDecimal("0.015"));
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

    public void updateFee(String billerCode, BigDecimal fixedAmount,
                          BigDecimal percentage, BigDecimal minimumAmount,
                          String performedBy) {
        if (billerCode == null || billerCode.isBlank()) {
            throw new IllegalArgumentException("Biller code is required");
        }
        String code = billerCode.trim().toUpperCase(Locale.ROOT);
        int updated = jdbcTemplate.update(
                "UPDATE fee_configurations SET fixed_amount = ?, "
                        + "percentage = ?, minimum_amount = ?, "
                        + "updated_at = CURRENT_TIMESTAMP "
                        + "WHERE biller_code = ?",
                fixedAmount, percentage, minimumAmount, code);
        if (updated == 0) {
            throw new IllegalArgumentException(
                    "Fee configuration not found: " + code);
        }
        recordAdminAudit("UPDATE_FEE", "FEE_CONFIGURATION", code,
                "Fee updated for " + code, performedBy);
    }

    public void setPromotion(String billerCode, LocalDateTime start,
                             LocalDateTime end, String performedBy) {
        if (start == null || end == null || !end.isAfter(start)) {
            throw new IllegalArgumentException(
                    "Promotion start and end are invalid");
        }
        String code = billerCode.trim().toUpperCase(Locale.ROOT);
        int updated = jdbcTemplate.update(
                "UPDATE fee_configurations "
                        + "SET promotion_start = ?, promotion_end = ?, "
                        + "updated_at = CURRENT_TIMESTAMP "
                        + "WHERE biller_code = ?",
                Timestamp.valueOf(start), Timestamp.valueOf(end), code);
        if (updated == 0) {
            throw new IllegalArgumentException(
                    "Fee configuration not found: " + code);
        }
        recordAdminAudit("UPDATE_PROMOTION", "FEE_CONFIGURATION", code,
                "Promotion updated", performedBy);
    }

    private void recordAdminAudit(String action, String entityType,
                                  String entityId, String details,
                                  String performedBy) {
        jdbcTemplate.update(
                "INSERT INTO administrative_audit_logs "
                        + "(action, entity_type, entity_id, details, "
                        + "performed_by) VALUES (?, ?, ?, ?, ?)",
                action, entityType, entityId, details, performedBy);
    }
}
