package com.kh.chamreunvira.springboot.service;

import com.kh.chamreunvira.springboot.dto.ChatConversationMuteEvent;
import com.kh.chamreunvira.springboot.dto.ChatMessageResponse;
import com.kh.chamreunvira.springboot.dto.ChatPresenceEvent;
import com.kh.chamreunvira.springboot.dto.ChatReadReceiptEvent;
import com.kh.chamreunvira.springboot.dto.ChatUnreadSyncEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChatRealtimeService {

    public static final String USER_CHAT_QUEUE = "/queue/messages";
    public static final String USER_CHAT_EVENT_QUEUE = "/queue/chat-events";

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

    public void sendPresence(String recipientEmail, ChatPresenceEvent payload) {
        if (recipientEmail == null || recipientEmail.isBlank() || payload == null) {
            return;
        }
        try {
            messagingTemplate.convertAndSendToUser(recipientEmail, USER_CHAT_EVENT_QUEUE, payload);
        } catch (Exception ex) {
            log.warn("Failed to deliver presence event for userId={} to user={}: {}",
                    payload.getUserId(), recipientEmail, ex.getMessage());
        }
    }

    public void sendReadReceipt(String recipientEmail, ChatReadReceiptEvent payload) {
        if (recipientEmail == null || recipientEmail.isBlank() || payload == null) {
            return;
        }
        try {
            messagingTemplate.convertAndSendToUser(recipientEmail, USER_CHAT_EVENT_QUEUE, payload);
        } catch (Exception ex) {
            log.warn("Failed to deliver read receipt for conversationId={} to user={}: {}",
                    payload.getConversationId(), recipientEmail, ex.getMessage());
        }
    }

    public void sendUnreadSync(String recipientEmail, ChatUnreadSyncEvent payload) {
        sendEvent(recipientEmail, payload, "unread sync");
    }

    public void sendMuteUpdate(String recipientEmail, ChatConversationMuteEvent payload) {
        sendEvent(recipientEmail, payload, "mute update");
    }

    private void sendEvent(String recipientEmail, Object payload, String eventName) {
        if (recipientEmail == null || recipientEmail.isBlank() || payload == null) {
            return;
        }
        try {
            messagingTemplate.convertAndSendToUser(recipientEmail, USER_CHAT_EVENT_QUEUE, payload);
        } catch (Exception ex) {
            log.warn("Failed to deliver chat {} to user={}: {}", eventName, recipientEmail, ex.getMessage());
        }
    }
}
