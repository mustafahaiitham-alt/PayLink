package com.paylink.service;

import java.math.BigDecimal;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class AquaCoAdapter implements BillerAdapter {

    @Override
    public String supports() {
        return "AQUACO";
    }

    @Override
    public Map<String, Object> inquire(String billReference,
                                       Map<String, Object> fields) {
        return Map.of(
                "protocol", "SOAP_XML",
                "biller", "AquaCo",
                "reference", billReference,
                "amount", fields.getOrDefault("amount", "80.00"),
                "status", "INQUIRY_OK");
    }

    @Override
    public Map<String, Object> pay(String billReference,
                                   BigDecimal amount,
                                   Map<String, Object> fields) {
        return Map.of(
                "protocol", "SOAP_XML",
                "biller", "AquaCo",
                "reference", billReference,
                "amount", amount,
                "outcome", "COMPLETED");
    }

    @Override
    public String getStatus(String billerTransactionId) {
        return "COMPLETED";
    }
}
