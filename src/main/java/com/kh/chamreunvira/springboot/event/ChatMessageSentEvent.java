package com.kh.chamreunvira.springboot.event;

public record ChatMessageSentEvent(
        Long conversationId,
        Long messageId,
        Long senderId,
        Long recipientId
) {
}
