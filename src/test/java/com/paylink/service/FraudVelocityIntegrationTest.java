package com.paylink.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.paylink.entity.Wallet;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class FraudVelocityIntegrationTest {

    @Autowired
    private WalletService walletService;

    @Autowired
    private FraudSecurityService fraudSecurityService;

    @Test
    void shouldPersistTenMinuteBlockAfterSixthAttempt() {
        Wallet wallet = walletService.createWallet(
                System.nanoTime(), "BASIC");

        for (int attempt = 1; attempt <= 5; attempt++) {
            fraudSecurityService.checkAndRecordPayment(
                    wallet.getId(), "VELOCITY-" + attempt);
        }

        assertThrows(IllegalStateException.class,
                () -> fraudSecurityService.checkAndRecordPayment(
                        wallet.getId(), "VELOCITY-6"));

        assertTrue(fraudSecurityService.isBlocked(wallet.getId()));
        assertThrows(IllegalStateException.class,
                () -> fraudSecurityService.checkAndRecordPayment(
                        wallet.getId(), "VELOCITY-7"));
    }
}
