package com.paylink.service;

public interface NotificationProvider {

    String channel();

    boolean send(String recipient, String payload);
}
