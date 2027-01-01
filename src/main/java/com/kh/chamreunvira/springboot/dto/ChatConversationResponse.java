package com.kh.chamreunvira.springboot.dto;

import com.kh.chamreunvira.springboot.enumz.ChatConversationType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChatConversationResponse {

    private Long id;
    private ChatConversationType type;
    private String name;
    private List<AuthorResponse> participants;
    private AuthorResponse otherParticipant;
    private boolean otherParticipantOnline;
    private Instant otherParticipantLastSeenAt;
    private ChatListingResponse listing;
    private String lastMessagePreview;
    private Instant lastMessageAt;
    private long unreadCount;
    private boolean muted;
    private Instant createdAt;
    private Instant updatedAt;
}
