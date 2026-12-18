package com.paylink.service;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@ConditionalOnProperty(
        name = "paylink.event-bus.enabled",
        havingValue = "true")
public class EventBusConfiguration {

    public static final String EXCHANGE = "paylink.events";
    public static final String NOTIFICATION_QUEUE = "paylink.notifications";
    public static final String RECONCILIATION_QUEUE = "paylink.reconciliation";
    public static final String NOTIFICATION_ROUTING_KEY = "notification";
    public static final String RECONCILIATION_ROUTING_KEY = "reconciliation";

    @Bean
    public DirectExchange paylinkEventExchange() {
        return new DirectExchange(EXCHANGE, true, false);
    }

    @Bean
    public Queue notificationQueue() {
        return new Queue(NOTIFICATION_QUEUE, true);
    }

    @Bean
    public Queue reconciliationQueue() {
        return new Queue(RECONCILIATION_QUEUE, true);
    }

    @Bean
    public Binding notificationBinding(
            Queue notificationQueue, DirectExchange paylinkEventExchange) {
        return BindingBuilder.bind(notificationQueue)
                .to(paylinkEventExchange)
                .with(NOTIFICATION_ROUTING_KEY);
    }

    @Bean
    public Binding reconciliationBinding(
            Queue reconciliationQueue, DirectExchange paylinkEventExchange) {
        return BindingBuilder.bind(reconciliationQueue)
                .to(paylinkEventExchange)
                .with(RECONCILIATION_ROUTING_KEY);
    }
}
