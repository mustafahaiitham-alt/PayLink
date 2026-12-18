package com.paylink.service;

import org.springframework.stereotype.Component;

@Component
public class SmsNotificationProvider implements NotificationProvider {

    @Override
    public String channel() {
        return "SMS";
    }

    @Override
    public boolean send(String recipient, String payload) {
        return recipient != null && !recipient.isBlank();
    }
}
