package com.kh.chamreunvira.springboot.service;

import com.kh.chamreunvira.springboot.enumz.NotificationType;
import com.kh.chamreunvira.springboot.service.push.PushMessage;

import java.util.Map;

public interface PushNotificationService {

    void send(Long recipientId, NotificationType type, PushMessage message);

    void sendBulk(Map<Long, PushMessage> messagesByRecipient, NotificationType type);
}
