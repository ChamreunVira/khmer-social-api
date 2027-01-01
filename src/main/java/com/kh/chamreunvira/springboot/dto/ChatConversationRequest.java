package com.kh.chamreunvira.springboot.dto;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChatConversationRequest {

    /**
     * The other user in the conversation. Required for general (DIRECT) chats.
     * For a marketplace listing chat this can be omitted and the listing seller is used.
     */
    @Positive(message = "Recipient ID must be positive")
    private Long recipientId;

    /**
     * Optional marketplace listing this conversation is about.
     * When present, the conversation is between the current user and the listing seller.
     */
    @Positive(message = "Listing ID must be positive")
    private Long listingId;

    /**
     * Other participants for a group conversation. When present the
     * conversation is created/treated as a GROUP conversation.
     */
    private List<Long> participantIds;

    @Size(max = 120, message = "Group name is too long")
    private String name;
}
