package com.kh.chamreunvira.springboot.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Provides a lightweight real-time signal to the current user's other
 * tabs/devices when a conversation is marked read so unread counters stay
 * synchronized everywhere.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChatUnreadSyncEvent {

    private String eventType;
    private Long conversationId;
    private long unreadCount;
}
