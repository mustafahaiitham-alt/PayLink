package com.paylink.service;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
        name = "paylink.event-bus.enabled",
        havingValue = "true")
public class NotificationEventConsumer {

    private final NotificationService notificationService;

    public NotificationEventConsumer(
            NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @RabbitListener(queues = EventBusConfiguration.NOTIFICATION_QUEUE)
    public void consume(String eventId) {
        notificationService.deliverQueuedEvent(Long.parseLong(eventId));
    }
}
