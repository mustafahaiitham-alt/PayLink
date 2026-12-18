package com.paylink.service;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

    private static final int MAX_DELIVERY_ATTEMPTS = 3;

    private final JdbcTemplate jdbcTemplate;
    private final List<NotificationProvider> providers;
    private final EventOutboxService outboxService;
    private final boolean eventBusEnabled;

    @Autowired
    public NotificationService(JdbcTemplate jdbcTemplate,
                               List<NotificationProvider> providers,
                               EventOutboxService outboxService,
                               @Value("${paylink.event-bus.enabled:false}")
                               boolean eventBusEnabled) {
        this.jdbcTemplate = jdbcTemplate;
        this.providers = providers;
        this.outboxService = outboxService;
        this.eventBusEnabled = eventBusEnabled;
    }

    public NotificationService(JdbcTemplate jdbcTemplate,
                               List<NotificationProvider> providers) {
        this(jdbcTemplate, providers,
                new EventOutboxService(jdbcTemplate), false);
    }

    public long publish(String eventType, String paymentReference,
                        String payload) {
        Long eventId = jdbcTemplate.queryForObject(
                "INSERT INTO notification_events "
                        + "(event_type, payment_reference, payload, "
                        + "broker_status) VALUES (?, ?, ?, ?) RETURNING id",
                Long.class,
                eventType, paymentReference, payload,
                eventBusEnabled ? "QUEUED" : "PUBLISHED");
        if (eventId == null) {
            throw new IllegalStateException(
                    "Notification event was not persisted");
        }
        return eventId;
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
        for (int attempt = 1;
             attempt <= MAX_DELIVERY_ATTEMPTS; attempt++) {
            boolean sent = false;
            try {
                sent = provider != null
                        && provider.send(recipient, payload);
            } catch (RuntimeException ex) {
                sent = false;
            }
            updateAttemptStatus(
                    paymentReference, recipient, channel,
                    attempt, sent ? "SENT" : "RETRYING");
            if (sent) {
                return;
            }
        }

        markUndelivered(paymentReference, recipient, channel);
    }

    private void updateAttemptStatus(String paymentReference,
                                    String recipient, String channel,
                                    int attempt, String status) {
        jdbcTemplate.update(
                "UPDATE notifications SET attempts = ?, status = ?, "
                        + "updated_at = CURRENT_TIMESTAMP "
                        + "WHERE payment_reference = ? "
                        + "AND recipient = ? AND channel = ? "
                        + "AND status IN ('PENDING', 'RETRYING')",
                attempt, status, paymentReference, recipient, channel);
    }

    private void markUndelivered(String paymentReference,
                                 String recipient, String channel) {
        jdbcTemplate.update(
                "UPDATE notifications SET status = 'UNDELIVERED', "
                        + "attempts = ?, updated_at = CURRENT_TIMESTAMP "
                        + "WHERE payment_reference = ? "
                        + "AND recipient = ? AND channel = ?",
                MAX_DELIVERY_ATTEMPTS,
                paymentReference, recipient, channel);
    }

    @Transactional
    public void processPaymentEvent(String paymentReference,
                                    String status,
                                    String recipient) {
        if ("COMPLETED".equals(status) || "FAILED".equals(status)) {
            String payload = "Payment " + paymentReference
                    + " is " + status;
            long eventId = publish(status + "_NOTIFICATION",
                    paymentReference, payload);
            if (eventBusEnabled) {
                outboxService.enqueue("NOTIFICATION", eventId);
            } else {
                send(paymentReference, recipient, "SMS", payload);
                send(paymentReference, recipient, "PUSH", payload);
                jdbcTemplate.update(
                        "UPDATE notification_events "
                                + "SET broker_status = 'CONSUMED' "
                                + "WHERE id = ?",
                        eventId);
            }
        }
    }

    @Transactional
    public void deliverQueuedEvent(long eventId) {
        List<NotificationEvent> events = jdbcTemplate.query(
                "SELECT payment_reference, event_type, payload "
                        + "FROM notification_events "
                        + "WHERE id = ? AND broker_status = 'PUBLISHED' "
                        + "FOR UPDATE",
                (rs, rowNum) -> new NotificationEvent(
                        rs.getString("payment_reference"),
                        rs.getString("event_type"),
                        rs.getString("payload")),
                eventId);
        if (events.isEmpty()) {
            return;
        }

        NotificationEvent event = events.get(0);
        send(event.paymentReference(), "SYSTEM", "SMS", event.payload());
        send(event.paymentReference(), "SYSTEM", "PUSH", event.payload());
        jdbcTemplate.update(
                "UPDATE notification_events SET broker_status = 'CONSUMED' "
                        + "WHERE id = ? AND broker_status = 'PUBLISHED'",
                eventId);
    }

    private record NotificationEvent(String paymentReference,
                                     String eventType, String payload) {
    }
}
