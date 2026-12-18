package com.paylink.service;

import org.springframework.stereotype.Component;

@Component
public class EmailNotificationProvider implements NotificationProvider {

    @Override
    public String channel() {
        return "EMAIL";
    }

    @Override
    public boolean send(String recipient, String payload) {
        return recipient != null && recipient.contains("@");
    }
}
