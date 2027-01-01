package com.kh.chamreunvira.springboot.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Notifies the current user's other tabs/devices that a conversation's mute
 * state changed.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChatConversationMuteEvent {

    private String eventType;
    private Long conversationId;
    private boolean muted;
}
