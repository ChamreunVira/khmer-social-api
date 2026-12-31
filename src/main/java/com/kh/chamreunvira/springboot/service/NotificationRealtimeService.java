package com.kh.chamreunvira.springboot.service;

import com.kh.chamreunvira.springboot.dto.NotificationResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationRealtimeService {

    public static final String USER_NOTIFICATION_QUEUE = "/queue/notifications";

    private final SimpMessagingTemplate messagingTemplate;

    public void sendToUser(String recipientEmail, NotificationResponse payload) {
        if (recipientEmail == null || recipientEmail.isBlank() || payload == null) {
            return;
        }
        try {
            messagingTemplate.convertAndSendToUser(recipientEmail, USER_NOTIFICATION_QUEUE, payload);
        } catch (Exception ex) {
            log.warn("Failed to deliver real-time notification id={} to user={}: {}",
                    payload.getId(), recipientEmail, ex.getMessage());
        }
    }
}
