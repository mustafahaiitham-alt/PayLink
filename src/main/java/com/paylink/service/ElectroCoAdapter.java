package com.paylink.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.HashMap;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class ElectroCoAdapter implements BillerAdapter {

    private String signingSecret = "paylink-local-electroco-v2-secret";

    @Value("${electroco.v2.signing-secret:paylink-local-electroco-v2-secret}")
    public void setSigningSecret(String signingSecret) {
        if (signingSecret == null || signingSecret.isBlank()) {
            throw new IllegalArgumentException(
                    "ElectroCo v2 signing secret is required");
        }
        this.signingSecret = signingSecret;
    }

    @Override
    public String supports() {
        return "ELECTROCO";
    }

    @Override
    public Map<String, Object> inquire(String billReference,
                                       Map<String, Object> fields) {

        String meterId = resolveMeterId(billReference, fields);
        BigDecimal amount = amount(fields.get("amount"));
        long amountPiasters = toPiasters(amount);
        Map<String, Object> response = new HashMap<>();

        response.put("protocol", "REST_JSON_V2");
        response.put("apiVersion", 2);
        response.put("biller", "ElectroCo");
        response.put("meterId", meterId);
        response.put("dueAmountPiasters", amountPiasters);
        response.put("amount", amount);
        response.put("signature",
                sign("INQUIRE", meterId, amountPiasters, ""));
        response.put("status", "INQUIRY_OK");

        return response;
    }

    @Override
    public Map<String, Object> pay(String billReference,
                                   BigDecimal amount,
                                   Map<String, Object> fields) {

        String meterId = resolveMeterId(billReference, fields);
        long amountPiasters = toPiasters(amount);
        Map<String, Object> response = new HashMap<>();

        response.put("protocol", "REST_JSON_V2");
        response.put("apiVersion", 2);
        response.put("biller", "ElectroCo");
        response.put("meterId", meterId);
        response.put("amountPiasters", amountPiasters);
        response.put("signature",
                sign("PAY", meterId, amountPiasters, billReference));
        response.put("outcome", "COMPLETED");

        return response;
    }

    @Override
    public String getStatus(String billerTransactionId) {
        return "COMPLETED";
    }

    private String resolveMeterId(String billReference,
                                  Map<String, Object> fields) {
        Object value = fields.getOrDefault("meterId",
                fields.getOrDefault("meterNumber", billReference));
        if (value == null || value.toString().isBlank()) {
            throw new IllegalArgumentException(
                    "ElectroCo meter ID is required");
        }
        return value.toString();
    }

    private BigDecimal amount(Object value) {
        return value == null
                ? new BigDecimal("100.00")
                : new BigDecimal(value.toString());
    }

    private long toPiasters(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(
                    "ElectroCo amount must not be negative");
        }
        return amount.setScale(2, RoundingMode.UNNECESSARY)
                .movePointRight(2)
                .longValueExact();
    }

    private String sign(String operation, String meterId,
                        long amountPiasters, String reference) {
        String canonicalRequest = String.join("\n",
                "v2", operation, meterId,
                Long.toString(amountPiasters), reference);
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(
                    signingSecret.getBytes(StandardCharsets.UTF_8),
                    "HmacSHA256"));
            return HexFormat.of().formatHex(
                    mac.doFinal(canonicalRequest.getBytes(
                            StandardCharsets.UTF_8)));
        } catch (java.security.GeneralSecurityException exception) {
            throw new IllegalStateException(
                    "Could not sign ElectroCo v2 request", exception);
        }
    }
}
