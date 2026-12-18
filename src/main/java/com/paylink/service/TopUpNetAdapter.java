package com.paylink.service;

import java.math.BigDecimal;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class TopUpNetAdapter implements BillerAdapter {

    @Override
    public String supports() {
        return "TOPUPNET";
    }

    @Override
    public Map<String, Object> inquire(String billReference,
                                       Map<String, Object> fields) {
        return Map.of(
                "protocol", "REST_JSON",
                "biller", "TopUpNet",
                "reference", billReference,
                "amount", fields.getOrDefault("amount", "50.00"),
                "status", "INQUIRY_OK");
    }

    @Override
    public Map<String, Object> pay(String billReference,
                                   BigDecimal amount,
                                   Map<String, Object> fields) {
        return Map.of(
                "protocol", "REST_JSON",
                "biller", "TopUpNet",
                "reference", billReference,
                "amount", amount,
                "outcome", "ACCEPTED");
    }

    @Override
    public String getStatus(String billerTransactionId) {
        return "UNKNOWN";
    }
}
