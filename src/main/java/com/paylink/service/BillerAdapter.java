package com.paylink.service;

import java.math.BigDecimal;
import java.util.Map;

public interface BillerAdapter {

    String supports();

    Map<String, Object> inquire(String billReference,
                                Map<String, Object> fields);

    Map<String, Object> pay(String billReference,
                            BigDecimal amount,
                            Map<String, Object> fields);

    String getStatus(String billerTransactionId);
}
