package com.paylink.service;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(
        name = "paylink.event-bus.enabled",
        havingValue = "true")
public class EventOutboxPublisher {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(EventOutboxPublisher.class);
    private final JdbcTemplate jdbcTemplate;
    private final RabbitTemplate rabbitTemplate;

    public EventOutboxPublisher(JdbcTemplate jdbcTemplate,
                                RabbitTemplate rabbitTemplate) {
        this.jdbcTemplate = jdbcTemplate;
        this.rabbitTemplate = rabbitTemplate;
    }

    @Scheduled(fixedDelayString = "${paylink.outbox.poll-interval-ms:1000}")
    @Transactional
    public void publishPendingEvents() {
        List<OutboxEvent> events = jdbcTemplate.query(
                "SELECT id, event_type, aggregate_id FROM event_outbox "
                        + "WHERE published_at IS NULL "
                        + "ORDER BY id LIMIT 50 FOR UPDATE SKIP LOCKED",
                (rs, rowNum) -> new OutboxEvent(
                        rs.getLong("id"),
                        rs.getString("event_type"),
                        rs.getLong("aggregate_id")));

        for (OutboxEvent event : events) {
            try {
                rabbitTemplate.convertAndSend(
                        EventBusConfiguration.EXCHANGE,
                        routingKey(event.eventType()),
                        Long.toString(event.aggregateId()));
                jdbcTemplate.update(
                        "UPDATE event_outbox SET published_at = "
                                + "CURRENT_TIMESTAMP, attempts = attempts + 1, "
                                + "last_error = NULL WHERE id = ?",
                        event.id());
                markAggregatePublished(event);
            } catch (AmqpException exception) {
                jdbcTemplate.update(
                        "UPDATE event_outbox SET attempts = attempts + 1, "
                                + "last_error = ? WHERE id = ?",
                        exception.getMessage(), event.id());
                LOGGER.warn("Could not publish outbox event {}", event.id(),
                        exception);
            }
        }
    }

    private String routingKey(String eventType) {
        return switch (eventType) {
            case "NOTIFICATION" ->
                    EventBusConfiguration.NOTIFICATION_ROUTING_KEY;
            case "RECONCILIATION" ->
                    EventBusConfiguration.RECONCILIATION_ROUTING_KEY;
            default -> throw new IllegalArgumentException(
                    "Unsupported outbox event type: " + eventType);
        };
    }

    private void markAggregatePublished(OutboxEvent event) {
        String table = switch (event.eventType()) {
            case "NOTIFICATION" -> "notification_events";
            case "RECONCILIATION" -> "reconciliation_messages";
            default -> throw new IllegalArgumentException(
                    "Unsupported outbox event type: " + event.eventType());
        };
        jdbcTemplate.update(
                "UPDATE " + table + " SET broker_status = 'PUBLISHED' "
                        + "WHERE id = ? AND broker_status = 'QUEUED'",
                event.aggregateId());
    }

    private record OutboxEvent(long id, String eventType, long aggregateId) {
    }
}
