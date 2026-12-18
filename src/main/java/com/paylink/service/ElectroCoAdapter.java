package com.paylink.service;

import java.math.BigDecimal;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class ElectroCoAdapter implements BillerAdapter {

    @Override
    public String supports() {
        return "ELECTROCO";
    }

    @Override
    public Map<String, Object> inquire(String billReference,
                                       Map<String, Object> fields) {
        return Map.of(
                "protocol", "REST_V2",
                "biller", "ElectroCo",
                "reference", billReference,
                "amount", fields.getOrDefault("amount", "100.00"),
                "status", "INQUIRY_OK");
    }

    @Override
    public Map<String, Object> pay(String billReference,
                                   BigDecimal amount,
                                   Map<String, Object> fields) {
        return Map.of(
                "protocol", "REST_V2",
                "biller", "ElectroCo",
                "reference", billReference,
                "amount", amount,
                "outcome", "COMPLETED");
    }

    @Override
    public String getStatus(String billerTransactionId) {
        return "COMPLETED";
    }
}
