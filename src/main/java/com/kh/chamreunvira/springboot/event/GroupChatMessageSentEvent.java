package com.kh.chamreunvira.springboot.event;

import java.util.List;

public record GroupChatMessageSentEvent(
        Long conversationId,
        Long messageId,
        Long senderId,
        List<Long> recipientIds
) {
}
