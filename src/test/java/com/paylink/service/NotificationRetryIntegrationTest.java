package com.paylink.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class NotificationRetryIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void shouldPersistSentWhenProviderSucceedsAfterRetry() {
        String reference = "NOTIFY-" + UUID.randomUUID();
        AtomicInteger attempts = new AtomicInteger();
        NotificationProvider provider = new NotificationProvider() {
            @Override
            public String channel() {
                return "SMS";
            }

            @Override
            public boolean send(String recipient, String payload) {
                return attempts.incrementAndGet() == 2;
            }
        };
        NotificationService service =
                new NotificationService(jdbcTemplate, List.of(provider));

        service.send(reference, "+20000000000", "SMS", "Payment completed");

        MapResult result = jdbcTemplate.queryForObject(
                "SELECT status, attempts FROM notifications "
                        + "WHERE payment_reference = ?",
                (rs, rowNum) -> new MapResult(
                        rs.getString("status"), rs.getInt("attempts")),
                reference);
        assertEquals("SENT", result.status());
        assertEquals(2, result.attempts());
    }

    @Test
    void shouldMarkNotificationUndeliveredAfterThreeFailures() {
        String reference = "NOTIFY-FAILED-" + UUID.randomUUID();
        NotificationProvider provider = new NotificationProvider() {
            @Override
            public String channel() {
                return "SMS";
            }

            @Override
            public boolean send(String recipient, String payload) {
                return false;
            }
        };
        NotificationService service =
                new NotificationService(jdbcTemplate, List.of(provider));

        service.send(reference, "+20000000000", "SMS", "Payment failed");

        MapResult result = jdbcTemplate.queryForObject(
                "SELECT status, attempts FROM notifications "
                        + "WHERE payment_reference = ?",
                (rs, rowNum) -> new MapResult(
                        rs.getString("status"), rs.getInt("attempts")),
                reference);
        assertEquals("UNDELIVERED", result.status());
        assertEquals(3, result.attempts());
    }

    private record MapResult(String status, int attempts) {
    }
}
