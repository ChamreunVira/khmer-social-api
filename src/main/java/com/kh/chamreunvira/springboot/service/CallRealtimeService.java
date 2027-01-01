package com.kh.chamreunvira.springboot.service;

import com.kh.chamreunvira.springboot.dto.CallRealtimeEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

/**
 * Delivers call signaling events over the existing authenticated STOMP
 * WebSocket connection (same broker as chat and notifications).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CallRealtimeService {

    public static final String USER_CALL_EVENT_QUEUE = "/queue/call-events";

    private final SimpMessagingTemplate messagingTemplate;

    public void sendToUser(String recipientEmail, CallRealtimeEvent payload) {
        if (recipientEmail == null || recipientEmail.isBlank() || payload == null) {
            return;
        }
        try {
            messagingTemplate.convertAndSendToUser(recipientEmail, USER_CALL_EVENT_QUEUE, payload);
        } catch (Exception ex) {
            log.warn("Failed to deliver call event={} to user={}: {}",
                    payload.getEventType(), recipientEmail, ex.getMessage());
        }
    }
}
