package com.paylink.service;

import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;

@Component
public class BillerAdapterFactory {

    private final List<BillerAdapter> adapters;

    public BillerAdapterFactory(List<BillerAdapter> adapters) {
        this.adapters = adapters;
    }

    public BillerAdapter getAdapter(String billerCode) {
        String code = billerCode == null
                ? ""
                : billerCode.trim().toUpperCase(Locale.ROOT);
        return adapters.stream()
                .filter(adapter -> adapter.supports().equals(code))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Unsupported biller: " + code));
    }
}
