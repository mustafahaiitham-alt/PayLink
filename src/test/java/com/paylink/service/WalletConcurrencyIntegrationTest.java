package com.paylink.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import com.paylink.entity.Wallet;
import java.math.BigDecimal;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class WalletConcurrencyIntegrationTest {

    @Autowired
    private WalletService walletService;

    @Test
    void concurrentHoldsMustNotOverspendWallet() throws Exception {
        Wallet wallet = walletService.createWallet(
                System.nanoTime(), "BASIC");
        walletService.topUp(
                wallet.getId(), new BigDecimal("300.00"),
                "CONCURRENT-SEED-" + wallet.getId(),
                "Concurrency test seed", "TEST");

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<Boolean> first = executor.submit(() -> tryHold(
                    wallet.getId(), "CONCURRENT-A-" + wallet.getId(),
                    ready, start));
            Future<Boolean> second = executor.submit(() -> tryHold(
                    wallet.getId(), "CONCURRENT-B-" + wallet.getId(),
                    ready, start));

            ready.await();
            start.countDown();
            boolean firstSucceeded = first.get();
            boolean secondSucceeded = second.get();

            assertNotEquals(firstSucceeded, secondSucceeded);
            assertEquals(new BigDecimal("100.00"),
                    walletService.getAvailableBalance(wallet.getId()));
            assertEquals(new BigDecimal("200.00"),
                    walletService.getHeldBalance(wallet.getId()));
        } finally {
            executor.shutdownNow();
        }
    }

    private boolean tryHold(Long walletId, String reference,
                            CountDownLatch ready, CountDownLatch start) {
        ready.countDown();
        try {
            start.await();
            walletService.holdFunds(
                    walletId, new BigDecimal("200.00"),
                    reference, "Concurrent payment", "TEST");
            return true;
        } catch (IllegalStateException ex) {
            return false;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(
                    "Concurrent hold test interrupted", ex);
        }
    }
}
