package com.kh.chamreunvira.springboot.service;

import com.kh.chamreunvira.springboot.dto.ChatMessageResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChatRealtimeService {

    public static final String USER_CHAT_QUEUE = "/queue/messages";

    private final SimpMessagingTemplate messagingTemplate;

    public void sendToUser(String recipientEmail, ChatMessageResponse payload) {
        if (recipientEmail == null || recipientEmail.isBlank() || payload == null) {
            return;
        }
        try {
            messagingTemplate.convertAndSendToUser(recipientEmail, USER_CHAT_QUEUE, payload);
        } catch (Exception ex) {
            log.warn("Failed to deliver real-time chat message id={} to user={}: {}",
                    payload.getId(), recipientEmail, ex.getMessage());
        }
    }
}
