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
    public static final String USER_NOTIFICATION_EVENT_QUEUE = "/queue/notification-events";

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

    /**
     * Sends a lightweight synchronization event (for example READ / READ_ALL)
     * so other tabs and devices can keep their notification state consistent.
     */
    public void sendEventToUser(String recipientEmail, Object payload) {
        if (recipientEmail == null || recipientEmail.isBlank() || payload == null) {
            return;
        }
        try {
            messagingTemplate.convertAndSendToUser(recipientEmail, USER_NOTIFICATION_EVENT_QUEUE, payload);
        } catch (Exception ex) {
            log.warn("Failed to deliver real-time notification event to user={}: {}",
                    recipientEmail, ex.getMessage());
        }
    }
}
