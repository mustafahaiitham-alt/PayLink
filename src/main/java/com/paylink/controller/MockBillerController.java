package com.paylink.controller;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/mock")
public class MockBillerController {

    @GetMapping("/{biller}/inquire")
    public Map<String, Object> inquire(@PathVariable String biller) {
        return Map.of(
                "biller", biller,
                "status", "INQUIRY_OK",
                "amount", "100.00");
    }

    @PostMapping("/electroco/pay")
    public Map<String, Object> electroPay(
            @RequestBody Map<String, Object> body) {
        return mockOutcome("ELECTROCO", body);
    }

    @PostMapping("/aquaco/pay")
    public Map<String, Object> aquaPay(
            @RequestBody Map<String, Object> body) {
        return mockOutcome("AQUACO", body);
    }

    @PostMapping("/topupnet/pay")
    public Map<String, Object> topUpPay(
            @RequestBody Map<String, Object> body) {
        Map<String, Object> result = mockOutcome("TOPUPNET", body);
        result.put("callbackRequired", true);
        return result;
    }

    private Map<String, Object> mockOutcome(
            String biller, Map<String, Object> body) {
        String scenario = String.valueOf(
                body.getOrDefault("scenario", "success"));
        String outcome = switch (scenario) {
            case "failed" -> "FAILED";
            case "delay", "unknown" -> "UNKNOWN";
            default -> "COMPLETED";
        };
        return new java.util.LinkedHashMap<>(Map.of(
                "biller", biller,
                "scenario", scenario,
                "outcome", outcome,
                "reference", String.valueOf(
                        body.getOrDefault("reference", "MOCK-REF"))));
    }
}
