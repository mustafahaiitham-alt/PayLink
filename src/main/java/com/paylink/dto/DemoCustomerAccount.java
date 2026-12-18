package com.paylink.dto;

public record DemoCustomerAccount(
        Long id,
        String displayName,
        Long walletId,
        String accountType) {
}
