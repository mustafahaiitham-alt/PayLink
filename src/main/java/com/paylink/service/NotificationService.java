package com.paylink.service;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class NotificationService {

    private final JdbcTemplate jdbcTemplate;
    private final List<NotificationProvider> providers;

    public NotificationService(JdbcTemplate jdbcTemplate,
                               List<NotificationProvider> providers) {
        this.jdbcTemplate = jdbcTemplate;
        this.providers = providers;
    }

    public void publish(String eventType, String paymentReference,
                        String payload) {
        jdbcTemplate.update(
                "INSERT INTO notification_events "
                        + "(event_type, payment_reference, payload) "
                        + "VALUES (?, ?, ?)",
                eventType, paymentReference, payload);
    }

    public void send(String paymentReference, String recipient,
                     String channel, String payload) {
        if (recipient == null || recipient.isBlank()) {
            return;
        }
        jdbcTemplate.update(
                "INSERT INTO notifications "
                        + "(payment_reference, recipient, channel, payload) "
                        + "VALUES (?, ?, ?, ?)",
                paymentReference, recipient, channel, payload);

        NotificationProvider provider = providers.stream()
                .filter(item -> item.channel().equals(channel))
                .findFirst()
                .orElse(null);
        for (int attempt = 1; attempt <= 3; attempt++) {
            boolean sent = false;
            try {
                sent = provider != null
                        && provider.send(recipient, payload);
            } catch (RuntimeException ex) {
                sent = false;
            }
            jdbcTemplate.update(
                    "UPDATE notifications SET attempts = ?, status = ?, "
                            + "updated_at = CURRENT_TIMESTAMP "
                            + "WHERE payment_reference = ? "
                            + "AND recipient = ? AND channel = ? "
                            + "AND status IN ('PENDING', 'RETRYING')",
                    attempt, sent ? "SENT" : "RETRYING",
                    paymentReference, recipient, channel);
            if (sent) {
                return;
            }
        }
        jdbcTemplate.update(
                "UPDATE notifications SET status = 'UNDELIVERED', "
                        + "attempts = 3, updated_at = CURRENT_TIMESTAMP "
                        + "WHERE payment_reference = ? "
                        + "AND recipient = ? AND channel = ?",
                paymentReference, recipient, channel);
    }

    public void processPaymentEvent(String paymentReference,
                                    String status,
                                    String recipient) {
        if ("COMPLETED".equals(status) || "FAILED".equals(status)) {
            String payload = "Payment " + paymentReference
                    + " is " + status;
            publish(status + "_NOTIFICATION",
                    paymentReference, payload);
            send(paymentReference, recipient, "SMS", payload);
        }
    }
}
