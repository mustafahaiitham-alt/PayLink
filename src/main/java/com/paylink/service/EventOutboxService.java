package com.paylink.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class EventOutboxService {

    private final JdbcTemplate jdbcTemplate;

    public EventOutboxService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void enqueue(String eventType, long aggregateId) {
        jdbcTemplate.update(
                "INSERT INTO event_outbox (event_type, aggregate_id) "
                        + "VALUES (?, ?)",
                eventType, aggregateId);
    }
}
