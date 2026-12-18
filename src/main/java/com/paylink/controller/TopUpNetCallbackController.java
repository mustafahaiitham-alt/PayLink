package com.paylink.controller;

import com.paylink.service.PaymentOutcomeHandler;
import java.util.Map;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/callbacks/topupnet")
public class TopUpNetCallbackController {

    private final PaymentOutcomeHandler outcomeHandler;

    public TopUpNetCallbackController(
            PaymentOutcomeHandler outcomeHandler) {
        this.outcomeHandler = outcomeHandler;
    }

    @PostMapping
    public Object callback(@RequestBody Map<String, Object> body) {
        String reference = (String) body.get("paymentReference");
        String outcome = (String) body.get("outcome");
        return outcomeHandler.apply(reference, outcome, "TOPUPNET_CALLBACK");
    }
}
