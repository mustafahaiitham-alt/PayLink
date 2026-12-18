package com.paylink.service;

import org.springframework.stereotype.Component;

@Component
public class PushNotificationProvider implements NotificationProvider {

    @Override
    public String channel() {
        return "PUSH";
    }

    @Override
    public boolean send(String recipient, String payload) {
        return recipient != null && !recipient.isBlank();
    }
}
